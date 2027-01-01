package app.deckbox.network.demo

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.TextMatch
import kotlinx.datetime.LocalDate

// Search as the backend defines it: design 0002, "Search". `:ui:filter` has the same rules over domain cards. They are
// not shared, because a data module cannot depend on a ui module and this one is temporary.

/** Why the backend would refuse this query, or null if it would not. */
internal fun CardQuery.invalidReason(): String? = clauses.firstNotNullOfOrNull { it.invalidReason() }

private fun Clause.invalidReason(negated: Boolean = false): String? {
  val (fieldId, operator) = when (this) {
    is Clause.AnyOf -> field to Operator.AnyOf
    is Clause.Equals -> field to Operator.Equals
    is Clause.Contains -> field to Operator.Contains
    is Clause.Range -> field to Operator.Range
    is Clause.Not -> return clause.invalidReason(negated = true)
  }
  val field = PokemonSearchSchema.fields.find { it.id == fieldId } ?: return "no field $fieldId"
  return when {
    operator !in field.operators -> "$fieldId does not allow $operator"
    negated && Operator.Not !in field.operators -> "$fieldId does not allow ${Operator.Not}"
    this is Clause.Contains && value.isBlank() -> "blank value for $fieldId"
    else -> null
  }
}

internal fun CardQuery.matches(card: CardDto): Boolean =
  text?.matches(card) != false && clauses.all { it.matches(card) }

private fun TextMatch.matches(card: CardDto): Boolean = listOfNotNull(card.name, card.nameEn).any { name ->
  when (mode) {
    TextMatch.Mode.Contains -> name.contains(text, ignoreCase = true)
    TextMatch.Mode.Prefix -> name.startsWith(text, ignoreCase = true)
    TextMatch.Mode.Exact -> name.equals(text, ignoreCase = true)
  }
}

private fun Clause.matches(card: CardDto): Boolean = when (this) {
  is Clause.AnyOf -> card.textValues(field).any { it in values }
  is Clause.Equals -> value in card.textValues(field)
  is Clause.Contains -> card.textValues(field).any { it.contains(value, ignoreCase = true) }
  is Clause.Range -> card.numberValues(field).any { it >= (min ?: it) && it <= (max ?: it) }
  is Clause.Not -> !clause.matches(card)
}

private fun CardDto.textValues(fieldId: String): List<String> {
  val pokemon = attributes as? CardAttributesDto.Pokemon
  return when (fieldId) {
    PokemonFieldIds.RARITY -> listOf(rarity)
    PokemonFieldIds.EXPANSION -> listOf(expansion.id)
    PokemonFieldIds.TYPES -> pokemon?.types
    PokemonFieldIds.SUPERTYPE -> listOf(pokemon?.supertype)
    PokemonFieldIds.SUBTYPES -> pokemon?.subtypes
    PokemonFieldIds.WEAKNESSES -> pokemon?.weaknesses?.map { it.type }
    PokemonFieldIds.RESISTANCES -> pokemon?.resistances?.map { it.type }
    PokemonFieldIds.EVOLVES_FROM -> pokemon?.evolvesFrom
    else -> null
  }.orEmpty().filterNotNull()
}

private fun CardDto.numberValues(fieldId: String): List<Double> {
  val pokemon = attributes as? CardAttributesDto.Pokemon ?: return emptyList()
  return when (fieldId) {
    PokemonFieldIds.HP -> listOf(pokemon.hp?.value)
    PokemonFieldIds.RETREAT_COST -> listOf(pokemon.convertedRetreatCost?.value)
    PokemonFieldIds.ATTACK_COST -> pokemon.attacks.map { it.convertedEnergyCost }
    // `40+` counts as 40 and `10×` as 10
    PokemonFieldIds.ATTACK_DAMAGE -> pokemon.attacks.map { attack ->
      attack.damage?.takeWhile { it in '0'..'9' }?.toIntOrNull()
    }
    else -> emptyList()
  }.mapNotNull { it?.toDouble() }
}

/**
 * The order of the results. Only the first key runs in the query's direction: a card without it is last either way,
 * and ties ascend.
 */
internal fun CardQuery.order(releaseDate: (CardDto) -> LocalDate?): Comparator<DemoCard> = when (sort) {
  Sort.Release -> firstBy(isDescending) { releaseDate(it.card) }.thenBy(nullsLast()) { it.card.sortOrder }
  Sort.Name -> firstBy(isDescending) { it.card.name.lowercase() }
  Sort.Number -> firstBy(isDescending) { it.card.sortOrder }
  Sort.Price -> firstBy(isDescending) { it.nearMintPrice }
}.thenBy { it.card.id }

private fun <K : Comparable<K>> firstBy(descending: Boolean, key: (DemoCard) -> K?): Comparator<DemoCard> =
  compareBy(if (descending) nullsLast(reverseOrder()) else nullsLast(naturalOrder()), key)
