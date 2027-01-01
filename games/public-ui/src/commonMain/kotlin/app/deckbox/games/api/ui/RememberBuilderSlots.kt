package app.deckbox.games.api.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.deckbox.common.compose.widgets.builder.BuilderSlots
import app.deckbox.common.compose.widgets.builder.BuilderTipText

/** The symbols and wording of the screen's game, from [LocalGameUi], for the builder widgets of `:common:compose`. */
@Composable
fun rememberBuilderSlots(): BuilderSlots {
  val gameUi = LocalGameUi.current
  return remember(gameUi) {
    BuilderSlots(
      symbol = { token, modifier -> gameUi.Symbol(token, modifier) },
      label = { label -> gameUi.label(label) },
      tip = { label ->
        val text = gameUi.tip(label)
        BuilderTipText(text.title, text.lines, text.action)
      },
    )
  }
}
