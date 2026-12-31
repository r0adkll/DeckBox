package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import dev.zacsweers.metro.MapKey

/**
 * What a game supplies to shared code, so features ask the definition instead of branching on the game. Design 0001,
 * section 9.
 *
 * Each game contributes one into a `Map<Game, GameDefinition>` in `AppScope`, under its [GameKey]. Read them
 * from [GameDefinitions].
 *
 * @property rules every rule a deck must meet, in the order their issues are shown
 * @property filterPresentation by field id of the game's search schema
 * @property pickers the pickers that are about no one card. See [picker]
 */
interface GameDefinition {
  val game: Game
  val capabilities: GameCapabilities
  val formats: List<DeckFormat>
  val boards: List<DeckBoard>
  val rules: Set<Rule>
  val filterPresentation: Map<String, FilterPresentation>
  val pickers: List<Picker>

  /** The pickers about [card], such as the cards that evolve from it. */
  fun pickers(card: Card): List<Picker>

  /** The picker with [id], from [pickers] or about one card. Null when this build has none, as for a saved id. */
  fun picker(id: String): Picker?

  /**
   * [cards] of [board], arranged for the builders and export. Every section is returned, also an empty one, and every
   * card is in exactly one.
   */
  fun sections(board: DeckBoard, cards: List<Stacked<Card>>): List<DeckSection>

  fun counters(contents: DeckContents): List<DeckCounter>

  /** [expansions] in the order they are listed, whatever order they are given in. */
  fun groupExpansions(expansions: List<Expansion>): List<ExpansionGroup>

  fun related(card: Card): List<RelatedCards>

  /** Splits rules text into plain text and symbols. */
  fun parseText(text: String): List<TextPart>
}

/** The key of a game's contribution to a map by [Game], such as its [GameDefinition]. */
@MapKey
annotation class GameKey(val value: Game)

/**
 * What a game's data offers. Design 0001, section 9.
 *
 * Graded prices are not here: the backend reports them at run time.
 *
 * @property languages lower-case codes of the languages its cards come in
 * @property hasLegalityData whether deck checks can say more than that a deck is built correctly
 */
data class GameCapabilities(
  val languages: List<String>,
  val hasLegalityData: Boolean,
)

/**
 * Checks [deck] against every rule of this game.
 *
 * Several rules can report the same unchecked card, so those issues are merged into one per reason, after the rest.
 *
 * @throws IllegalArgumentException if [deck] is for another game
 */
fun GameDefinition.validate(deck: DeckContents): Validation {
  require(deck.game == game) { "A ${deck.game} deck cannot be checked by the rules of $game" }

  val (unchecked, broken) = rules.flatMap { it.check(deck).issues }.partition { it is ValidationIssue.Unchecked }
  val merged = unchecked
    .filterIsInstance<ValidationIssue.Unchecked>()
    .groupBy { it.reason }
    .map { (reason, issues) -> ValidationIssue.Unchecked(reason, issues.flatMap { it.cards }.distinct()) }
  return Validation(broken + merged)
}
