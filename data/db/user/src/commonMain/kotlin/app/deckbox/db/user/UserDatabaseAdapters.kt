package app.deckbox.db.user

import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.adapter.primitive.IntColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.StoredJson
import app.deckbox.core.games.Game
import kotlin.time.Instant

/** The database over [driver], with the adapters of every column. */
internal fun createUserDatabase(driver: SqlDriver): UserDatabase = UserDatabase(
  driver = driver,
  user_cardsAdapter = User_cards.Adapter(
    card_keyAdapter = CardKeyAdapter,
    gameAdapter = GameAdapter,
    expansion_keyAdapter = ExpansionKeyAdapter,
    sort_orderAdapter = IntColumnAdapter,
    snapshot_versionAdapter = IntColumnAdapter,
    refreshed_atAdapter = InstantAdapter,
  ),
  decksAdapter = Decks.Adapter(
    gameAdapter = GameAdapter,
    tagsAdapter = StringSetAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
  deck_cardsAdapter = Deck_cards.Adapter(
    card_keyAdapter = CardKeyAdapter,
    countAdapter = IntColumnAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
  collection_entriesAdapter = Collection_entries.Adapter(
    card_keyAdapter = CardKeyAdapter,
    countAdapter = IntColumnAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
  favoritesAdapter = Favorites.Adapter(
    card_keyAdapter = CardKeyAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
  booster_packsAdapter = Booster_packs.Adapter(
    gameAdapter = GameAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
  booster_pack_cardsAdapter = Booster_pack_cards.Adapter(
    card_keyAdapter = CardKeyAdapter,
    countAdapter = IntColumnAdapter,
    created_atAdapter = InstantAdapter,
    updated_atAdapter = InstantAdapter,
    deleted_atAdapter = InstantAdapter,
  ),
)

private object CardKeyAdapter : ColumnAdapter<CardKey, String> {
  override fun decode(databaseValue: String): CardKey = CardKey(databaseValue)
  override fun encode(value: CardKey): String = value.value
}

private object ExpansionKeyAdapter : ColumnAdapter<ExpansionKey, String> {
  override fun decode(databaseValue: String): ExpansionKey = ExpansionKey(databaseValue)
  override fun encode(value: ExpansionKey): String = value.value
}

/** Stores the slug, as [CardKey] does. Like that, it refuses a game this build does not know; see [decodeAsList]. */
private object GameAdapter : ColumnAdapter<Game, String> {
  override fun decode(databaseValue: String): Game =
    requireNotNull(Game.fromSlug(databaseValue)) { "Unknown game: '$databaseValue'" }

  override fun encode(value: Game): String = value.slug
}

/** Milliseconds since the epoch. */
private object InstantAdapter : ColumnAdapter<Instant, Long> {
  override fun decode(databaseValue: Long): Instant = Instant.fromEpochMilliseconds(databaseValue)
  override fun encode(value: Instant): Long = value.toEpochMilliseconds()
}

private object StringSetAdapter : ColumnAdapter<Set<String>, String> {
  override fun decode(databaseValue: String): Set<String> = StoredJson.decodeFromString(databaseValue)
  override fun encode(value: Set<String>): String = StoredJson.encodeToString(value)
}
