package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.CardAttributesDto.Pokemon
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ImageDto
import app.deckbox.backend.contract.PokemonNativeTextDto
import app.deckbox.backend.contract.StatDto
import app.deckbox.backend.scrydex.dto.ScrydexImage
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.English
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.TypeEffect
import kotlin.time.Instant

/**
 * This card as the server and direct mode send it. Design 0001, section 3 and Appendix A; design 0002, "Wire types".
 *
 * @param receivedAt when Scrydex answered, which is the time of the card and of its prices. Take it from
 * `ScrydexResponse.answeredAt`, not from a device's clock (design 0002, amendment 6).
 * @param hasPrices whether the request asked for prices. Without them the price lists are absent, which never
 * overwrites stored ones. With them a variant that has none has an empty list.
 * @param hasGradedPrices whether the plan has graded prices. If not, their list is absent unless there are some.
 * @param nextPriceRefreshNotBefore see [app.deckbox.backend.contract.VariantDto]
 */
fun ScrydexPokemonCard.toCardDto(
  receivedAt: Instant,
  hasPrices: Boolean = true,
  hasGradedPrices: Boolean = false,
  nextPriceRefreshNotBefore: Instant? = null,
): CardDto {
  val language = languageCode.toLanguage()
  val isEnglish = language == ENGLISH
  val english = if (isEnglish) printedInEnglish() else translation?.en ?: English()
  val nameEn = english.name.name()
  val attributes = toAttributes(english, isEnglish)
  val expansion = expansionRef(isEnglish)
  return CardDto(
    id = id,
    game = POKEMON_GAME,
    language = language,
    // Every card has a name so far. Without one, its id is better than a blank.
    name = name.name() ?: nameEn ?: id,
    nameEn = nameEn,
    number = number.orNullIfBlank() ?: id.removePrefix("${expansion.id}-"),
    printedNumber = printedNumber.orNullIfBlank(),
    sortOrder = expansionSortOrder,
    rarity = canonical(rarity.toRarity(), english.rarity.toRarity(), Vocabulary.None),
    rarityCode = rarityCode.orNullIfBlank(),
    artist = artist.text(),
    rules = rules.map { it.decoded() },
    images = images.mapNotNull { it.toDto() },
    expansion = expansion,
    legalities = legalities.toMap(),
    variants = variants.mapNotNull {
      it.toVariantDto(receivedAt.takeIf { hasPrices }, nextPriceRefreshNotBefore, hasGradedPrices)
    },
    attributes = attributes,
    canonicalIncomplete = nameEn == null || attributes.isIncomplete(),
    updatedAt = receivedAt,
  )
}

private fun ScrydexPokemonCard.toAttributes(english: English, isEnglish: Boolean): Pokemon {
  val supertypeEn = canonical(supertype, english.supertype, Supertypes)
  val missing = missingSubtypes(english, supertypeEn, isEnglish)
  val englishAttacks = english.attacks.linedUpWith(attacks)
  val hp = hp.toStat()
  return Pokemon(
    supertype = supertypeEn,
    subtypes = canonical(subtypes, english.subtypes, Subtypes) + missing.map { it.english },
    types = canonical(types, english.types, EnergyTypes),
    hp = hp,
    level = level.orNullIfBlank(),
    evolvesFrom = canonical(evolvesFrom, english.evolvesFrom, Vocabulary.None).map { it.name() },
    ancientTrait = ancientTrait?.toDto(),
    abilities = abilities.map { it.toDto() },
    attacks = attacks.mapIndexed { index, attack ->
      Pokemon.Attack(
        cost = canonical(attack.cost, englishAttacks?.get(index)?.cost.orEmpty(), EnergyTypes),
        convertedEnergyCost = attack.convertedEnergyCost?.leadingNumber(),
        name = attack.name.name().orEmpty(),
        text = attack.text.text(),
        damage = attack.damage.orNullIfBlank(),
      )
    },
    weaknesses = weaknesses.toDtos(english.weaknesses),
    resistances = resistances.toDtos(english.resistances),
    retreatCost = canonical(retreatCost, english.retreatCost, EnergyTypes),
    // Scrydex mostly leaves it out where the retreat is free
    convertedRetreatCost = convertedRetreatCost.toStat()
      ?: StatDto("0", 0).takeIf { supertypeEn == POKEMON && hp != null && retreatCost.isEmpty() },
    nationalPokedexNumbers = nationalPokedexNumbers,
    flavorText = flavorText.text(),
    regulationMark = regulationMark.orNullIfBlank(),
    native = if (isEnglish) null else toNative(missing),
    translation = if (isEnglish) null else english.toTranslation(this),
  )
}

/** The values as printed. Each list lines up with its canonical one. */
private fun ScrydexPokemonCard.toNative(missing: List<MissingSubtype>) = PokemonNativeTextDto(
  supertype = supertype.orNullIfBlank(),
  subtypes = subtypes + missing.map { it.printed },
  types = types,
  weaknessTypes = weaknesses.map { it.type },
  resistanceTypes = resistances.map { it.type },
  retreatCost = retreatCost,
  attackCosts = attacks.map { it.cost },
  evolvesFrom = evolvesFrom.map { it.tidied() },
  rarity = rarity.toRarity(),
)

/** @property printed the word on the card that stands for it */
private class MissingSubtype(val english: String, val printed: String)

/**
 * The subtypes that deck checks need and Scrydex leaves out, in the printed list as well as in the translation. Design
 * 0001, section 3 (amendment 7, A5).
 */
private fun ScrydexPokemonCard.missingSubtypes(
  english: English,
  supertype: String?,
  isEnglish: Boolean,
): List<MissingSubtype> = buildList {
  val printedName = name.name().orEmpty()
  if (supertype == ENERGY && subtypes.isEmpty()) {
    when {
      printedName.startsWith("$BASIC ") -> add(MissingSubtype(BASIC, BASIC))
      printedName.startsWith("基本") -> add(MissingSubtype(BASIC, "基本"))
    }
  }
  if (!isEnglish) {
    val isAceSpec = ACE_SPEC in listOf(rarity, english.rarity) || english.rules.any { it.isAceSpecRule() }
    if (isAceSpec) add(MissingSubtype(ACE_SPEC, ACE_SPEC))
    if (supertype == POKEMON && printedName.startsWith("かがやく")) add(MissingSubtype(RADIANT, "かがやく"))
  }
}.filter { it.english !in canonical(subtypes, english.subtypes, Subtypes) }

private fun String.isAceSpecRule() =
  "You can't have more than 1 ACE SPEC card in your deck." in decoded().replace('’', '\'')

/**
 * Whether a value that deck checks read is unknown. A Pokémon or Energy without subtypes is one, because a check cannot
 * tell what it is. An unknown "evolves from" is not. Design 0001, section 3.
 */
private fun Pokemon.isIncomplete(): Boolean =
  supertype == null ||
    (subtypes.isEmpty() && supertype in listOf(POKEMON, ENERGY)) ||
    null in subtypes ||
    null in types ||
    null in retreatCost ||
    weaknesses.any { it.type == null } ||
    resistances.any { it.type == null } ||
    attacks.any { null in it.cost }

private fun List<TypeEffect>.toDtos(english: List<TypeEffect>): List<Pokemon.TypeEffect> =
  canonical(map { it.type }, english.map { it.type }, EnergyTypes)
    .mapIndexed { index, type -> Pokemon.TypeEffect(type, this[index].value.orNullIfBlank()) }

private fun ScrydexPokemonCard.Ability.toDto() =
  Pokemon.Ability(type = type.orNullIfBlank(), name = name.name().orEmpty(), text = text.text())

/** The format is in lower case, to match the app's ids of deck formats. */
private fun List<ScrydexPokemonCard.Legality>.toMap(): Map<String, String> = buildMap {
  for ((format, status) in this@toMap) if (format != null && status != null) put(format.lowercase(), status)
}

/** A size that is missing is the nearest one. Null if there is none at all. */
internal fun ScrydexImage.toDto(): ImageDto? {
  return ImageDto(
    type = type.orNullIfBlank() ?: "front",
    small = small ?: medium ?: large ?: return null,
    medium = medium ?: large ?: small ?: return null,
    large = large ?: medium ?: small ?: return null,
  )
}

private fun String?.toStat(): StatDto? = this?.trim().orNullIfBlank()?.let { StatDto(it, it.toIntOrNull()) }

/** `2+` is 2, as the filters read printed damage. Null without a digit at the start. */
private fun String.leadingNumber(): Int? = takeWhile { it in '0'..'9' }.toIntOrNull()
