package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game

/** A game with [rules] and nothing else. */
internal class FakeGameDefinition(
  override val game: Game,
  override val rules: Set<Rule> = emptySet(),
) : GameDefinition {
  override val capabilities = GameCapabilities(languages = listOf("en"), hasLegalityData = false)
  override val formats = emptyList<DeckFormat>()
  override val boards = emptyList<DeckBoard>()
  override val filterPresentation = emptyMap<String, FilterPresentation>()
  override val pickers = emptyList<Picker>()
  override fun pickers(card: Card) = emptyList<Picker>()
  override fun picker(id: String): Picker? = null
  override fun sections(board: DeckBoard, cards: List<Stacked<Card>>) = emptyList<DeckSection>()
  override fun counters(contents: DeckContents) = emptyList<DeckCounter>()
  override fun groupExpansions(expansions: List<Expansion>) = emptyList<ExpansionGroup>()
  override fun related(card: Card) = emptyList<RelatedCards>()
  override fun parseText(text: String) = listOf(TextPart.Plain(text))
}
