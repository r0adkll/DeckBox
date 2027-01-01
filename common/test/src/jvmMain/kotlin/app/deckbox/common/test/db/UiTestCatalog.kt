package app.deckbox.common.test.db

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.CatalogStorage
import app.deckbox.db.catalog.SqlDelightCatalogDao
import java.util.concurrent.Executor
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Runs [block] with the real DAO over a new catalog database in memory, for a test of a screen, which cannot be in
 * `runTest`. See [testCatalog] for any other.
 *
 * Everything runs on the thread that asks for it, so a screen that is idle has its answer. But one at a time: a
 * database in memory has one connection, and a screen's paging and its other requests are on different threads. What
 * one of them stored would get lost in the transaction of another.
 */
fun withTestCatalog(block: (CatalogDao) -> Unit) {
  val lock = ReentrantLock()
  val dispatcher = Executor { task -> lock.withLock(task::run) }.asCoroutineDispatcher()
  val dispatchers = DispatcherProvider(
    io = dispatcher,
    databaseWrite = dispatcher,
    databaseRead = dispatcher,
    computation = dispatcher,
    main = dispatcher,
  )
  val files = InMemoryCatalogFiles()
  try {
    block(SqlDelightCatalogDao(CatalogStorage(files, dispatchers).database, dispatchers))
  } finally {
    files.driver?.close()
  }
}
