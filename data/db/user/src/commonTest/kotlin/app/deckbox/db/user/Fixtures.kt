package app.deckbox.db.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.Legality
import app.deckbox.core.cards.Stat
import app.deckbox.core.cards.VariantAttributes
import app.deckbox.core.games.Game
import kotlin.time.Instant

val T0 = Instant.fromEpochMilliseconds(1_000)
val T1 = Instant.fromEpochMilliseconds(2_000)
val T2 = Instant.fromEpochMilliseconds(3_000)

val PokemonAttributes = CardAttributes.Pokemon(
  supertype = "Pokémon",
  subtypes = listOf("Stage 2", null),
  types = listOf("Fire"),
  hp = Stat(raw = "120", value = 120),
  level = null,
  evolvesFrom = listOf("Charmeleon"),
  ancientTrait = null,
  abilities = emptyList(),
  attacks = emptyList(),
  weaknesses = emptyList(),
  resistances = emptyList(),
  retreatCost = listOf("Colorless", null),
  convertedRetreatCost = null,
  nationalPokedexNumbers = listOf(6),
  flavorText = "Spits fire, \"hot\" enough to melt boulders",
  regulationMark = null,
)

val Charizard = testCard("base1-4", "Charizard")
val Pikachu = testCard("base1-58", "Pikachu")

fun testCard(id: String, name: String): Card = Card(
  key = CardKey.of(Game.Pokemon, "en", id),
  name = name,
  nameEn = name,
  number = id.substringAfter('-'),
  printedNumber = "${id.substringAfter('-')}/102",
  sortOrder = 4,
  rarity = "Rare Holo",
  rarityCode = null,
  artist = "Mitsuhiro Arita",
  rules = listOf("One, two", "\"three\""),
  images = listOf(
    CardImage("back", "$id-back-s", "$id-back-m", "$id-back-l"),
    CardImage("front", "$id-s", "$id-m", "$id-l"),
  ),
  expansion = ExpansionSummary(
    key = ExpansionKey.of(Game.Pokemon, "en", "base1"),
    name = "Base",
    nameEn = "Base",
    code = "BS",
  ),
  legalities = mapOf("unlimited" to Legality("Legal")),
  variants = listOf(CardVariant("holofoil", emptyList(), VariantAttributes())),
  attributes = PokemonAttributes,
)

fun testDeck(id: String = "deck", deletedAt: Instant? = null) = Decks(
  id = id,
  game = Game.Pokemon,
  name = "Deck $id",
  description = null,
  tags = setOf("fire, water", "\"best\""),
  format = "standard",
  created_at = T0,
  updated_at = T0,
  deleted_at = deletedAt,
)

fun testDeckCard(
  card: Card,
  count: Int = 1,
  id: String = "deck-${card.key.value}",
  deckId: String = "deck",
  board: String = "main",
  now: Instant = T0,
) = Deck_cards(id, deckId, card.key, board, count, created_at = now, updated_at = now, deleted_at = null)

fun testPack(id: String = "pack") = Booster_packs(
  id = id,
  game = Game.Pokemon,
  name = "Pack $id",
  created_at = T0,
  updated_at = T0,
  deleted_at = null,
)

fun testPackCard(
  card: Card,
  count: Int = 1,
  id: String = "pack-${card.key.value}",
  now: Instant = T0,
) = Booster_pack_cards(id, "pack", card.key, count, created_at = now, updated_at = now, deleted_at = null)

fun testEntry(card: Card, count: Int = 1, id: String = "entry", now: Instant = T0) = Collection_entries(
  id = id,
  card_key = card.key,
  variant = "holofoil",
  condition = null,
  grade_company = null,
  grade = null,
  count = count,
  created_at = now,
  updated_at = now,
  deleted_at = null,
)

fun testFavorite(card: Card, now: Instant = T0) = Favorites(card.key, now, now, null)
