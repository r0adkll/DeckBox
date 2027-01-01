package app.deckbox.features.cards.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.Favorites
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.db.user.decodeAsList
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.snapshotsOf
import app.deckbox.db.user.toCard
import app.deckbox.features.cards.api.user.FavoriteRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class DatabaseFavoriteRepository(
  private val reader: UserDatabaseReader,
  private val writer: UserDatabaseWriter,
  private val fatherTime: FatherTime,
) : FavoriteRepository {

  override fun observeFavorites(game: Game): Flow<List<Card>> = reader.observe(
    queries = { listOf(favoriteQueries.selectAll(), userCardQueries.selectByKeys(emptyList())) },
    read = {
      val keys = favoriteQueries.selectAll().decodeAsList().map { it.card_key }.filter { it.game == game }
      val snapshots = snapshotsOf(keys)
      keys.mapNotNull(snapshots::get)
    },
    transform = { rows -> rows.map { it.toCard() } },
  )

  override fun observeFavoriteKeys(): Flow<Set<CardKey>> = reader.observe(
    queries = { listOf(favoriteQueries.selectAll()) },
    read = { favoriteQueries.selectAll().decodeAsList() },
    transform = { rows -> rows.map { it.card_key }.toSet() },
  )

  override fun observeIsFavorite(key: CardKey): Flow<Boolean> = reader.observe(
    queries = { listOf(favoriteQueries.isFavorite(key)) },
    read = { favoriteQueries.isFavorite(key).executeAsOne() },
    transform = { it },
  )

  override suspend fun add(card: Card) = writer.write {
    val now = fatherTime.nowInstant()
    ensureSnapshot(card, now)
    favoriteQueries.upsert(Favorites(card.key, created_at = now, updated_at = now, deleted_at = null))
    Unit
  }

  override suspend fun remove(key: CardKey) = writer.write {
    favoriteQueries.softDelete(now = fatherTime.nowInstant(), card_key = key)
    Unit
  }
}
