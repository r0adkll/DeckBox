package app.deckbox.db.user

import app.cash.sqldelight.db.SqlDriver
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Robolectric gives each test its own data directory. */
@RunWith(RobolectricTestRunner::class)
actual abstract class UserDatabaseTestCase {
  actual fun openDriver(): SqlDriver = openUserDatabase(RuntimeEnvironment.getApplication(), "user-test.db")
}
