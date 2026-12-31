package app.deckbox.db.user

import app.cash.sqldelight.db.AfterVersion
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

/** The desktop driver tracks the schema version itself, unlike the Android and native ones. */
class DesktopUserDatabaseTest : UserDatabaseTestCase() {

  @Test
  fun anOlderFileIsMigrated_andRebuildingATableKeepsTheRowsThatReferToIt() {
    openDriver().use { driver ->
      val db = createUserDatabase(driver)
      db.ensureSnapshot(Charizard, T0)
      db.deckQueries.upsert(testDeck())
      db.deckCardQueries.add(testDeckCard(Charizard))
    }

    openUserDatabase(databaseFile, RebuildDecks).use { driver ->
      assertThat(driver.pragma("user_version")).isEqualTo("2")
      assertThat(driver.pragma("foreign_keys")).isEqualTo("1")
      assertThat(createUserDatabase(driver).deckCardQueries.selectByDeck("deck").executeAsOne())
        .isEqualTo(testDeckCard(Charizard))
    }
  }

  @Test
  fun aFailedMigrationLeavesTheFileAsItWas() {
    openDriver().use { createUserDatabase(it).deckQueries.upsert(testDeck()) }

    assertFailure { openUserDatabase(databaseFile, FailingMigration) }

    openDriver().use { driver ->
      assertThat(driver.pragma("user_version")).isEqualTo("1")
      assertThat(createUserDatabase(driver).deckQueries.selectAll().executeAsOne()).isEqualTo(testDeck())
    }
  }

  @Test
  fun aFileOfANewerVersionIsRefusedAndLeftAlone() {
    openDriver().use { it.execute(null, "PRAGMA user_version = 99", 0) }

    assertFailure { openDriver() }.isInstanceOf<IllegalStateException>()
    assertFailure { openDriver() }.isInstanceOf<IllegalStateException>()
  }

  private object RebuildDecks : Version2(
    "CREATE TABLE new_decks AS SELECT * FROM decks",
    "DROP TABLE decks",
    "CREATE TABLE decks (id TEXT NOT NULL PRIMARY KEY, game, name, description, tags, format, " +
      "created_at, updated_at, deleted_at)",
    "INSERT INTO decks SELECT * FROM new_decks",
    "DROP TABLE new_decks",
  )

  private object FailingMigration : Version2("DROP TABLE favorites", "not sql")

  private abstract class Version2(private vararg val statements: String) : SqlSchema<QueryResult.Value<Unit>> {
    override val version: Long = 2
    override fun create(driver: SqlDriver) = error("Not a new file")
    override fun migrate(
      driver: SqlDriver,
      oldVersion: Long,
      newVersion: Long,
      vararg callbacks: AfterVersion,
    ): QueryResult.Value<Unit> {
      statements.forEach { driver.execute(null, it, 0) }
      return QueryResult.Unit
    }
  }
}
