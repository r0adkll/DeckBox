package app.deckbox.db.catalog

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** Provides [CatalogFiles] for the platform. */
expect interface CatalogDatabasePlatformComponent

/** The catalog database, shared by every user session. Design 0001, section 5. */
@ContributesTo(AppScope::class)
interface CatalogDatabaseComponent : CatalogDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideCatalogStorage(files: CatalogFiles, dispatchers: DispatcherProvider): CatalogStorage =
    CatalogStorage(files, dispatchers)

  @Provides
  fun provideCatalogDatabase(storage: CatalogStorage): CatalogDatabase = storage.database

  @Provides
  fun provideCatalogDatabaseCleaner(storage: CatalogStorage): CatalogDatabaseCleaner = storage.cleaner
}

/**
 * The database and its cleaner, which must share one driver. The driver itself is not bound, because the graph already
 * has a `SqlDriver`, for the old database.
 */
class CatalogStorage(files: CatalogFiles, dispatchers: DispatcherProvider) {
  private val driver = CatalogDriver(files)

  val database: CatalogDatabase = catalogDatabase(driver)
  val cleaner: CatalogDatabaseCleaner = DriverCatalogDatabaseCleaner(driver, dispatchers)
}
