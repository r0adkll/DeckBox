package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory

@OptIn(ExperimentalUuidApi::class)
actual class TestCatalogFiles : CatalogFiles {
  private val directory = NSTemporaryDirectory() + "catalog-test-" + Uuid.random()
  private val files = IosCatalogFiles(directory)

  init {
    NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null)
  }

  actual override fun names(): List<String> = files.names()
  actual override fun delete(name: String) = files.delete(name)
  actual override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver =
    files.open(name, schema)

  actual fun cleanUp() {
    NSFileManager.defaultManager.removeItemAtPath(directory, null)
  }
}
