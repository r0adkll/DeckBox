package app.deckbox.common.compose.widgets

import Psyduck
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.DeckBoxIcons
import app.deckbox.common.compose.icons.Snorlax
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.generic_empty_cards_message
import deckbox.common.compose.generated.resources.generic_search_empty
import deckbox.common.compose.generated.resources.generic_search_empty_no_query
import org.jetbrains.compose.resources.stringResource

private val DefaultPaddingSize = 48.dp
private val IconSpacing = 24.dp
private val ActionSpacing = 24.dp
val DefaultIconSize = 96.dp

@Composable
fun EmptyView(
  label: @Composable () -> Unit,
  image: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  Column(
    modifier = modifier.padding(horizontal = DefaultPaddingSize),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    image()

    Spacer(Modifier.height(IconSpacing))

    CompositionLocalProvider(
      LocalTextStyle provides MaterialTheme.typography.bodyLarge.copy(
        textAlign = TextAlign.Center,
      ),
    ) {
      label()
    }

    if (action != null) {
      Spacer(Modifier.height(ActionSpacing))
      action()
    }

    Spacer(
      Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars),
    )
  }
}

@Composable
fun DefaultEmptyView(
  modifier: Modifier = Modifier,
  action: (@Composable () -> Unit)? = null,
) {
  EmptyView(
    label = { Text(stringResource(Res.string.generic_empty_cards_message)) },
    image = {
      Image(
        DeckBoxIcons.Snorlax,
        contentDescription = null,
        modifier = Modifier.size(DefaultIconSize),
      )
    },
    modifier = modifier.fillMaxSize(),
    action = action,
  )
}

@Composable
fun SearchEmptyView(
  query: String?,
  modifier: Modifier = Modifier,
) {
  EmptyView(
    label = { Text(searchEmptyMessage(query)) },
    image = {
      Image(
        DeckBoxIcons.Psyduck,
        contentDescription = null,
        modifier = Modifier.size(DefaultIconSize),
      )
    },
    modifier = modifier.fillMaxSize(),
  )
}

/** The search empty message, with the quoted [query] in bold. Null is a search by filters alone. */
@Composable
private fun searchEmptyMessage(query: String?): AnnotatedString {
  if (query == null) return AnnotatedString(stringResource(Res.string.generic_search_empty_no_query))
  val quotedQuery = "\"$query\""
  val message = stringResource(Res.string.generic_search_empty, quotedQuery)
  return buildAnnotatedString {
    append(message)
    val start = message.indexOf(quotedQuery)
    addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + quotedQuery.length)
  }
}
