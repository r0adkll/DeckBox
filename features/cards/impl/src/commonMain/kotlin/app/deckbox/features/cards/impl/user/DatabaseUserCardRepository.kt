package app.deckbox.features.cards.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.UserDatabaseMaintenance
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import app.deckbox.db.user.decodeAsList
import app.deckbox.db.user.refreshSnapshot
import app.deckbox.db.user.toCard
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.user.UserCardRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@SingleIn(UserScope::class)
@ContributesBinding(UserScope::class)
@Inject
class DatabaseUserCardRepository(
  private val reader: UserDatabaseReader,
  private val writer: UserDatabaseWriter,
  private val maintenance: UserDatabaseMaintenance,
  private val catalog: CatalogCardRepository,
  private val mode: CatalogMode,
  private val fatherTime: FatherTime,
  private val dispatcherProvider: DispatcherProvider,
  @ForScope(UserScope::class) private val scope: CoroutineScope,
) : UserCardRepository {

  private val isKeeping = MutableStateFlow(false)

  /** Makes reading the catalog and writing the snapshots one step, so that an older read is never written last. */
  private val refreshing = Mutex()

  override fun observeCard(key: CardKey): Flow<Card?> = reader.observeCard(key)

  override fun keepCurrent() {
    if (!isKeeping.compareAndSet(expect = false, update = true)) return
    // Undispatched, so that it listens before anything is fetched
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
      catalog.fetchedCards.collect { keys ->
        logFailure("refresh snapshots") { refreshFromCatalog(keys) }
      }
    }
    scope.launch {
      logFailure("clean up") { maintenance.run() }
      logFailure("repair snapshots") { repair() }
      bark("UserCards") { "The clean-up and repair of this start have ended" }
    }
  }

  /** Replaces the snapshots among [keys] with the catalog's cards. Returns the keys that it could replace. */
  private suspend fun refreshFromCatalog(keys: List<CardKey>): Set<CardKey> =
    keys.chunked(BATCH_SIZE).flatMap { batch ->
      val held = reader.read { userCardQueries.selectByKeys(batch).decodeAsList() }.map { it.card_key }
      if (held.isEmpty()) return@flatMap emptyList()
      refreshing.withLock {
        val cards = catalog.observeCards(held).first().map { it.card }
        writer.write {
          val now = fatherTime.nowInstant()
          cards.filter { refreshSnapshot(it, now) }.map { it.key }
        }
      }
    }.toSet()

  /** Design 0001, section 5.2, "Repaired". Every snapshot is decoded, because only that shows which ones fail. */
  private suspend fun repair() {
    val unreadable = reader.read { userCardQueries.selectKeys().decodeAsList() }
      .chunked(BATCH_SIZE)
      .flatMap { batch ->
        val rows = reader.read { userCardQueries.selectByKeys(batch).decodeAsList() }
        withContext(dispatcherProvider.computation) {
          rows.filter { it.toCard().attributes == CardAttributes.Unreadable }.map { it.card_key }
        }
      }
    val missing = unreadable - refreshFromCatalog(unreadable)
    if (missing.isEmpty() || mode == CatalogMode.Direct) return
    // What this fetches comes back through `fetchedCards`
    catalog.refresh(missing, withPrices = false).getOrThrow()
  }

  /** One failure must not end the session's work. A write that is refused while the user's data is deleted is one. */
  private suspend fun logFailure(what: String, block: suspend () -> Unit) {
    try {
      block()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark("UserCards", LogPriority.WARN, throwable = e) { "Could not $what" }
    }
  }

  private companion object {
    const val BATCH_SIZE = 100
  }
}
