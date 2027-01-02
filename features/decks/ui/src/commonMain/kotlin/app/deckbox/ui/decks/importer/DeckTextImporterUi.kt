package app.deckbox.ui.decks.importer

import DeckBoxAppBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.icons.rounded.Import
import app.deckbox.common.compose.widgets.CatalogError
import app.deckbox.core.di.UiScope
import app.deckbox.features.decks.api.import.LookUpCost
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.decks.ui.generated.resources.Res
import deckbox.features.decks.ui.generated.resources.fab_action_import
import deckbox.features.decks.ui.generated.resources.import_about_cost
import deckbox.features.decks.ui.generated.resources.import_error_message
import deckbox.features.decks.ui.generated.resources.import_minimum_cost
import deckbox.features.decks.ui.generated.resources.import_retry_about_cost
import deckbox.features.decks.ui.generated.resources.import_retry_minimum_cost
import deckbox.features.decks.ui.generated.resources.import_text_title
import deckbox.features.decks.ui.generated.resources.import_unmatched_line
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val LimitlessTcgUrl = "https://limitlesstcg.com"

@Suppress("DEPRECATION") // BasicTextField: its replacement needs a TextFieldState
@OptIn(ExperimentalMaterial3Api::class)
@CircuitInject(DeckTextImporterScreen::class, UiScope::class)
@Composable
fun DeckTextImporter(
  state: DeckTextImporterUiState,
  modifier: Modifier = Modifier,
) {
  val eventSink = state.eventSink

  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  Scaffold(
    modifier = modifier
      .nestedScroll(scrollBehavior.nestedScrollConnection)
      // Around everything, so that the keyboard does not cover the import button
      .imePadding(),
    contentWindowInsets = WindowInsets.deckBoxSystemBars,
    topBar = {
      DeckBoxAppBar(
        title = stringResource(Res.string.import_text_title),
        navigationIcon = {
          IconButton(
            onClick = { eventSink(DeckTextImporterUiEvent.NavigateBack) },
          ) {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = null,
            )
          }
        },
        actions = {
          AnimatedVisibility(state.textField.text.isNotEmpty()) {
            IconButton(
              onClick = { eventSink(DeckTextImporterUiEvent.ClearInput) },
            ) {
              Icon(
                Icons.Rounded.ClearAll,
                contentDescription = null,
              )
            }
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
    floatingActionButton = {
      AnimatedVisibility(state.isImportEnabled) {
        val label = state.lookUpCost?.label(Res.plurals.import_about_cost, Res.plurals.import_minimum_cost)
          ?: stringResource(Res.string.fab_action_import)
        ExtendedFloatingActionButton(
          text = { Text(label) },
          // Described here, because the button hides its text from screen readers
          icon = { Icon(Icons.Rounded.Import, contentDescription = label) },
          onClick = { eventSink(DeckTextImporterUiEvent.Import) },
        )
      }
    },
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .padding(paddingValues)
        .padding(horizontal = 16.dp),
    ) {
      if (state.isLookUpFailed || state.unmatchedLines.isNotEmpty()) {
        // Above the text, clear of the import button, and never more than half so that the text can be edited
        Column(
          Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
        ) {
          if (state.unmatchedLines.isNotEmpty()) {
            UnmatchedLines(state.unmatchedLines, Modifier.padding(bottom = 16.dp))
          }
          if (state.isLookUpFailed) {
            CatalogError(
              status = state.catalog,
              message = stringResource(Res.string.import_error_message),
              onRetry = { eventSink(DeckTextImporterUiEvent.RetryLookUp) },
              onOpenSettings = { eventSink(DeckTextImporterUiEvent.OpenDirectModeSettings) },
              modifier = Modifier.padding(bottom = 16.dp),
              retryText = state.lookUpCost
                ?.label(Res.plurals.import_retry_about_cost, Res.plurals.import_retry_minimum_cost),
            )
          }
        }
      }
      Box(
        modifier = Modifier
          .weight(1f),
      ) {
        val focusRequester = remember { FocusRequester() }

        BasicTextField(
          value = state.textField,
          onValueChange = { eventSink(DeckTextImporterUiEvent.TextFieldUpdated(it)) },
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
          modifier = Modifier
            .focusRequester(focusRequester)
            .fillMaxSize(),
        )

        if (state.textField.text.isEmpty()) {
          val annotatedString = buildAnnotatedString {
            append("Paste your decklist from Pokemon Trading Card Game Online or other sources such as ")

            val linkColor = MaterialTheme.colorScheme.tertiary
            withLink(
              LinkAnnotation.Url(
                url = LimitlessTcgUrl,
                styles = TextLinkStyles(
                  SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline,
                  ),
                ),
                linkInteractionListener = { eventSink(DeckTextImporterUiEvent.OpenUrl(LimitlessTcgUrl)) },
              ),
            ) {
              append("LimitlessTCG.com")
            }
            append(
              " here. The items in your decklist must follow this format to import correctly " +
                "otherwise it will be ignored: ",
            )

            appendLine()
            appendLine()

            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
              append("[COUNT] [CARD NAME] [SET CODE] [SET NUMBER]")
            }

            appendLine()
            appendLine()

            append(
              """
              For example:

              1 Charmander PAF 7
              1 Charmander OBF 26
              2 Charizard ex PAF 54
              """.trimIndent(),
            )
          }

          BasicText(
            text = annotatedString,
            style = MaterialTheme.typography.bodyLarge.copy(
              color = MaterialTheme.colorScheme.onSurface.copy(alpha = .5f),
            ),
            modifier = Modifier
              .fillMaxSize()
              .zIndex(1f)
              .pointerInput(focusRequester) {
                // Taps on the link are consumed by its LinkAnnotation
                detectTapGestures { focusRequester.requestFocus() }
              },
          )
        }
      }
    }
  }
}

@Composable
private fun UnmatchedLines(lines: ImmutableList<String>, modifier: Modifier = Modifier) {
  Column(modifier) {
    lines.distinct().forEach { line ->
      Text(
        text = stringResource(Res.string.import_unmatched_line, line),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
      )
    }
  }
}

/** A button never promises less than is spent without saying so. */
@Composable
private fun LookUpCost.label(about: PluralStringResource, atLeast: PluralStringResource): String =
  pluralStringResource(if (isMinimum) atLeast else about, credits, credits)
