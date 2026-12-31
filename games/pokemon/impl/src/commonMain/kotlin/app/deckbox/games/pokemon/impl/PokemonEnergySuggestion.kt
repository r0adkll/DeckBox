package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.games.Game
import app.deckbox.games.api.CardSuggestion
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.Label
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_POKEMON

private const val MAX_SUGGESTED = 14

/**
 * The English print of the basic Energy of each type that has one.
 *
 * GAP: the ids wait for a check with a live key (design 0006, "To verify"). A wrong one only means that no card is
 * shown beside the suggestion.
 */
private val BasicEnergy: Map<String, CardKey> = listOf(
  "Grass",
  "Fire",
  "Water",
  "Lightning",
  "Psychic",
  "Fighting",
  "Darkness",
  "Metal",
).mapIndexed { index, type -> type to CardKey.of(Game.Pokemon, "en", "sve-${index + 1}") }.toMap()

/**
 * Basic Energy of the type that most copies of the deck's Pokémon have, as much as fits on [board]. Design 0006,
 * section 3 ("Tips").
 *
 * A Pokémon with two types counts for both, and in a tie the type met first wins. Null when no type leads, nothing
 * fits, or the leading type has no basic Energy.
 */
internal fun suggestBasicEnergy(board: DeckBoard, cards: List<Stacked<Card>>): CardSuggestion? {
  val space = board.max?.let { max -> max - cards.sumOf { it.count } } ?: MAX_SUGGESTED
  val count = space.coerceAtMost(MAX_SUGGESTED)
  if (count < 1) return null

  val copies = mutableMapOf<String, Int>()
  cards.forEach { stack ->
    val pokemon = (stack.card.attributes as? CardAttributes.Pokemon)?.takeIf { it.supertype == SUPERTYPE_POKEMON }
    pokemon?.types.orEmpty().filterNotNull().forEach { type -> copies[type] = (copies[type] ?: 0) + stack.count }
  }
  val type = copies.maxByOrNull { it.value }?.key ?: return null
  val card = BasicEnergy[type] ?: return null
  return CardSuggestion(
    label = Label(PokemonLabels.SUGGESTION_BASIC_ENERGY, listOf(count.toString(), type)),
    count = count,
    card = card,
  )
}
