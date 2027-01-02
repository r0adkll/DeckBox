package app.deckbox.backend.scrydex.query

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.backend.scrydex.query.ScrydexQuery.Reason
import app.deckbox.backend.scrydex.query.ScrydexQuery.Refused

/**
 * This search of Pokémon cards in Scrydex's query syntax. Design 0002, "Direct mode differs, by accepted decision" says
 * how each clause is written and what it finds, and `docs/research/scrydex-live-verification.md` what was measured.
 *
 * A failed request costs a credit too. So a query that the server would answer with a `400`, and one in a form that was
 * seen to fail or to find the wrong cards, is [Refused].
 *
 * The [page][CardQuery.page] is not part of the result: it is a parameter of its own.
 */
fun CardQuery.toScrydexQuery(): ScrydexQuery = refusal() ?: ScrydexQuery.Ready(
  q = (listOfNotNull(text?.render()) + clauses.map { it.render() } + NOT_POCKET).joinToString(" "),
  orderBy = orderBy(),
)

private fun CardQuery.refusal(): Refused? =
  text?.text?.refusal()
    ?: clauses.firstNotNullOfOrNull { it.refusal() }
    ?: refused("Scrydex does not sort by price").takeIf { sort == Sort.Price }

private fun Clause.refusal(negated: Boolean = false): Refused? = when (this) {
  is Clause.AnyOf -> schemaRefusal(field, Operator.AnyOf, negated)
    ?: refused("no values for $field").takeIf { values.isEmpty() }
    ?: values.firstNotNullOfOrNull { it.refusal() }
  is Clause.Equals -> schemaRefusal(field, Operator.Equals, negated) ?: value.refusal()
  is Clause.Contains -> schemaRefusal(field, Operator.Contains, negated) ?: value.refusal()
  is Clause.Range -> schemaRefusal(field, Operator.Range, negated) ?: refusal(negated)
  is Clause.Not -> clause.refusal(!negated)
}

private fun schemaRefusal(fieldId: String, operator: Operator, negated: Boolean): Refused? {
  // The id is not repeated: one that is unknown can be any text
  val field = PokemonSearchSchema.fields.find { it.id == fieldId } ?: return refused("an unknown field")
  return when {
    operator !in field.operators -> refused("$fieldId does not allow $operator")
    negated && Operator.Not !in field.operators -> refused("$fieldId does not allow ${Operator.Not}")
    fieldId !in ScrydexFields -> refused("Scrydex cannot be asked for $fieldId")
    else -> null
  }
}

private fun Clause.Range.refusal(negated: Boolean): Refused? {
  val bounds = listOfNotNull(min, max)
  return when {
    negated -> refused("a negated range finds nothing")
    bounds.isEmpty() -> refused("a range without a bound")
    // All of these stats are whole numbers
    bounds.any { it < 0 || it != it.toInt().toDouble() } -> refused("a bound that is not a whole number")
    bounds.first() > bounds.last() -> refused("a range with its bounds the wrong way round")
    else -> null
  }
}

/** Why this value cannot be sent. `\"` is a `400`, `\*` finds nothing, and no other way to write these is known. */
private fun String.refusal(): Refused? = when {
  isBlank() -> refused("a blank value")
  any { it in "\"*\\" } -> Refused(Reason.Character, "a value has a character that cannot be searched for")
  else -> null
}

private fun refused(detail: String) = Refused(Reason.Query, detail)

private fun TextMatch.render(): String = when (mode) {
  TextMatch.Mode.Contains -> "name:\"*$text*\""
  TextMatch.Mode.Prefix -> "name:\"$text*\""
  TextMatch.Mode.Exact -> "!name:\"$text\""
}

private fun Clause.render(negated: Boolean = false): String = when (this) {
  is Clause.AnyOf -> renderChoice(field, values, negated)
  is Clause.Equals -> renderChoice(field, listOf(value), negated)
  is Clause.Contains -> "${if (negated) "-" else ""}${scrydexField(field)}:\"*$value*\""
  is Clause.Range -> "${scrydexField(field)}:[${min.toBound()} TO ${max.toBound()}]"
  is Clause.Not -> clause.render(!negated)
}

/**
 * - `!field:"x"` is exact. Without the `!` a value also finds longer ones, in any letter case.
 * - Nobody has tried whether several exact values can be joined with `OR`, so they are not exact here (test 1 in
 *   Appendix C of design 0002).
 * - `field:(a OR b)` is a `500` and `-!field:"x"` a `400`.
 */
private fun renderChoice(field: String, values: List<String>, negated: Boolean): String {
  val name = scrydexField(field)
  val spellings = values.flatMap { listOfNotNull(it, OtherSpellings[field to it]) }.distinct()
  return when {
    negated -> spellings.joinToString(" ") { "-$name:\"$it\"" }
    spellings.size == 1 -> "!$name:\"${spellings.single()}\""
    else -> spellings.joinToString(" OR ", prefix = "(", postfix = ")") { "$name:\"$it\"" }
  }
}

private fun Double?.toBound(): String = this?.toInt()?.toString() ?: "*"

/** Keys after the first always ascend. Design 0002, "Search". */
private fun CardQuery.orderBy(): String {
  val direction = if (isDescending) "-" else ""
  return direction + when (sort) {
    Sort.Release -> "expansion.release_date,expansion_sort_order"
    Sort.Name -> "name"
    Sort.Number -> "expansion_sort_order"
    Sort.Price -> error("refused")
  }
}

private fun scrydexField(id: String): String = ScrydexFields.getValue(id)

/** Scrydex's names of the fields that can be searched. Attack damage is missing because Scrydex compares it as text. */
private val ScrydexFields: Map<String, String> = mapOf(
  PokemonFieldIds.TYPES to "types",
  PokemonFieldIds.SUPERTYPE to "supertype",
  PokemonFieldIds.SUBTYPES to "subtypes",
  PokemonFieldIds.RARITY to "rarity",
  PokemonFieldIds.EXPANSION to "expansion.id",
  PokemonFieldIds.HP to "hp",
  PokemonFieldIds.RETREAT_COST to "converted_retreat_cost",
  PokemonFieldIds.ATTACK_COST to "attacks.converted_energy_cost",
  PokemonFieldIds.WEAKNESSES to "weaknesses.type",
  PokemonFieldIds.RESISTANCES to "resistances.type",
  PokemonFieldIds.EVOLVES_FROM to "evolves_from",
)

/** By field and canonical value: how some Japanese cards spell it. The mapper gives them the canonical value. */
private val OtherSpellings: Map<Pair<String, String>, String> = mapOf(
  (PokemonFieldIds.SUBTYPES to "MEGA") to "Mega",
  (PokemonFieldIds.RARITY to "Rare Secret") to "Secret Rare",
)

/** Pokémon TCG Pocket cards are hidden everywhere. */
private const val NOT_POCKET = "-expansion.is_online_only:true"
