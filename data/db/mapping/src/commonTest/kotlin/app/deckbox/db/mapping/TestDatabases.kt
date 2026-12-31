package app.deckbox.db.mapping

import app.deckbox.common.test.db.createTestDriver
import app.deckbox.core.cards.CardKey
import app.deckbox.db.catalog.CatalogCard
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.user.UserDatabase
import app.deckbox.db.user.UserDatabaseComponent
import app.deckbox.db.user.UserDatabaseDriver
import kotlinx.coroutines.flow.first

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
