package app.deckbox.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.FilterPresentation
import app.deckbox.games.api.GameCapabilities
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Label
import app.deckbox.games.api.Picker
import app.deckbox.games.api.Rule
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.ui.GameIdentity
import app.deckbox.games.api.ui.GameUi
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.setting_theme_dark
import deckbox.features.settings.ui.generated.resources.setting_theme_light

/** Two games, of which only the first has a second language. */
internal val testGameDefinitions = GameDefinitions(
  mapOf(
    Game.Lorcana to FakeGameDefinition(Game.Lorcana, listOf("en")),
    Game.Pokemon to FakeGameDefinition(Game.Pokemon, listOf("en", "ja")),
  ),
)

/** Named "Light" and "Dark", after two strings that the module has. */
internal val testGameUis: Map<Game, GameUi> = mapOf(
  Game.Pokemon to FakeGameUi(Game.Pokemon, GameIdentity(Res.string.setting_theme_light)),
  Game.Lorcana to FakeGameUi(Game.Lorcana, GameIdentity(Res.string.setting_theme_dark)),
)

private class FakeGameDefinition(override val game: Game, languages: List<String>) : GameDefinition {
  override val capabilities = GameCapabilities(languages, hasLegalityData = false)
  override val formats get() = unused<List<DeckFormat>>()
  override val boards get() = unused<List<DeckBoard>>()
  override val rules get() = unused<Set<Rule>>()
  override val filterPresentation get() = unused<Map<String, FilterPresentation>>()
  override val pickers get() = unused<List<Picker>>()
  override fun pickers(card: Card) = unused<List<Picker>>()
  override fun picker(id: String) = unused<Picker?>()
  override fun sections(board: DeckBoard, cards: List<Stacked<Card>>) = unused<Nothing>()
  override fun counters(contents: DeckContents) = unused<Nothing>()
  override fun groupExpansions(expansions: List<Expansion>) = unused<Nothing>()
  override fun related(card: Card) = unused<Nothing>()
  override fun parseText(text: String) = unused<Nothing>()
}

private class FakeGameUi(override val game: Game, override val identity: GameIdentity) : GameUi {
  @Composable
  override fun Symbol(token: String, modifier: Modifier) = unused<Unit>()
  override fun knows(token: String) = unused<Boolean>()

  @Composable
  override fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier) = unused<Unit>()

  @Composable
  override fun label(label: Label) = unused<String>()

  @Composable
  override fun tip(label: Label) = unused<Nothing>()

  @Composable
  override fun message(issue: ValidationIssue.GameSpecific) = unused<String>()
}

private fun <T> unused(): T = error("Settings does not use this")
