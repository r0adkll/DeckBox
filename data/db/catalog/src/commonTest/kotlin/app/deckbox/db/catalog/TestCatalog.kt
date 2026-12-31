package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** A [CatalogFiles] over a new temporary directory. [cleanUp] deletes the directory. */
expect class TestCatalogFiles() : CatalogFiles {
  override fun names(): List<String>
  override fun delete(name: String)
  override fun open(
    name: String,
    schema: SqlSchema<QueryResult.Value<Unit>>,
  ): SqlDriver

  fun cleanUp()
}

internal class CatalogTestScope(val test: TestScope, val files: TestCatalogFiles) {
  val driver = CatalogDriver(files)
  val db = catalogDatabase(driver)
  val dao = SqlDelightCatalogDao(db, test.asTestDispatcherProvider())
}

/** Runs [block] against a new catalog database in a file, with the platform's driver. */
internal fun testCatalog(block: suspend CatalogTestScope.() -> Unit): TestResult = runTest {
  val files = TestCatalogFiles()
  val scope = CatalogTestScope(this, files)
  try {
    scope.block()
  } finally {
    scope.driver.close()
    files.cleanUp()
  }
}

internal fun SqlDriver.update(sql: String) {
  execute(identifier = null, sql = sql, parameters = 0).value
}

internal fun SqlDriver.long(sql: String): Long? = executeQuery(
  identifier = null,
  sql = sql,
  parameters = 0,
  mapper = { cursor ->
    cursor.next()
    QueryResult.Value(cursor.getLong(0))
  },
).value
