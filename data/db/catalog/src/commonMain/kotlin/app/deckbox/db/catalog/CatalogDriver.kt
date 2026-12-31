package app.deckbox.db.catalog

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.atomicfu.locks.reentrantLock
import kotlinx.atomicfu.locks.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The catalog database's driver. It can replace its file while the database is in use, so the [CatalogDatabase] and
 * the queries built on it outlive a [clear]. Design 0001, section 5.1; design 0005, Appendix H.
 *
 * The file is opened on first use, and that is when the files of other versions are deleted.
 *
 * Statements and transactions are counted while they run, and [clear] waits until there are none. New ones are
 * let in during that wait: a running transaction or cursor may need them to finish. They are held back only while the
 * file is being replaced.
 */
internal class CatalogDriver(
  private val files: CatalogFiles,
  version: Int = CATALOG_CONTENT_VERSION,
  private val drainLimit: Duration = 10.seconds,
) : SqlDriver {

  /** One opening of the file. */
  private class Session(val driver: SqlDriver) {
    var statements = 0
    var transactions = 0
  }

  private val fileName = catalogFileName(version)

  /** Guards [session], its counts and [listeners]. */
  private val lock = reentrantLock()
  private var session: Session? = null

  /** Kept here and not in the platform's driver, so that they survive a [clear]. */
  private val listeners = mutableMapOf<String, MutableSet<Query.Listener>>()

  /**
   * Deletes the file with everything in it, opens a new one, and notifies every query that is being observed.
   *
   * A transaction that is open but idle after [drainLimit] is abandoned. SQLDelight does not report the end of one
   * whose commit failed, for example on a full disk, so waiting longer could be waiting for ever. A statement always
   * ends, and closing the file under one is not safe, so one that is still running then is a failure.
   *
   * @throws Exception if a statement did not end in time, or the file could not be deleted or a new one opened. The
   * database stays usable, with its rows if they are still there.
   */
  suspend fun clear() {
    try {
      withTimeoutOrNull(drainLimit) {
        while (!replaceFile(abandonTransactions = false)) delay(DRAIN_POLL)
      } ?: check(replaceFile(abandonTransactions = true)) { "The catalog database is still in use" }
    } finally {
      notify(lock.withLock { listeners.values.flatten() })
    }
  }

  /** Returns false, having done nothing, if the file is in use. */
  private fun replaceFile(abandonTransactions: Boolean): Boolean = lock.withLock {
    val old = session
    if (old != null && (old.statements > 0 || (old.transactions > 0 && !abandonTransactions))) return@withLock false
    session = null
    old?.driver?.close()
    files.delete(fileName)
    session = open()
    true
  }

  private fun open(): Session {
    files.names().otherCatalogs(current = fileName).forEach { name ->
      try {
        files.delete(name)
      } catch (e: Exception) {
        // Another running copy of the app may have it open. It is tried again at the next start.
        bark(LogPriority.WARN, throwable = e) { "Could not delete the old catalog database $name" }
      }
    }
    return Session(files.open(fileName, CatalogDatabase.Schema))
  }

  private inline fun <T> running(block: (Session) -> T): T {
    val session = lock.withLock {
      (session ?: open().also { session = it }).also { it.statements++ }
    }
    try {
      return block(session)
    } finally {
      lock.withLock { session.statements-- }
    }
  }

  override fun <R> executeQuery(
    identifier: Int?,
    sql: String,
    mapper: (SqlCursor) -> QueryResult<R>,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<R> = running { it.driver.executeQuery(identifier, sql, mapper, parameters, binders) }

  override fun execute(
    identifier: Int?,
    sql: String,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<Long> = running { it.driver.execute(identifier, sql, parameters, binders) }

  override fun newTransaction(): QueryResult<Transacter.Transaction> = running { session ->
    val isOutermost = session.driver.currentTransaction() == null
    session.driver.newTransaction().also { result ->
      // An enclosing transaction already counts for the ones inside it
      if (isOutermost) {
        val onEnd: () -> Unit = { lock.withLock { session.transactions -= 1 } }
        lock.withLock { session.transactions++ }
        result.value.afterCommit(onEnd)
        result.value.afterRollback(onEnd)
      }
    }
  }

  override fun currentTransaction(): Transacter.Transaction? = running { it.driver.currentTransaction() }

  override fun addListener(vararg queryKeys: String, listener: Query.Listener) = lock.withLock {
    queryKeys.forEach { listeners.getOrPut(it) { mutableSetOf() }.add(listener) }
  }

  override fun removeListener(vararg queryKeys: String, listener: Query.Listener) = lock.withLock {
    queryKeys.forEach { listeners[it]?.remove(listener) }
  }

  override fun notifyListeners(vararg queryKeys: String) {
    notify(lock.withLock { queryKeys.flatMap { listeners[it].orEmpty() } })
  }

  /** Never called with [lock] held, because a listener may run a query. */
  private fun notify(listeners: List<Query.Listener>) {
    listeners.toSet().forEach(Query.Listener::queryResultsChanged)
  }

  /** Closes the file. Using the driver again reopens it. */
  override fun close() = lock.withLock {
    val old = session
    session = null
    old?.driver?.close()
    Unit
  }
}

private val DRAIN_POLL = 10.milliseconds
