package app.deckbox.ui.decks.importer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.DeckTextParser
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.ui.decks.importer.util.addStyleCardSpec
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

@CircuitInject(DeckTextImporterScreen::class, UiScope::class)
@Inject
class DeckTextImporterPresenter(
  private val navigator: Navigator,
  private val screen: DeckTextImporterScreen,
  private val deckTextParser: DeckTextParser,
  private val deckRepository: UserDeckRepository,
  private val catalogStatusPresenter: CatalogStatusPresenter,
) : Presenter<DeckTextImporterUiState> {

  @OptIn(FlowPreview::class)
  @Composable
  override fun present(): DeckTextImporterUiState {
    val coroutineScope = rememberCoroutineScope()
    var textFieldState by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var isImporting by remember { mutableStateOf(false) }
    var deckSpec by remember { mutableStateOf(DeckSpec()) }

    LaunchedEffect(Unit) {
      snapshotFlow { textFieldState.text }
        .debounce { text -> if (text.isEmpty()) Duration.ZERO else ParseDelay }
        // A lookup is finished even if the text changes meanwhile, because its request is already made
        .collect { deckSpec = deckTextParser.parse(screen.game, it) }
    }

    val richTextFieldState = enrichTextFieldValue(textFieldState, deckSpec)
    val isLoading = textFieldState.text != deckSpec.originalText

    val catalog = catalogStatusPresenter.present()
    val canLookUp = deckSpec.canLookUp && catalog.blocked == null

    // Not for an earlier text than the one shown
    val isSettled = !isLoading && !isImporting
    val isImportEnabled = (deckSpec.canImport || canLookUp) && isSettled
    val isLookUpFailed = (deckSpec.isLookUpFailed || deckSpec.canLookUp && !canLookUp) && isSettled

    // The underline in the text does not say what is wrong with these
    val unmatchedLines = (deckSpec.content as? DeckSpec.Content.Parsed)
      ?.takeUnless { isLoading }
      ?.cards
      ?.filter { it.validation is CardSpec.Validation.Failure.InvalidNameAndNumber }
      ?.map { it.line.trim() }
      .orEmpty()
      .toImmutableList()

    suspend fun lookUp() {
      deckSpec.lookUpFailure?.let(catalog.forget)
      val lookedUp = deckTextParser.lookUp(screen.game, deckSpec.originalText)
      // A text that changed meanwhile is not the one the user wanted to import
      if (textFieldState.text == lookedUp.originalText) deckSpec = lookedUp
    }

    return DeckTextImporterUiState(
      textField = richTextFieldState,
      isLoading = isLoading,
      isImportEnabled = isImportEnabled,
      lookUpCost = deckSpec.lookUpCost,
      isLookUpFailed = isLookUpFailed,
      catalog = catalog,
      unmatchedLines = unmatchedLines,
    ) { event ->
      when (event) {
        DeckTextImporterUiEvent.NavigateBack -> navigator.pop()
        DeckTextImporterUiEvent.Import -> if (isImportEnabled) {
          isImporting = true
          coroutineScope.launch {
            if (!deckSpec.canImport) lookUp()
            isImporting = textFieldState.text == deckSpec.originalText && deckSpec.canImport && importDeck(deckSpec)
          }
        }

        // The spec of now, because a second tap may come before the screen shows the answer to the first
        DeckTextImporterUiEvent.RetryLookUp -> if (
          (deckSpec.isLookUpFailed || deckSpec.canLookUp) && catalog.blocked == null && !isImporting
        ) {
          isImporting = true
          coroutineScope.launch {
            lookUp()
            isImporting = false
          }
        }

        DeckTextImporterUiEvent.OpenDirectModeSettings ->
          navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))

        is DeckTextImporterUiEvent.TextFieldUpdated -> textFieldState = event.field
        is DeckTextImporterUiEvent.OpenUrl -> navigator.goTo(UrlScreen(event.url))
        DeckTextImporterUiEvent.ClearInput -> textFieldState = TextFieldValue()
      }
    }
  }

  @Composable
  private fun enrichTextFieldValue(
    value: TextFieldValue,
    deckSpec: DeckSpec,
  ): TextFieldValue {
    val syntaxString = buildAnnotatedString {
      // append the full raw text
      append(value.text)

      // If the processed text doesn't match the input, cancel this processing
      if (deckSpec.originalText != value.text) {
        addStyle(DisabledSpanStyle, 0, value.text.length)
        return@buildAnnotatedString
      }

      when (val deckContent = deckSpec.content) {
        DeckSpec.Content.Empty -> {
          // Do nothing
        }

        DeckSpec.Content.Invalid -> {
          // Do nothing
        }

        is DeckSpec.Content.Parsed -> {
          var currentOffset = 0
          deckContent.cards.forEach { spec ->
            // After a newline of one or two characters
            val lineOffset = value.text.indexOf(spec.line, currentOffset)
            when (spec.result) {
              CardSpec.ParseResult.Error.Invalid -> Unit
              CardSpec.ParseResult.Error.MissingCount -> Unit
              is CardSpec.ParseResult.Success -> when (spec.validation) {
                // Not looked up yet, as the whole text is before its first lookup
                CardSpec.Validation.None -> addStyle(DisabledSpanStyle, lineOffset, lineOffset + spec.line.length)
                is CardSpec.Validation.Failure.InvalidNumber -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = DisabledSpanStyle,
                    nameStyle = DisabledSpanStyle,
                    expansionStyle = DisabledSpanStyle,
                    numberStyle = ErrorSpanStyle,
                  )
                }

                // The card that was meant may have another name or number, so both are marked
                is CardSpec.Validation.Failure.InvalidNameAndNumber -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = DisabledSpanStyle,
                    nameStyle = ErrorSpanStyle,
                    expansionStyle = DisabledSpanStyle,
                    numberStyle = ErrorSpanStyle,
                  )
                }

                is CardSpec.Validation.Failure.InvalidSetCode -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = DisabledSpanStyle,
                    nameStyle = DisabledSpanStyle,
                    numberStyle = DisabledSpanStyle,
                    expansionStyle = ErrorSpanStyle,
                  )
                }

                is CardSpec.Validation.Success -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = SpanStyle(color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold),
                    nameStyle = SpanStyle(fontStyle = FontStyle.Italic),
                    expansionStyle = SpanStyle(
                      color = MaterialTheme.colorScheme.primary,
                      fontWeight = FontWeight.SemiBold,
                    ),
                    numberStyle = SpanStyle(color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold),
                  )
                }
              }
            }

            currentOffset = lineOffset + spec.line.length
          }
        }
      }
    }
    return TextFieldValue(
      annotatedString = syntaxString,
      selection = value.selection,
      composition = value.composition,
    )
  }

  /** Opens the new deck in place of this screen. Returns false if it was not stored. */
  private suspend fun importDeck(deckSpec: DeckSpec): Boolean = try {
    val newDeckId = deckRepository.import(screen.game, name = "", cards = deckSpec.cards)
    navigator.pop()
    navigator.goTo(DeckBuilderScreen(newDeckId))
    true
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    // A write can be refused, such as while the user's data is being deleted
    bark(throwable = e) { "Could not import the deck" }
    false
  }
}

/**
 * How long the text has to stay the same before its cards are looked up, so that the numbers that are passed while
 * typing one are not.
 */
internal val ParseDelay = 500.milliseconds

private val ErrorSpanStyle
  @Composable get() = SpanStyle(
    color = MaterialTheme.colorScheme.error,
    fontWeight = FontWeight.Bold,
    textDecoration = TextDecoration.Underline,
  )

private val DisabledSpanStyle
  @Composable get() = SpanStyle(
    fontStyle = FontStyle.Italic,
    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
  )
