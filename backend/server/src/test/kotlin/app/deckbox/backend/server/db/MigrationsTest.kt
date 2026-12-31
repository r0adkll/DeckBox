// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.db

import app.deckbox.backend.server.captureLogs
import app.deckbox.backend.server.config.DatabaseConfig
import app.deckbox.backend.server.config.Secret
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertFailsWith

class MigrationsTest {
  @Test
  fun `an empty database is migrated to the newest schema`() {
    val postgres = TestPostgres()

    assertThat(migrate(postgres.config)).isEqualTo(4)

    assertThat(postgres.strings("SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank"))
      .containsExactly("1", "2", "3", "4")
    assertThat(postgres.tables()).containsExactly(
      "audit_log",
      "card_facets",
      "card_variants",
      "cards",
      "credit_cycles",
      "credit_debits",
      "expansions",
      "flyway_schema_history",
      "price_snapshots",
      "raw_pages",
      "settings",
      "settings_changes",
      "sync_pages",
    )
  }

  @Test
  fun `a second run changes nothing`() {
    val postgres = TestPostgres()
    migrate(postgres.config)

    assertThat(migrate(postgres.config)).isEqualTo(0)
  }

  @Test
  fun `a rolled back version accepts the schema of a newer one`() {
    val postgres = TestPostgres()
    migrate(postgres.config)
    postgres.execute(
      """
      INSERT INTO flyway_schema_history
        (installed_rank, version, description, type, script, checksum, installed_by, execution_time, success)
      VALUES (100, '1000', 'from a newer build', 'SQL', 'V1000__from_a_newer_build.sqm', 1, 'postgres', 1, true)
      """,
    )

    assertThat(migrate(postgres.config)).isEqualTo(0)
  }

  @Test
  fun `an applied migration that was edited is refused`() {
    val postgres = TestPostgres()
    migrate(postgres.config)
    postgres.execute("UPDATE flyway_schema_history SET checksum = checksum + 1 WHERE version = '1'")

    val failure = assertFailsWith<MigrationException> { migrate(postgres.config) }

    assertThat(failure.message!!).contains("checksum mismatch")
  }

  @Test
  fun `a migration that fails says why and is not recorded`() {
    val postgres = TestPostgres()
    migrate(postgres.config)
    // It runs again, and its table is already there.
    postgres.execute("DELETE FROM flyway_schema_history WHERE version = '4'")

    val logs = captureLogs {
      val failure = assertFailsWith<MigrationException> { migrate(postgres.config) }
      assertThat(failure.message!!).contains("relation \"price_snapshots\" already exists")
    }

    assertThat(logs).contains("4 - price snapshots")
    assertThat(postgres.strings("SELECT max(version) FROM flyway_schema_history")).containsExactly("3")
  }

  @Test
  fun `the database configuration is not logged or repeated`() {
    val postgres = TestPostgres()
    val url = postgres.config.url!!.reveal()
    val unreachable = "jdbc:postgresql://localhost:1/url-canary?password=password-canary"
    var messages = ""
    val driverLogs = mutableListOf<String>()
    val driverHandler = object : Handler() {
      override fun publish(record: LogRecord) {
        driverLogs += record.message
      }

      override fun flush() = Unit
      override fun close() = Unit
    }
    Logger.getLogger("").addHandler(driverHandler)

    val logs = captureLogs {
      migrate(DatabaseConfig(Secret("$url?user=postgres&password=password-canary"), user = null, password = null))
      for (config in listOf(
        DatabaseConfig(Secret(unreachable), Secret("user-canary"), Secret("password-canary")),
        DatabaseConfig(Secret("$url-canary"), Secret("postgres"), Secret("postgres")),
        DatabaseConfig(Secret("jdbc:postgresql://localhost:port-canary/x"), Secret("user-canary"), null),
        DatabaseConfig(Secret("jdbc:postgresql://user:password-canary@localhost/x"), user = null, password = null),
        DatabaseConfig(Secret("postgres://user:password-canary@localhost/x"), user = null, password = null),
      )) {
        messages += assertFailsWith<MigrationException> { migrate(config) }.stackTraceToString() + "\n"
      }
    }

    Logger.getLogger("").removeHandler(driverHandler)

    assertThat(driverLogs).isEmpty()
    assertThat(logs).contains("Applied 4 migrations")
    assertThat(logs).doesNotContain("canary")
    assertThat(logs).doesNotContain(url)
    assertThat(messages).contains("cannot use the database (SQLState 08001)")
    assertThat(messages).contains("cannot use the database (SQLState 3D000)")
    assertThat(messages).contains("must start with 'jdbc:postgresql:'")
    assertThat(messages).doesNotContain("canary")
  }

  @Test
  fun `a missing database URL is named`() {
    val failure = assertFailsWith<MigrationException> { migrate(DatabaseConfig(null, null, null)) }

    assertThat(failure.message!!).contains("DECKBOX_DATABASE_URL")
  }

  @Test
  fun `price snapshots can be dropped on their own`() = databaseTest {
    assertThat(
      strings(
        """
        SELECT conname FROM pg_constraint
        WHERE contype = 'f' AND 'price_snapshots'::regclass IN (conrelid, confrelid)
        """,
      ),
    ).isEmpty()

    // Without CASCADE, this fails if anything depends on the table.
    execute("DROP TABLE price_snapshots")
  }

  private fun TestPostgres.tables() =
    strings("SELECT tablename FROM pg_tables WHERE schemaname = 'public' ORDER BY tablename COLLATE \"C\"")
}
