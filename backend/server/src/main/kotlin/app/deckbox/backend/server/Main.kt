// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.server.config.ConfigurationException
import app.deckbox.backend.server.config.ServerConfig
import app.deckbox.backend.server.db.MigrationException
import app.deckbox.backend.server.db.migrate
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlin.system.exitProcess

/** Runs the server, or with the argument `migrate` updates the database and exits. */
fun main(args: Array<String>) {
  val command: (ServerConfig) -> Unit = when (args.singleOrNull()) {
    "migrate" -> { config -> migrate(config.database) }
    else -> if (args.isEmpty()) ::serve else fail("unknown arguments. Use 'migrate' or none.")
  }

  try {
    command(ServerConfig.fromEnvironment(System.getenv()))
  } catch (e: ConfigurationException) {
    fail(e.message)
  } catch (e: MigrationException) {
    fail("the database was not migrated: ${e.message}")
  }
}

private fun serve(config: ServerConfig) {
  embeddedServer(Netty, host = config.host, port = config.port) { deckBoxModule(config) }
    .start(wait = true)
}

private fun fail(problem: String?): Nothing {
  System.err.println("DeckBox server stopped: $problem")
  exitProcess(1)
}
