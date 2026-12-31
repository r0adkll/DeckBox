package app.deckbox.db.catalog

import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.Legality
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.PriceTrend
import app.deckbox.core.cards.PriceTrends
import app.deckbox.core.cards.Stat
import app.deckbox.core.cards.VariantAttributes
import app.deckbox.core.games.Game
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Text that breaks a list joined with commas, or SQL and JSON put together by hand. */
internal const val AWKWARD_TEXT = """Flip a coin, then say "Hi", it's {"a": [1, 2]} \ é ポケモン"""

internal val time1 = Instant.parse("2026-01-01T00:00:00Z")
internal val time2 = Instant.parse("2026-02-02T01:02:03.456Z")

internal val expansionRow = Expansions(
  key = ExpansionKey("pokemon:en:base1"),
  game = Game.Pokemon,
  language = "en",
  id = "base1",
  name = "Base",
  name_en = "Base",
  code = "BS",
  series = "Base",
  type = "expansion",
  total = 102,
  printed_total = 102,
  release_date = LocalDate(1999, 1, 9),
  logo = "logo",
  symbol = "symbol",
  is_online_only = false,
  attributes = "{}",
  is_complete = true,
  fetched_at = time1,
)

/** [expansionRow] with every column changed but the key and what the key holds. */
internal val changedExpansionRow = expansionRow.copy(
  name = "ベース",
  name_en = "Base Set",
  code = null,
  series = "Original",
  type = "promo",
  total = 103,
  printed_total = null,
  release_date = LocalDate(1999, 1, 10),
  logo = null,
  symbol = "symbol2",
  is_online_only = true,
  attributes = """{"block": "Bloom, \"burrow\"", "flags": [true]}""",
  fetched_at = time2,
)

private val attributes = CardAttributes.Pokemon(
  supertype = "Pokémon",
  subtypes = listOf("Stage 2", null),
  types = listOf("Fire"),
  hp = Stat("120", 120),
  level = "76",
  evolvesFrom = listOf("Charmeleon"),
  ancientTrait = null,
  abilities = listOf(CardAttributes.Pokemon.Ability("Pokémon Power", "Energy Burn", AWKWARD_TEXT)),
  attacks = listOf(CardAttributes.Pokemon.Attack(listOf("Fire", null), 2, "Fire Spin", AWKWARD_TEXT, "100")),
  weaknesses = listOf(CardAttributes.Pokemon.TypeEffect("Water", "×2")),
  resistances = emptyList(),
  retreatCost = listOf("Colorless", "Colorless"),
  convertedRetreatCost = Stat("2", 2),
  nationalPokedexNumbers = listOf(6),
  flavorText = AWKWARD_TEXT,
  regulationMark = null,
)

internal val cardRow = cardRow("base1-4")

internal fun cardRow(id: String) = Cards(
  key = CardKey("pokemon:en:$id"),
  game = Game.Pokemon,
  language = "en",
  id = id,
  expansion_key = expansionRow.key,
  name = "Charizard",
  name_en = "Charizard",
  number = "4",
  printed_number = "4/102",
  sort_order = 4,
  rarity = "Rare Holo",
  rarity_code = "★H",
  artist = "Mitsuhiro Arita",
  images = listOf(CardImage("front", "s", "m", "l")),
  rules = listOf("one", "two"),
  legalities = mapOf("standard" to Legality("Legal")),
  attributes = attributes,
  headline_price = 100.5,
  headline_currency = "USD",
  fetched_at = time1,
)

/** [cardRow] with every column changed but the key and what the key holds. */
internal val changedCardRow = cardRow.copy(
  expansion_key = ExpansionKey("pokemon:en:base2"),
  name = "リザードン",
  name_en = null,
  number = "5",
  printed_number = null,
  sort_order = null,
  rarity = "Rare",
  rarity_code = null,
  artist = AWKWARD_TEXT,
  images = listOf(CardImage("front", AWKWARD_TEXT, "m2", "l2"), CardImage("back", "s3", "m3", "l3")),
  rules = listOf(AWKWARD_TEXT, "", ","),
  legalities = mapOf(AWKWARD_TEXT to Legality(AWKWARD_TEXT)),
  attributes = CardAttributes.Unreadable,
  headline_price = 90.25,
  headline_currency = "JPY",
  fetched_at = time2,
)

internal val variantRow = variantRow(cardRow.key, "holofoil", 0)

internal fun variantRow(card: CardKey, name: String, position: Int) = Card_variants(
  card_key = card,
  name = name,
  position = position,
  images = emptyList(),
  attributes = VariantAttributes(),
  raw_prices = listOf(Price.Raw("NM", market = 100.5, low = null, currency = "USD")),
  graded_prices = listOf(
    Price.Graded("PSA", "10", market = 1.0, low = null, mid = 2.0, high = null, currency = "USD"),
  ),
  prices_fetched_at = time1,
  prices_refresh_not_before = null,
)

/** [variantRow] with every column changed but the primary key. */
internal val changedVariantRow = variantRow.copy(
  position = 1,
  images = listOf(CardImage("front", "s", "m", AWKWARD_TEXT)),
  attributes = VariantAttributes(printings = listOf(AWKWARD_TEXT, ","), borderColor = "black"),
  raw_prices = listOf(
    Price.Raw(
      condition = AWKWARD_TEXT,
      market = 90.25,
      low = 80.0,
      currency = "JPY",
      trends = PriceTrends(days7 = PriceTrend(-1.5, null)),
      isSigned = true,
    ),
  ),
  graded_prices = emptyList(),
  prices_fetched_at = time2,
  prices_refresh_not_before = Instant.parse("2026-02-03T00:00:00Z"),
)

internal val catalogCard = CatalogCard(cardRow, expansionRow, listOf(variantRow))

internal fun catalogCard(id: String): CatalogCard {
  val card = cardRow(id)
  return CatalogCard(card, expansionRow, listOf(variantRow(card.key, "normal", 0)))
}

/** This card as a response without prices maps to it. */
internal fun CatalogCard.withoutPrices() = copy(
  card = card.copy(headline_price = null, headline_currency = null),
  variants = variants.map {
    it.copy(raw_prices = null, graded_prices = null, prices_fetched_at = null, prices_refresh_not_before = null)
  },
)
