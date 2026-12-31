// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.server.config.ServerConfig
import app.deckbox.backend.server.http.installAuthentication
import app.deckbox.backend.server.http.installErrorResponses
import app.deckbox.backend.server.http.installRequestLogging
import app.deckbox.backend.server.routes.configRoute
import app.deckbox.backend.server.routes.healthRoute
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

/** The whole server, without an engine, so that tests can run it in memory. */
fun Application.deckBoxModule(config: ServerConfig) {
  log.info("Configuration: {}", config)

  installRequestLogging()
  installErrorResponses()
  install(ContentNegotiation) { json(ContractJson) }
  installAuthentication()

  routing {
    healthRoute()
    authenticate {
      route("/v1") {
        configRoute(config.minimumAppVersions)
      }
    }
  }
}
