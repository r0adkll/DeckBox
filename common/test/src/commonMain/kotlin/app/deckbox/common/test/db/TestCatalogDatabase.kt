package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.CatalogFiles
import app.deckbox.db.catalog.CatalogStorage
import app.deckbox.db.catalog.SqlDelightCatalogDao
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Runs [block] in [runTest] with the real DAO over a new catalog database in memory. */
fun testCatalog(block: suspend TestScope.(CatalogDao) -> Unit): TestResult = runTest {
  val files = InMemoryCatalogFiles()
  val dispatchers = asTestDispatcherProvider()
  try {
    block(SqlDelightCatalogDao(CatalogStorage(files, dispatchers).database, dispatchers))
  } finally {
    files.driver?.close()
  }
}

internal class InMemoryCatalogFiles : CatalogFiles {
  var driver: SqlDriver? = null

  override fun names(): List<String> = emptyList()
  override fun delete(name: String) = Unit
  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver =
    createTestDriver(schema, name).also { driver = it }
}
