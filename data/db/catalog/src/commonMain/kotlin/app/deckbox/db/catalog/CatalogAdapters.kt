package app.deckbox.db.catalog

import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.adapter.primitive.IntColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.StoredJson
import app.deckbox.core.games.Game
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/**
 * Builds the database over [driver].
 *
 * Every adapter throws an [IllegalArgumentException] for a value it cannot read, which [decodeAsList] turns into an
 * absent row.
 */
internal fun catalogDatabase(driver: SqlDriver): CatalogDatabase = CatalogDatabase(
  driver = driver,
  expansionsAdapter = Expansions.Adapter(
    keyAdapter = ExpansionKeyAdapter,
    gameAdapter = GameAdapter,
    totalAdapter = IntColumnAdapter,
    printed_totalAdapter = IntColumnAdapter,
    release_dateAdapter = LocalDateAdapter,
    fetched_atAdapter = InstantAdapter,
  ),
  expansion_syncAdapter = Expansion_sync.Adapter(
    gameAdapter = GameAdapter,
    fetched_atAdapter = InstantAdapter,
  ),
  cardsAdapter = Cards.Adapter(
    keyAdapter = CardKeyAdapter,
    gameAdapter = GameAdapter,
    expansion_keyAdapter = ExpansionKeyAdapter,
    sort_orderAdapter = IntColumnAdapter,
    imagesAdapter = jsonAdapter(),
    rulesAdapter = jsonAdapter(),
    legalitiesAdapter = jsonAdapter(),
    attributesAdapter = jsonAdapter(),
    fetched_atAdapter = InstantAdapter,
  ),
  card_variantsAdapter = Card_variants.Adapter(
    card_keyAdapter = CardKeyAdapter,
    positionAdapter = IntColumnAdapter,
    imagesAdapter = jsonAdapter(),
    attributesAdapter = jsonAdapter(),
    raw_pricesAdapter = jsonAdapter(),
    graded_pricesAdapter = jsonAdapter(),
    prices_fetched_atAdapter = InstantAdapter,
    prices_refresh_not_beforeAdapter = InstantAdapter,
  ),
  result_pagesAdapter = Result_pages.Adapter(
    gameAdapter = GameAdapter,
    pageAdapter = IntColumnAdapter,
    countAdapter = IntColumnAdapter,
    total_countAdapter = IntColumnAdapter,
    next_pageAdapter = IntColumnAdapter,
    fetched_atAdapter = InstantAdapter,
  ),
  result_page_cardsAdapter = Result_page_cards.Adapter(
    card_keyAdapter = CardKeyAdapter,
    positionAdapter = IntColumnAdapter,
  ),
)

/** A column of [StoredJson]. Design 0001, section 2.3. */
private class JsonAdapter<T : Any>(private val serializer: KSerializer<T>) : ColumnAdapter<T, String> {
  override fun decode(databaseValue: String): T = StoredJson.decodeFromString(serializer, databaseValue)
  override fun encode(value: T): String = StoredJson.encodeToString(serializer, value)
}

private inline fun <reified T : Any> jsonAdapter(): ColumnAdapter<T, String> = JsonAdapter(serializer<T>())

private object CardKeyAdapter : ColumnAdapter<CardKey, String> {
  override fun decode(databaseValue: String): CardKey = CardKey(databaseValue)
  override fun encode(value: CardKey): String = value.value
}

private object ExpansionKeyAdapter : ColumnAdapter<ExpansionKey, String> {
  override fun decode(databaseValue: String): ExpansionKey = ExpansionKey(databaseValue)
  override fun encode(value: ExpansionKey): String = value.value
}

private object GameAdapter : ColumnAdapter<Game, String> {
  override fun decode(databaseValue: String): Game =
    requireNotNull(Game.fromSlug(databaseValue)) { "Unknown game: '$databaseValue'" }

  override fun encode(value: Game): String = value.slug
}

private object LocalDateAdapter : ColumnAdapter<LocalDate, String> {
  override fun decode(databaseValue: String): LocalDate = LocalDate.parse(databaseValue)
  override fun encode(value: LocalDate): String = value.toString()
}

/** Epoch milliseconds. */
private object InstantAdapter : ColumnAdapter<Instant, Long> {
  override fun decode(databaseValue: Long): Instant = Instant.fromEpochMilliseconds(databaseValue)
  override fun encode(value: Instant): Long = value.toEpochMilliseconds()
}
