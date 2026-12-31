package app.deckbox.games.api.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import app.deckbox.core.games.Game

/** The [GameUi] of every game in the build. The root provides it from the app graph. */
val LocalGameUis: ProvidableCompositionLocal<Map<Game, GameUi>> = staticCompositionLocalOf { emptyMap() }

/** The [GameUi] of the screen's game. Only available inside a [GameScope]. */
val LocalGameUi: ProvidableCompositionLocal<GameUi> = staticCompositionLocalOf {
  error("There is no GameUi here. Wrap the screen's content in a GameScope")
}

/**
 * Provides [LocalGameUi] for [game] to a screen's [content]. Design 0006, section 3.
 *
 * @throws IllegalStateException if [LocalGameUis] has no [game]
 */
@Composable
fun GameScope(game: Game, content: @Composable () -> Unit) {
  val gameUi = LocalGameUis.current[game] ?: error("LocalGameUis has no GameUi for $game")
  CompositionLocalProvider(LocalGameUi provides gameUi, content = content)
}
