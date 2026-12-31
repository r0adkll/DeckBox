package app.deckbox.db.mapping

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.createTestDriver
import app.deckbox.core.cards.CardKey
import app.deckbox.db.catalog.CatalogCard
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.CatalogFiles
import app.deckbox.db.catalog.CatalogStorage
import app.deckbox.db.catalog.SqlDelightCatalogDao
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseComponent
import app.deckbox.db.user.UserDatabaseDriver
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** Runs [block] with the real DAO over a new catalog database in memory. */
fun testCatalog(block: suspend TestScope.(CatalogDao) -> Unit): TestResult = runTest {
  val files = InMemoryCatalogFiles()
  val dispatchers = asTestDispatcherProvider()
  try {
    block(SqlDelightCatalogDao(CatalogStorage(files, dispatchers).database, dispatchers))
  } finally {
    files.driver?.close()
  }
}

/** Runs [block] with a new user database in memory. */
fun <T> withUserDatabase(block: (UserDatabase) -> T): T {
  val driver = createTestDriver(UserDatabase.Schema, name = "user-test.db")
  try {
    return block(object : UserDatabaseComponent {}.provideUserDatabase(UserDatabaseDriver(driver)))
  } finally {
    driver.close()
  }
}

suspend fun CatalogDao.card(key: CardKey): CatalogCard? = observeCards(listOf(key)).first().singleOrNull()

private class InMemoryCatalogFiles : CatalogFiles {
  var driver: SqlDriver? = null

  override fun names(): List<String> = emptyList()
  override fun delete(name: String) = Unit
  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver =
    createTestDriver(schema, name).also { driver = it }
}
