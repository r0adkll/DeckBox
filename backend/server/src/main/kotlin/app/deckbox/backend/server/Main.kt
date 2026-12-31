// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.server.config.ConfigurationException
import app.deckbox.backend.server.config.ServerConfig
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import kotlin.system.exitProcess

fun main() {
  val config = try {
    ServerConfig.fromEnvironment(System.getenv())
  } catch (e: ConfigurationException) {
    System.err.println("DeckBox server cannot start: ${e.message}")
    exitProcess(1)
  }

  embeddedServer(Netty, host = config.host, port = config.port) { deckBoxModule(config) }
    .start(wait = true)
}
