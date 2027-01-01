package app.deckbox.ui.decks.importer

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.DeckTextParser
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.ui.decks.importer.util.addStyleCardSpec
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@CircuitInject(DeckTextImporterScreen::class, UiScope::class)
@Inject
class DeckTextImporterPresenter(
  private val navigator: Navigator,
  private val screen: DeckTextImporterScreen,
  private val deckTextParser: DeckTextParser,
  private val deckRepository: UserDeckRepository,
) : Presenter<DeckTextImporterUiState> {

  @OptIn(FlowPreview::class)
  @Composable
  override fun present(): DeckTextImporterUiState {
    val coroutineScope = rememberCoroutineScope()
    var textFieldState by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var isImporting by remember { mutableStateOf(false) }

    val deckSpec by remember {
      snapshotFlow { textFieldState.text }
        .debounce { text -> if (text.isEmpty()) Duration.ZERO else ParseDelay }
        // A lookup is finished even if the text changes meanwhile, because its request is already paid for
        .map { deckTextParser.parse(screen.game, it) }
    }.collectAsState(DeckSpec())

    val richTextFieldState = enrichTextFieldValue(textFieldState, deckSpec)
    val isLoading = textFieldState.text != deckSpec.originalText

    // Not for an earlier text than the one shown
    val isImportEnabled = deckSpec.canImport && !isLoading && !isImporting

    return DeckTextImporterUiState(
      textField = richTextFieldState,
      isLoading = isLoading,
      isImportEnabled = isImportEnabled,
    ) { event ->
      when (event) {
        DeckTextImporterUiEvent.NavigateBack -> navigator.pop()
        DeckTextImporterUiEvent.Import -> if (isImportEnabled) {
          isImporting = true
          coroutineScope.launch { isImporting = importDeck(deckSpec) }
        }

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
                CardSpec.Validation.None -> Unit
                is CardSpec.Validation.Failure.InvalidNumber -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = DisabledSpanStyle,
                    nameStyle = DisabledSpanStyle,
                    expansionStyle = DisabledSpanStyle,
                    numberStyle = SpanStyle(
                      color = MaterialTheme.colorScheme.error,
                      fontWeight = FontWeight.Bold,
                      textDecoration = TextDecoration.Underline,
                    ),
                  )
                }

                is CardSpec.Validation.Failure.InvalidSetCode -> {
                  addStyleCardSpec(
                    lineOffset = lineOffset,
                    line = spec.line,
                    countStyle = DisabledSpanStyle,
                    nameStyle = DisabledSpanStyle,
                    numberStyle = DisabledSpanStyle,
                    expansionStyle = SpanStyle(
                      color = MaterialTheme.colorScheme.error,
                      fontWeight = FontWeight.Bold,
                      textDecoration = TextDecoration.Underline,
                    ),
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
 * How long the text has to stay the same before its cards are looked up. A lookup can cost the user credits, so the
 * numbers that are passed while typing one are not looked up.
 */
internal val ParseDelay = 500.milliseconds

private val DisabledSpanStyle
  @Composable get() = SpanStyle(
    fontStyle = FontStyle.Italic,
    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
  )
