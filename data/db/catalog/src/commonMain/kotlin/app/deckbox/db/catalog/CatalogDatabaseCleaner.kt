package app.deckbox.db.catalog

import app.deckbox.core.coroutines.DispatcherProvider
import kotlinx.coroutines.withContext

/** Clears downloaded card data. Design 0005, Appendix H; design 0007, section 8. */
interface CatalogDatabaseCleaner {
  /**
   * Deletes the catalog database's file, so that its space is freed, and opens a new, empty one. The database and
   * anything observing it keep working, and observers see the rows disappear.
   *
   * Cancel catalog requests first, or a response that arrives late is stored in the new file.
   *
   * @throws Exception if the database stayed in use for ten seconds, or its file could not be deleted or a new one
   * opened. The database stays usable, and the clear can be tried again.
   */
  suspend fun clear()
}

internal class DriverCatalogDatabaseCleaner(
  private val driver: CatalogDriver,
  private val dispatchers: DispatcherProvider,
) : CatalogDatabaseCleaner {
  // Not on `databaseWrite`: a write queued there must be able to finish while this waits
  override suspend fun clear() = withContext(dispatchers.io) { driver.clear() }
}
