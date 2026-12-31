package app.deckbox.games.pokemon.ui

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.cards.TranslatedText

/** Text of a card. [language] is the code it is printed in, or null for English, which needs no tag. */
internal data class CardText(val text: String, val language: String? = null)

/** What the attributes block shows of a card, in one [CardTextMode]. Symbols are tokens. */
internal data class PokemonAttributesText(
  val hp: String? = null,
  val types: List<String> = emptyList(),
  val subtypes: List<CardText> = emptyList(),
  val ancientTrait: Ability? = null,
  val abilities: List<Ability> = emptyList(),
  val attacks: List<Attack> = emptyList(),
  val rules: List<CardText> = emptyList(),
  val weaknesses: List<Effect> = emptyList(),
  val resistances: List<Effect> = emptyList(),
  val retreatCost: List<String> = emptyList(),
  val flavorText: CardText? = null,
) {
  data class Ability(val type: CardText?, val name: CardText, val text: CardText?)

  data class Attack(val cost: List<String>, val name: CardText, val text: CardText?, val damage: String?)

  data class Effect(val type: String, val value: String?)
}

/**
 * Chooses the text of every field for [mode]. Design 0006, section 2 ("Card text").
 *
 * In [CardTextMode.English] each name and text falls back on its own to the printed one. Symbols do not follow the
 * mode: they are the canonical values, or the printed ones where those are unknown.
 */
internal fun Card.attributesText(mode: CardTextMode): PokemonAttributesText {
  val attributes = attributes as? CardAttributes.Pokemon
  val translation = attributes?.translation.takeIf { mode == CardTextMode.English }
  val native = attributes?.native

  fun printed(text: String) = CardText(text, language.takeIf { it != ENGLISH })
  fun shown(translated: String?, printed: String) = translated.known()?.let { CardText(it) } ?: printed(printed)
  fun shownOrNull(translated: String?, printed: String?) =
    if (translated.known() == null && printed.known() == null) null else shown(translated, printed.orEmpty())

  val rules = rules.mapIndexed { index, rule -> shown(translation?.rules.at(index, rules.size), rule) }
  if (attributes == null) return PokemonAttributesText(rules = rules)

  fun ability(ability: CardAttributes.Pokemon.Ability, translated: TranslatedText?) = PokemonAttributesText.Ability(
    type = shownOrNull(translated?.type, ability.type),
    name = shown(translated?.name, ability.name),
    text = shownOrNull(translated?.text, ability.text),
  )

  fun effects(effects: List<CardAttributes.Pokemon.TypeEffect>, nativeTypes: List<String?>?) =
    symbols(effects.map { it.type }, nativeTypes)
      .zip(effects) { type, effect -> PokemonAttributesText.Effect(type, effect.value.known()) }

  return PokemonAttributesText(
    hp = attributes.hp?.raw.known(),
    types = symbols(attributes.types, native?.types),
    subtypes = attributes.subtypes.mapIndexedNotNull { index, subtype ->
      val nativeSubtype = native?.subtypes.at(index, attributes.subtypes.size)?.let(::printed)
      val english = subtype?.let { CardText(it) }
      if (mode == CardTextMode.Printed) nativeSubtype ?: english else english ?: nativeSubtype
    },
    ancientTrait = attributes.ancientTrait?.let { ability(it, translation?.ancientTrait) },
    abilities = attributes.abilities.mapIndexed { index, ability ->
      ability(ability, translation?.abilities.at(index, attributes.abilities.size))
    },
    attacks = attributes.attacks.mapIndexed { index, attack ->
      val translated = translation?.attacks.at(index, attributes.attacks.size)
      PokemonAttributesText.Attack(
        cost = symbols(attack.cost, native?.attackCosts.at(index, attributes.attacks.size)),
        name = shown(translated?.name, attack.name),
        text = shownOrNull(translated?.text, attack.text),
        damage = attack.damage.known(),
      )
    },
    rules = rules,
    weaknesses = effects(attributes.weaknesses, native?.weaknessTypes),
    resistances = effects(attributes.resistances, native?.resistanceTypes),
    retreatCost = symbols(attributes.retreatCost, native?.retreatCost),
    flavorText = shownOrNull(translation?.flavorText, attributes.flavorText),
  )
}

private const val ENGLISH = "en"

/** Drawn for a symbol of which not even the printed value is known. */
private const val UNKNOWN_SYMBOL = "?"

private fun symbols(canonical: List<String?>, native: List<String?>?): List<String> =
  canonical.mapIndexed { index, value -> value ?: native.at(index, canonical.size).known() ?: UNKNOWN_SYMBOL }

private fun String?.known(): String? = takeUnless { it.isNullOrBlank() }

/** The element at [index], unless this list does not line up with one of [size]. */
private fun <T> List<T>?.at(index: Int, size: Int): T? = this?.takeIf { it.size == size }?.get(index)
