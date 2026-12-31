// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.db

import app.cash.sqldelight.driver.jdbc.asJdbcDriver
import app.deckbox.backend.server.config.DatabaseConfig
import app.deckbox.backend.server.config.Secret
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import javax.sql.DataSource

/**
 * A real Postgres server, started once for the test process and stopped with it. It needs no container runtime: its
 * binaries are a test dependency.
 */
private val server: EmbeddedPostgres by lazy {
  val directory = File("build/embedded-postgres").apply { mkdirs() }
  // Its own log goes to a file, so that `captureLogs` returns only what this code logged.
  val log = ProcessBuilder.Redirect.appendTo(File(directory, "postgres.log"))

  EmbeddedPostgres.builder()
    .setOverrideWorkingDirectory(directory)
    .setOutputRedirector(log)
    .setErrorRedirector(log)
    // The same text rules on every machine, whatever its own locale is.
    .setLocaleConfig("encoding", "UTF8")
    .setLocaleConfig("locale", "C")
    .setLocaleConfig("locale-provider", "builtin")
    .setLocaleConfig("builtin-locale", "C.UTF-8")
    .start()
}

private val databaseCount = AtomicInteger()

/** An empty database of its own for one test. */
class TestPostgres {
  val name = "test_${databaseCount.incrementAndGet()}"

  init {
    server.postgresDatabase.execute("CREATE DATABASE $name")
  }

  val dataSource: DataSource = server.getDatabase("postgres", name)

  val config = DatabaseConfig(
    url = Secret("jdbc:postgresql://localhost:${server.port}/$name"),
    user = Secret("postgres"),
    password = Secret("postgres"),
  )

  fun execute(sql: String) = dataSource.execute(sql)

  /** The first column of every row, as text. */
  fun strings(sql: String): List<String?> = dataSource.connection.use { connection ->
    connection.createStatement().use { statement ->
      statement.executeQuery(sql).use { rows -> buildList { while (rows.next()) add(rows.getString(1)) } }
    }
  }
}

/** Runs [block] on the newest schema, applied by the real migrations. */
fun databaseTest(block: TestPostgres.(ServerDatabase) -> Unit) {
  val postgres = TestPostgres()
  migrate(postgres.config)
  postgres.block(ServerDatabase(postgres.dataSource.asJdbcDriver()))
}

private fun DataSource.execute(sql: String) {
  connection.use { connection -> connection.createStatement().use { it.execute(sql) } }
}
