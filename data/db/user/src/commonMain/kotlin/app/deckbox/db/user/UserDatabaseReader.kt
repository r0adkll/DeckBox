package app.deckbox.db.user

import app.cash.sqldelight.Query
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

/** Reads of the [UserDatabase] that take more than one query. Writes go through [UserDatabaseWriter]. */
@SingleIn(UserScope::class)
@Inject
class UserDatabaseReader(
  private val database: UserDatabase,
  private val dispatcherProvider: DispatcherProvider,
) {

  /** Runs [block] in one transaction, so that its queries see the same state. */
  suspend fun <T> read(block: UserDatabase.() -> T): T = withContext(dispatcherProvider.databaseRead) {
    database.transactionWithResult { database.block() }
  }

  /**
   * What [read] returns, and again after each change to a table that [queries] read. The queries are only listened to,
   * so their arguments and results do not matter.
   *
   * @param transform turns what was read into what is emitted, off the database's dispatcher. Decode snapshots here.
   */
  fun <T, R> observe(
    queries: UserDatabase.() -> List<Query<*>>,
    read: UserDatabase.() -> T,
    transform: (T) -> R,
  ): Flow<R> = flow {
    // As SQLDelight's own `asFlow`, which listens to one query. Changes during a read are taken together after it.
    val changes = Channel<Unit>(Channel.CONFLATED)
    val listener = Query.Listener { changes.trySend(Unit) }
    val listened = database.queries()
    changes.trySend(Unit)
    listened.forEach { it.addListener(listener) }
    try {
      for (change in changes) {
        val rows = read(read)
        emit(withContext(dispatcherProvider.computation) { transform(rows) })
      }
    } finally {
      listened.forEach { it.removeListener(listener) }
    }
  }.distinctUntilChanged()

  /** The user's snapshot of [key], or null if the user does not have the card. It has no prices. */
  fun observeCard(key: CardKey): Flow<Card?> = observe(
    queries = { listOf(userCardQueries.selectByKey(key)) },
    read = { userCardQueries.selectByKey(key).executeAsOneOrNull() },
    transform = { it?.toCard() },
  )
}

/** The snapshots of [keys]. A user can have more cards than one statement takes arguments. */
fun UserDatabase.snapshotsOf(keys: Collection<CardKey>): Map<CardKey, User_cards> = keys.distinct()
  .chunked(MAX_ARGUMENTS)
  .flatMap { userCardQueries.selectByKeys(it).executeAsList() }
  .associateBy { it.card_key }

private const val MAX_ARGUMENTS = 500
