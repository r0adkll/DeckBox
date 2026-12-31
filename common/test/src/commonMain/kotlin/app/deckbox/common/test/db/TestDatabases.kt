package app.deckbox.common.test.db

import app.cash.sqldelight.db.SqlDriver
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.catalog.CatalogDatabaseCleaner
import app.deckbox.db.catalog.CatalogStorage
import app.deckbox.db.catalog.SqlDelightCatalogDao
import app.deckbox.db.user.QueueingUserDatabaseWriter
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseComponent
import app.deckbox.db.user.UserDatabaseDriver
import app.deckbox.db.user.UserDatabaseReader
import app.deckbox.db.user.UserDatabaseWriter
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * The real user and catalog databases, in memory.
 *
 * @property userDriver for SQL that [user] has no query for
 * @property catalogCleaner deletes the catalog and opens a new one, which the DAO then uses
 */
class TestDatabases(
  val userDriver: SqlDriver,
  val user: UserDatabase,
  val userReader: UserDatabaseReader,
  val userWriter: UserDatabaseWriter,
  val catalog: CatalogDao,
  val catalogCleaner: CatalogDatabaseCleaner,
  val dispatchers: DispatcherProvider,
)

/** Runs [block] in [runTest] with a new [TestDatabases]. */
fun testDatabases(block: suspend TestScope.(TestDatabases) -> Unit): TestResult = runTest {
  val dispatchers = asTestDispatcherProvider()
  val userDriver = createTestDriver(UserDatabase.Schema, name = "user-test.db")
  val catalogFiles = InMemoryCatalogFiles()
  try {
    val user = object : UserDatabaseComponent {}.provideUserDatabase(UserDatabaseDriver(userDriver))
    val catalog = CatalogStorage(catalogFiles, dispatchers)
    block(
      TestDatabases(
        userDriver = userDriver,
        user = user,
        userReader = UserDatabaseReader(user, dispatchers),
        userWriter = QueueingUserDatabaseWriter(user, dispatchers),
        catalog = SqlDelightCatalogDao(catalog.database, dispatchers),
        catalogCleaner = catalog.cleaner,
        dispatchers = dispatchers,
      ),
    )
  } finally {
    userDriver.close()
    catalogFiles.driver?.close()
  }
}

/**
 * Makes the snapshot of [card] one that does not decode. Its plain columns stay.
 *
 * @param text what is stored in its place
 */
fun UserDatabase.breakSnapshot(card: CardKey, text: String = "not json") {
  val row = userCardQueries.selectByKey(card).executeAsOne()
  userCardQueries.update(
    card_key = row.card_key,
    game = row.game,
    language = row.language,
    expansion_key = row.expansion_key,
    expansion_name = row.expansion_name,
    name = row.name,
    name_en = row.name_en,
    number = row.number,
    sort_order = row.sort_order,
    image_small = row.image_small,
    image_large = row.image_large,
    snapshot = text,
    snapshot_version = row.snapshot_version,
    refreshed_at = row.refreshed_at,
  )
}
