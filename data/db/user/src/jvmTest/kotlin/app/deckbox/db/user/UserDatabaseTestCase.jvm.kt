package app.deckbox.db.user

import app.cash.sqldelight.db.SqlDriver
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest

actual abstract class UserDatabaseTestCase {
  private val directory: File = Files.createTempDirectory("deckbox-user-db").toFile()

  /** Its parent does not exist yet, as on a first run. */
  protected val databaseFile = File(directory, "DeckBox/user-test.db")

  actual fun openDriver(): SqlDriver = openUserDatabase(databaseFile)

  @AfterTest
  fun deleteFiles() {
    directory.deleteRecursively()
  }
}
