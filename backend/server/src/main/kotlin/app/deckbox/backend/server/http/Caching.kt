// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.http

import app.deckbox.backend.contract.ContractJson
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import java.security.MessageDigest
import kotlinx.serialization.SerializationStrategy

/**
 * Answers a `GET` with `ETag` and `Cache-Control`, and with `304` when the caller already has this body. Design 0002,
 * "Caching".
 */
suspend fun <T> ApplicationCall.respondCacheable(serializer: SerializationStrategy<T>, value: T) {
  val body = ContractJson.encodeToString(serializer, value)
  val etag = "\"" + MessageDigest.getInstance("SHA-256").digest(body.encodeToByteArray()).toHexString() + "\""

  response.header(HttpHeaders.ETag, etag)
  // Private: no shared cache may answer in the server's place, or it would skip attestation.
  response.header(HttpHeaders.CacheControl, "private, max-age=300")

  val known = request.header(HttpHeaders.IfNoneMatch).orEmpty().split(',').map { it.trim().removePrefix("W/") }
  if (etag in known) {
    respond(HttpStatusCode.NotModified)
  } else {
    respondText(body, ContentType.Application.Json)
  }
}
