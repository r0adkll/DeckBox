package app.deckbox.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.deckbox.DeckBoxDatabase
import assertk.assertThat
import assertk.assertions.containsAtLeast
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test

class DesktopSqliteDriverTest {

  private val directory = Files.createTempDirectory("deckbox-db-test").toFile()

  /** Its parent does not exist yet, as on a first run. */
  private val databaseFile = File(directory, "DeckBox/deckbox.db")

  private val drivers = mutableListOf<SqlDriver>()

  @AfterTest
  fun tearDown() {
    drivers.forEach { it.close() }
    directory.deleteRecursively()
  }

  @Test
  fun firstOpenCreatesTheDirectoryFileAndSchema() {
    val driver = open()

    assertThat(databaseFile.isFile).isTrue()
    assertThat(driver.tableNames()).containsAtLeast("cards", "decks", "expansions")
    assertThat(driver.userVersion()).isEqualTo(DeckBoxDatabase.Schema.version)
  }

  @Test
  fun dataSurvivesClosingAndReopeningTheFile() {
    val first = open()
    first.insertRarity("Rare Holo")
    first.close()

    assertThat(open().rarities()).containsExactly("Rare Holo")
  }

  @Test
  fun reopeningRepeatedlyKeepsTheSchemaAndData() {
    open().apply { insertRarity("Common") }.close()
    open().apply { insertRarity("Uncommon") }.close()

    val driver = open()

    assertThat(driver.rarities()).containsExactly("Common", "Uncommon")
    assertThat(driver.userVersion()).isEqualTo(DeckBoxDatabase.Schema.version)
  }

  @Test
  fun aDatabaseAtANewerVersionIsLeftAlone() {
    open().apply {
      insertRarity("Common")
      execute(null, "PRAGMA user_version = 99", 0)
      close()
    }

    val driver = open()

    assertThat(driver.rarities()).containsExactly("Common")
    assertThat(driver.userVersion()).isEqualTo(99L)
  }

  private fun open(): SqlDriver = openDesktopDatabase(databaseFile, DeckBoxDatabase.Schema).also(drivers::add)

  private fun SqlDriver.insertRarity(name: String) {
    execute(null, "INSERT INTO rarities (value) VALUES ('$name')", 0)
  }

  private fun SqlDriver.rarities(): List<String> = strings("SELECT value FROM rarities ORDER BY value")

  private fun SqlDriver.tableNames(): List<String> = strings("SELECT name FROM sqlite_master WHERE type = 'table'")

  private fun SqlDriver.strings(sql: String): List<String> = executeQuery(
    identifier = null,
    sql = sql,
    parameters = 0,
    mapper = { cursor ->
      QueryResult.Value(
        buildList {
          while (cursor.next().value) add(cursor.getString(0)!!)
        },
      )
    },
  ).value
}
