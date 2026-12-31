package app.deckbox.db.user

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * A test on the driver the app uses on each platform, with database files that are deleted afterwards. On Android it
 * runs with Robolectric, which has the real `SQLiteDatabase`.
 */
expect abstract class UserDatabaseTestCase() {
  /** Opens the same file each time within one test. */
  fun openDriver(): SqlDriver
}

fun UserDatabaseTestCase.testUserDb(block: suspend TestScope.(UserDatabase) -> Unit): TestResult =
  testDriver { driver -> block(createUserDatabase(driver)) }

fun UserDatabaseTestCase.testDriver(block: suspend TestScope.(SqlDriver) -> Unit): TestResult = runTest {
  val driver = openDriver()
  try {
    block(driver)
  } finally {
    driver.close()
  }
}

/** A `SELECT`, because Android runs a `PRAGMA` statement only on the connection that writes. */
fun SqlDriver.pragma(name: String): String? = executeQuery(
  identifier = null,
  sql = "SELECT * FROM pragma_$name",
  mapper = { cursor ->
    cursor.next()
    QueryResult.Value(cursor.getString(0))
  },
  parameters = 0,
).value
