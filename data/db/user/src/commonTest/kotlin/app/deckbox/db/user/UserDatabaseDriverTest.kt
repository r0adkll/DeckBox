package app.deckbox.db.user

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.SqlDriver
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest

/** What design 0001, section 5.4 asks of each platform's driver. */
class UserDatabaseDriverTest : UserDatabaseTestCase() {

  @Test
  fun everyConnectionEnforcesForeignKeysAndOverwritesDeletedText() = testDriver { driver ->
    val here = driver.settings()
    lateinit var writing: List<String?>
    lateinit var reading: List<String?>
    object : TransacterImpl(driver) {}.transaction {
      // The transaction holds one connection, so a read on another thread needs another
      writing = driver.settings()
      reading = runBlocking(Dispatchers.Default) { driver.settings() }
    }

    val expected = listOf("1", "1", "wal")
    assertThat(listOf(here, writing, reading)).containsExactly(expected, expected, expected)
  }

  @Test
  fun aNewFileIsAtTheSchemaVersion() = testDriver { driver ->
    assertThat(driver.pragma("user_version")).isEqualTo(UserDatabase.Schema.version.toString())
  }

  @Test
  fun dataSurvivesReopeningTheFile() = runTest {
    openDriver().also { createUserDatabase(it).deckQueries.upsert(testDeck()) }.close()

    val driver = openDriver()
    try {
      assertThat(createUserDatabase(driver).deckQueries.selectAll().executeAsList()).containsExactly(testDeck())
      assertThat(driver.settings()).isEqualTo(listOf("1", "1", "wal"))
    } finally {
      driver.close()
    }
  }

  @Test
  fun theWriteAheadLogCanBeTruncated() = testDriver { driver ->
    createUserDatabase(driver).deckQueries.upsert(testDeck())

    assertThat(driver.truncateWriteAheadLog()).isTrue()
  }

  private fun SqlDriver.settings(): List<String?> =
    listOf("foreign_keys", "secure_delete", "journal_mode").map { pragma(it) }
}
