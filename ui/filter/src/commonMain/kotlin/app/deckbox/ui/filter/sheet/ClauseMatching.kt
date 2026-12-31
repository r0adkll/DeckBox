package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes

/** Whether [card] meets this clause, as the backend decides it. Design 0002, "Search". */
internal fun Clause.matches(card: Card): Boolean = when (this) {
  is Clause.AnyOf -> card.textValues(field).any { it in values }
  is Clause.Equals -> value in card.textValues(field)
  is Clause.Contains -> card.textValues(field).any { it.contains(value, ignoreCase = true) }
  is Clause.Range -> card.numberValues(field).any { it >= (min ?: it) && it <= (max ?: it) }
  is Clause.Not -> !clause.matches(card)
}

/** The card's known canonical values for a field. An unknown one is left out, so it matches nothing. */
private fun Card.textValues(fieldId: String): List<String> = when (val attributes = attributes) {
  is CardAttributes.Pokemon -> when (fieldId) {
    PokemonFieldIds.TYPES -> attributes.types
    PokemonFieldIds.SUPERTYPE -> listOf(attributes.supertype)
    PokemonFieldIds.SUBTYPES -> attributes.subtypes
    PokemonFieldIds.WEAKNESSES -> attributes.weaknesses.map { it.type }
    PokemonFieldIds.RESISTANCES -> attributes.resistances.map { it.type }
    PokemonFieldIds.EVOLVES_FROM -> attributes.evolvesFrom
    else -> sharedTextValues(fieldId)
  }

  CardAttributes.Unreadable -> sharedTextValues(fieldId)
}.filterNotNull()

private fun Card.sharedTextValues(fieldId: String): List<String?> = when (fieldId) {
  PokemonFieldIds.RARITY -> listOf(rarity)
  PokemonFieldIds.EXPANSION -> listOf(expansion.key.id)
  else -> emptyList()
}

/** The card's numbers for a field. A stat that is not a number, such as `*`, is left out. */
private fun Card.numberValues(fieldId: String): List<Double> = when (val attributes = attributes) {
  is CardAttributes.Pokemon -> when (fieldId) {
    PokemonFieldIds.HP -> listOf(attributes.hp?.value)
    PokemonFieldIds.RETREAT_COST -> listOf(attributes.convertedRetreatCost?.value)
    PokemonFieldIds.ATTACK_COST -> attributes.attacks.map { it.convertedEnergyCost }
    PokemonFieldIds.ATTACK_DAMAGE -> attributes.attacks.map { it.damage?.leadingNumber() }
    else -> emptyList()
  }

  CardAttributes.Unreadable -> emptyList()
}.mapNotNull { it?.toDouble() }

// GAP: no design says which number a printed damage such as `40+` or `30×` has. The mapper (#428) must agree with this.
private fun String.leadingNumber(): Int? = takeWhile { it in '0'..'9' }.toIntOrNull()
