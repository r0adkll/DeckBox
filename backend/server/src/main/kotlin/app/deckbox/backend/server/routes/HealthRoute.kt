// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.routes

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable

@Serializable
private data class HealthDto(val status: String)

/** Liveness only: it answers while the process serves requests, and checks nothing behind it. */
fun Route.healthRoute() {
  get("/healthz") { call.respond(HealthDto("ok")) }
}
