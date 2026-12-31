// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.db

import app.deckbox.backend.server.config.DatabaseConfig
import java.sql.SQLException
import java.util.logging.Level
import java.util.logging.Logger
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import org.flywaydb.core.api.exception.FlywayValidateException
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("app.deckbox.backend.server.db.Migrations")

/** SQLState classes of a statement that the schema or its data refused. */
private val StatementFailures = setOf("23", "42")

/** The driver logs parts of a URL that it cannot parse, past slf4j and straight to the console. */
private val driverLog = Logger.getLogger("org.postgresql").apply { level = Level.OFF }

/** Why the migrations did not run. The message holds no part of the database configuration, so it can be printed. */
class MigrationException(message: String) : RuntimeException(message)

/**
 * Brings the database to the newest schema this build knows. It is the release step, run by the `migrate` command
 * before a new version starts, and never by the server itself. Design 0002, "Operations".
 *
 * A database that a newer build has already migrated is left as it is, so that a rollback can run its release step.
 *
 * @return how many migrations were applied
 * @throws MigrationException when the database is not at the newest schema afterwards
 */
fun migrate(database: DatabaseConfig): Int {
  val url = database.url?.reveal() ?: throw MigrationException("DECKBOX_DATABASE_URL is required")
  if (!url.startsWith("jdbc:postgresql:")) {
    throw MigrationException("DECKBOX_DATABASE_URL must start with 'jdbc:postgresql:'")
  }

  val result = try {
    Flyway.configure()
      .dataSource(url, database.user?.reveal(), database.password?.reveal())
      .locations("classpath:db/migration")
      // SQLDelight reads the same files.
      .sqlMigrationSuffixes(".sqm")
      .validateMigrationNaming(true)
      .load()
      .migrate()
  } catch (e: FlywayException) {
    // Without the cause: its message can hold the database URL.
    throw MigrationException(e.describe())
  }

  log.info("Applied {} migrations", result.migrationsExecuted)
  return result.migrationsExecuted
}

/** Only a failed check and a failed statement are quoted. Any other message can name the URL, the host or the user. */
private fun FlywayException.describe(): String {
  val sqlError = generateSequence<Throwable>(this) { it.cause }.filterIsInstance<SQLException>().firstOrNull()
  return when {
    this is FlywayValidateException -> message.orEmpty()
    sqlError == null -> "Flyway failed with $errorCode"
    sqlError.sqlState?.take(2) in StatementFailures ->
      "${sqlError.message} (SQLState ${sqlError.sqlState})"
    else -> "cannot use the database (SQLState ${sqlError.sqlState})"
  }
}
