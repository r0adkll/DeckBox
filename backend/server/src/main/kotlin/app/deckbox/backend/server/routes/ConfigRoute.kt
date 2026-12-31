// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.routes

import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.GameConfigDto
import app.deckbox.backend.server.config.MinimumAppVersions
import app.deckbox.backend.server.http.ApiException
import app.deckbox.backend.server.http.respondCacheable
import io.ktor.http.HttpStatusCode
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * The games of the first release. Graded prices and trends are off until Scrydex is shown to return them on the
 * project's plan (design 0002, "Context").
 */
private val Games = listOf(
  GameConfigDto(game = "pokemon", languages = listOf("en", "ja"), hasGradedPrices = false, hasPriceTrends = false),
)

/** `GET /v1/config?platform=android|ios`. Without a platform there is no minimum version to report. */
fun Route.configRoute(minimumAppVersions: MinimumAppVersions) {
  get("/config") {
    val minimumAppVersion = when (call.request.queryParameters["platform"]) {
      null -> null
      "android" -> minimumAppVersions.android
      "ios" -> minimumAppVersions.ios
      else -> throw ApiException(HttpStatusCode.BadRequest, "platform must be 'android' or 'ios'")
    }
    call.respondCacheable(ConfigDto.serializer(), ConfigDto(Games, minimumAppVersion))
  }
}
