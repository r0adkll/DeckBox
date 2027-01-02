package app.deckbox.network.demo

import app.deckbox.backend.contract.CardAttributesDto.Pokemon
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.ExpansionRefDto
import app.deckbox.backend.contract.PokemonNativeTextDto
import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.StatDto
import app.deckbox.backend.contract.TranslatedTextDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.core.games.Game
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

internal val UpdatedAt = Instant.parse("2026-12-01T00:00:00Z")

/** A demo expansion of [id], made of [cards]. */
internal fun demoExpansion(
  id: String,
  name: String,
  code: String,
  series: String,
  releaseDate: LocalDate,
  printedTotal: Int,
  legalities: Map<String, String>,
  language: String = "en",
  nameEn: String = name,
  cards: List<CardSpec>,
): DemoExpansion {
  val expansion = ExpansionDto(
    id = id,
    game = Game.Pokemon.slug,
    language = language,
    name = name,
    nameEn = nameEn,
    code = code,
    series = series,
    type = "core",
    total = cards.size,
    printedTotal = printedTotal,
    releaseDate = releaseDate,
    logo = DemoImages.logo(nameEn),
    symbol = DemoImages.symbol(code),
    updatedAt = UpdatedAt,
  )
  return DemoExpansion(expansion, cards.map { it.toDemoCard(expansion, legalities) })
}

/**
 * A card as the lists of demo data write it.
 *
 * @property nameEn null when the English name is not known, which makes the card incomplete
 * @property price see [DemoCard]
 * @property dollarPrice see [DemoCard]
 */
internal data class CardSpec(
  val number: Int,
  val name: String,
  val nameEn: String?,
  val rarity: String?,
  val price: Double?,
  val variants: List<String>,
  val attributes: Pokemon,
  val rules: List<String> = emptyList(),
  val dollarPrice: Double? = null,
)

private fun CardSpec.toDemoCard(expansion: ExpansionDto, legalities: Map<String, String>): DemoCard {
  val isJapanese = expansion.language == "ja"
  val id = "${expansion.id}-$number"
  val card = CardDto(
    id = id,
    game = expansion.game,
    language = expansion.language,
    name = name,
    nameEn = nameEn,
    number = "$number",
    printedNumber = "${number.toString().padStart(3, '0')}/${expansion.printedTotal.toString().padStart(3, '0')}",
    sortOrder = number,
    rarity = rarity,
    rarityCode = null,
    artist = "Demo data",
    rules = rules,
    images = listOf(DemoImages.card(id, attributes.types.firstOrNull() ?: attributes.supertype, nameEn)),
    expansion = ExpansionRefDto(expansion.id, expansion.name, expansion.nameEn, expansion.code),
    legalities = legalities,
    variants = variants.map { VariantDto(name = it) },
    attributes = if (isJapanese) attributes.withJapaneseText(rarity) else attributes,
    canonicalIncomplete = nameEn == null,
    updatedAt = UpdatedAt,
  )
  return DemoCard(card, price, currency = if (isJapanese) YEN else DOLLAR, dollarPrice = dollarPrice)
}

/**
 * A Pokémon card.
 *
 * @param stage `Basic`, or `Stage 1` or `Stage 2` with [from]
 * @param types as [energies]
 * @param weakness as [energies]
 * @param resistance as [energies]
 */
internal fun pokemon(
  number: Int,
  name: String,
  types: String,
  hp: Int,
  rarity: String,
  price: Double?,
  attacks: List<Pokemon.Attack>,
  stage: String = "Basic",
  from: String? = null,
  weakness: String = "",
  resistance: String = "",
  retreat: Int = 1,
  ability: Pokemon.Ability? = null,
  subtypes: List<String> = emptyList(),
  nameEn: String? = name,
  variants: List<String> = listOf("normal", "reverseHolofoil"),
  regulationMark: String? = null,
  rules: List<String> = emptyList(),
) = CardSpec(
  number = number,
  name = name,
  nameEn = nameEn,
  rarity = rarity,
  price = price,
  variants = variants,
  rules = rules,
  attributes = attributes(supertype = "Pokémon", subtypes = listOf(stage) + subtypes).copy(
    types = energies(types),
    hp = StatDto("$hp", hp),
    evolvesFrom = listOfNotNull(from),
    abilities = listOfNotNull(ability),
    attacks = attacks,
    weaknesses = energies(weakness).map { Pokemon.TypeEffect(it, "×2") },
    resistances = energies(resistance).map { Pokemon.TypeEffect(it, "-30") },
    retreatCost = List(retreat) { "Colorless" },
    convertedRetreatCost = StatDto("$retreat", retreat),
    regulationMark = regulationMark,
  ),
)

/** A Trainer, or with [supertype] an Energy. */
internal fun trainer(
  number: Int,
  name: String,
  subtype: String,
  text: String,
  rarity: String?,
  price: Double?,
  nameEn: String? = name,
  supertype: String = "Trainer",
  types: String = "",
  variants: List<String> = listOf("normal", "reverseHolofoil"),
) = CardSpec(
  number = number,
  name = name,
  nameEn = nameEn,
  rarity = rarity,
  price = price,
  variants = variants,
  rules = listOf(text).filter { it.isNotEmpty() },
  attributes = attributes(supertype, listOf(subtype)).copy(types = energies(types)),
)

/** @param cost as [energies] */
internal fun attack(name: String, cost: String, damage: String? = null, text: String? = null) =
  Pokemon.Attack(energies(cost), cost.length, name, text, damage)

internal fun ability(name: String, text: String) = Pokemon.Ability("Ability", name, text)

private fun attributes(supertype: String, subtypes: List<String>) = Pokemon(
  supertype = supertype,
  subtypes = subtypes,
  types = emptyList(),
  hp = null,
  level = null,
  evolvesFrom = emptyList(),
  ancientTrait = null,
  abilities = emptyList(),
  attacks = emptyList(),
  weaknesses = emptyList(),
  resistances = emptyList(),
  retreatCost = emptyList(),
  convertedRetreatCost = null,
  nationalPokedexNumbers = emptyList(),
  flavorText = null,
  regulationMark = null,
)

/** Energy types by letter: `RRC` is two Fire and a Colorless. */
private fun energies(letters: String): List<String> = letters.map { EnergyLetters.getValue(it) }

private val EnergyLetters = mapOf(
  'G' to "Grass",
  'R' to "Fire",
  'W' to "Water",
  'L' to "Lightning",
  'P' to "Psychic",
  'F' to "Fighting",
  'D' to "Darkness",
  'M' to "Metal",
  'C' to "Colorless",
)

/** Adds the values as printed in Japanese, and the attacks and abilities as their English translation. */
private fun Pokemon.withJapaneseText(rarity: String?): Pokemon = copy(
  abilities = abilities.map { it.copy(type = "特性") },
  native = PokemonNativeTextDto(
    supertype = supertype.inJapanese(),
    subtypes = subtypes.map { it.inJapanese() },
    types = types.map { it.inJapanese() },
    weaknessTypes = weaknesses.map { it.type.inJapanese() },
    resistanceTypes = resistances.map { it.type.inJapanese() },
    retreatCost = retreatCost.map { it.inJapanese() },
    attackCosts = attacks.map { attack -> attack.cost.map { it.inJapanese() } },
    evolvesFrom = evolvesFrom.map { it.inJapanese() },
    rarity = rarity?.inJapanese(),
  ),
  translation = PokemonTranslationDto(
    abilities = abilities.map { ability -> ability.name.inEnglish()?.copy(type = "Ability") },
    attacks = attacks.map { it.name.inEnglish() },
  ).takeIf { (it.abilities + it.attacks).any { text -> text != null } },
)

private fun String.inEnglish(): TranslatedTextDto? = JapaneseTexts[this]?.let { TranslatedTextDto(name = it) }

private fun String?.inJapanese(): String = JapaneseValues[this] ?: orEmpty()
