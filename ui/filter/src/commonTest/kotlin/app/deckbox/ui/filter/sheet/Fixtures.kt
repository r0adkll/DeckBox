package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardAttributes.Pokemon.Attack
import app.deckbox.core.cards.CardAttributes.Pokemon.TypeEffect
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.PokemonNativeText
import app.deckbox.core.cards.Stat
import app.deckbox.core.games.Game

internal fun filterOf(vararg selections: Pair<String, FieldSelection>) = SearchFilter(mapOf(*selections))

internal fun expansion(id: String, language: String = "en") = Expansion(
  key = ExpansionKey.of(Game.Pokemon, language, id),
  name = id,
  nameEn = null,
  code = null,
  series = null,
  type = null,
  total = null,
  printedTotal = null,
  releaseDate = null,
  logo = null,
  symbol = null,
)

/**
 * A card with what the backend would index for it, written by hand: the rows of design 0002's `card_facets`.
 *
 * @property facets text or numbers by field id
 */
internal class IndexedCard(val card: Card, private val facets: Map<String, List<Any>>) {
  fun texts(field: String): List<String> = facets[field].orEmpty().filterIsInstance<String>()
  fun numbers(field: String): List<Double> = facets[field].orEmpty().filterIsInstance<Number>().map { it.toDouble() }
}

private fun card(id: String, language: String, expansion: String, rarity: String?, attributes: CardAttributes) = Card(
  key = CardKey.of(Game.Pokemon, language, id),
  name = id,
  nameEn = null,
  number = "1",
  printedNumber = null,
  sortOrder = null,
  rarity = rarity,
  rarityCode = null,
  artist = null,
  rules = emptyList(),
  images = emptyList(),
  expansion = ExpansionSummary(ExpansionKey.of(Game.Pokemon, language, expansion), expansion, null, null),
  legalities = emptyMap(),
  variants = emptyList(),
  attributes = attributes,
)

private fun attack(cost: Int?, damage: String?) = Attack(emptyList(), cost, "Attack", text = null, damage = damage)

private val Trainer = CardAttributes.Pokemon(
  supertype = "Trainer",
  subtypes = listOf("Item"),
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

/** Has a value for every field of the schema. */
internal val Charizard = IndexedCard(
  card = card(
    id = "base1-4",
    language = "en",
    expansion = "base1",
    rarity = "Rare Holo",
    attributes = Trainer.copy(
      supertype = "Pokémon",
      subtypes = listOf("Stage 2"),
      types = listOf("Fire"),
      hp = Stat("120", 120),
      evolvesFrom = listOf("Charmeleon"),
      attacks = listOf(attack(cost = 4, damage = "100"), attack(cost = 0, damage = null)),
      weaknesses = listOf(TypeEffect("Water", "×2")),
      resistances = listOf(TypeEffect("Fighting", "-30")),
      convertedRetreatCost = Stat("3", 3),
    ),
  ),
  facets = mapOf(
    PokemonFieldIds.TYPES to listOf("Fire"),
    PokemonFieldIds.SUPERTYPE to listOf("Pokémon"),
    PokemonFieldIds.SUBTYPES to listOf("Stage 2"),
    PokemonFieldIds.RARITY to listOf("Rare Holo"),
    PokemonFieldIds.EXPANSION to listOf("base1"),
    PokemonFieldIds.HP to listOf(120),
    PokemonFieldIds.RETREAT_COST to listOf(3),
    PokemonFieldIds.ATTACK_COST to listOf(4, 0),
    PokemonFieldIds.ATTACK_DAMAGE to listOf(100),
    PokemonFieldIds.WEAKNESSES to listOf("Water"),
    PokemonFieldIds.RESISTANCES to listOf("Fighting"),
    PokemonFieldIds.EVOLVES_FROM to listOf("Charmeleon"),
  ),
)

/** Its canonical values are English and its printed ones Japanese. One type and the rarity are unknown. */
internal val JapaneseCharizard = IndexedCard(
  card = card(
    id = "sv3_ja-66",
    language = "ja",
    expansion = "sv3_ja",
    rarity = null,
    attributes = Trainer.copy(
      supertype = "Pokémon",
      subtypes = listOf("Stage 2", "ex"),
      types = listOf("Darkness", null),
      hp = Stat("330", 330),
      evolvesFrom = listOf("Charmeleon"),
      attacks = listOf(attack(cost = 2, damage = "180+")),
      weaknesses = listOf(TypeEffect("Grass", "×2")),
      convertedRetreatCost = Stat("2", 2),
      native = PokemonNativeText(
        supertype = "ポケモン",
        subtypes = listOf("2進化", "ex"),
        types = listOf("悪", "謎"),
        weaknessTypes = listOf("草"),
        evolvesFrom = listOf("リザード"),
        rarity = "RR",
      ),
      canonicalIncomplete = true,
    ),
  ),
  facets = mapOf(
    PokemonFieldIds.TYPES to listOf("Darkness"),
    PokemonFieldIds.SUPERTYPE to listOf("Pokémon"),
    PokemonFieldIds.SUBTYPES to listOf("Stage 2", "ex"),
    PokemonFieldIds.EXPANSION to listOf("sv3_ja"),
    PokemonFieldIds.HP to listOf(330),
    PokemonFieldIds.RETREAT_COST to listOf(2),
    PokemonFieldIds.ATTACK_COST to listOf(2),
    PokemonFieldIds.ATTACK_DAMAGE to listOf(180),
    PokemonFieldIds.WEAKNESSES to listOf("Grass"),
    PokemonFieldIds.EVOLVES_FROM to listOf("Charmeleon"),
  ),
)

/** Its HP and damage are not numbers. */
internal val OddStats = IndexedCard(
  card = card(
    id = "odd-1",
    language = "en",
    expansion = "odd",
    rarity = "Common",
    attributes = Trainer.copy(
      supertype = "Pokémon",
      subtypes = listOf("Basic"),
      types = listOf("Fire", "Water"),
      hp = Stat("*", null),
      attacks = listOf(attack(cost = 1, damage = "X"), attack(cost = null, damage = "")),
      convertedRetreatCost = Stat("0", 0),
    ),
  ),
  facets = mapOf(
    PokemonFieldIds.TYPES to listOf("Fire", "Water"),
    PokemonFieldIds.SUPERTYPE to listOf("Pokémon"),
    PokemonFieldIds.SUBTYPES to listOf("Basic"),
    PokemonFieldIds.RARITY to listOf("Common"),
    PokemonFieldIds.EXPANSION to listOf("odd"),
    PokemonFieldIds.RETREAT_COST to listOf(0),
    PokemonFieldIds.ATTACK_COST to listOf(1),
  ),
)

internal val Potion = IndexedCard(
  card = card("base1-94", "en", "base1", "Common", Trainer),
  facets = mapOf(
    PokemonFieldIds.SUPERTYPE to listOf("Trainer"),
    PokemonFieldIds.SUBTYPES to listOf("Item"),
    PokemonFieldIds.RARITY to listOf("Common"),
    PokemonFieldIds.EXPANSION to listOf("base1"),
  ),
)

internal val Unreadable = IndexedCard(
  card = card("base1-5", "en", "base1", "Rare Holo", CardAttributes.Unreadable),
  facets = mapOf(
    PokemonFieldIds.RARITY to listOf("Rare Holo"),
    PokemonFieldIds.EXPANSION to listOf("base1"),
  ),
)

internal val AllCards = listOf(Charizard, JapaneseCharizard, OddStats, Potion, Unreadable)
