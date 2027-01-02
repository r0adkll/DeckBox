package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.TranslatedTextDto
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Ability
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.English

/** This list if each entry stands beside one of [printed], or null. Design 0001, section 3 (amendment 2, A2). */
internal fun <T> List<T>.linedUpWith(printed: List<*>): List<T>? = takeIf { it.size == printed.size }

/**
 * The canonical value of each [printed] one: its translation, or what [vocabulary] has for it, or null if neither
 * knows it.
 */
internal fun canonical(printed: List<String?>, translated: List<String?>, vocabulary: Vocabulary): List<String?> {
  val linedUp = translated.linedUpWith(printed)
  return printed.mapIndexed { index, value -> canonical(value, linedUp?.get(index), vocabulary) }
}

internal fun canonical(printed: String?, translated: String?, vocabulary: Vocabulary): String? =
  (translated.orNullIfBlank() ?: printed?.let(vocabulary::get))?.let(::oneSpelling)

/** The card's own values and texts in place of a translation, because a card in English has none. */
internal fun ScrydexPokemonCard.printedInEnglish() = English(
  name = name,
  rarity = rarity,
  supertype = supertype,
  subtypes = subtypes,
  types = types,
  evolvesFrom = evolvesFrom,
  rules = rules,
  attacks = attacks,
  weaknesses = weaknesses,
  resistances = resistances,
  retreatCost = retreatCost,
)

/** The English texts beside those of [card]. Null if there are none, and then nothing can be switched to English. */
internal fun English.toTranslation(card: ScrydexPokemonCard): PokemonTranslationDto? = PokemonTranslationDto(
  abilities = abilities.textsBeside(card.abilities) { it.toTranslated(type = it.type.orNullIfBlank()) },
  attacks = attacks.textsBeside(card.attacks) { translated(it.name, it.text) },
  rules = rules.textsBeside(card.rules) { it.text() },
  ancientTrait = ancientTrait?.takeIf { card.ancientTrait != null }?.toTranslated(type = null),
  flavorText = flavorText.text(),
).takeUnless { it == PokemonTranslationDto() }

/** Empty if the lists do not line up, or if there is no text in any entry. */
private fun <T, R : Any> List<T>.textsBeside(printed: List<*>, text: (T) -> R?): List<R?> =
  linedUpWith(printed)?.map(text)?.takeIf { texts -> texts.any { it != null } }.orEmpty()

private fun Ability.toTranslated(type: String?) = translated(name, text, type)

private fun translated(name: String?, text: String?, type: String? = null): TranslatedTextDto? =
  TranslatedTextDto(name.name(), text.text(), type).takeUnless { it == TranslatedTextDto() }
