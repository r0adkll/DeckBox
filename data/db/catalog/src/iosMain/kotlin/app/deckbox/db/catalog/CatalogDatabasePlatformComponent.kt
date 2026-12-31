package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.deckbox.core.di.AppScope
import co.touchlab.sqliter.DatabaseFileContext
import co.touchlab.sqliter.databaseFileExists
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import platform.Foundation.NSFileManager

actual interface CatalogDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideIosCatalogFiles(): CatalogFiles = IosCatalogFiles()
}

/** @param directory SQLiter's default, `databases` in Application Support, when null */
internal class IosCatalogFiles(private val directory: String? = null) : CatalogFiles {

  override fun names(): List<String> {
    val path = DatabaseFileContext.databasePath("any", directory).substringBeforeLast('/')
    return NSFileManager.defaultManager.contentsOfDirectoryAtPath(path, error = null).orEmpty().map { it.toString() }
  }

  override fun delete(name: String) {
    DatabaseFileContext.deleteDatabase(name, directory)
    check(!DatabaseFileContext.databaseFileExists(name, directory)) { "Could not delete $name" }
  }

  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver = NativeSqliteDriver(
    schema = schema,
    name = name,
    onConfiguration = {
      it.copy(extendedConfig = it.extendedConfig.copy(foreignKeyConstraints = true, basePath = directory))
    },
  )
}
