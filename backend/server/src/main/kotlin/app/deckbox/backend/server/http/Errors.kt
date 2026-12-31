// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.http

import app.deckbox.backend.contract.ErrorDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.NotFoundException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond

/** A failure a route answers with. [message] is sent to the caller, so it holds nothing internal. */
class ApiException(val status: HttpStatusCode, override val message: String) : RuntimeException(message)

/**
 * Makes every failure answer with an [ErrorDto]. Messages are fixed or written for the caller: an exception's own text
 * is never sent.
 */
fun Application.installErrorResponses() {
  install(StatusPages) {
    exception<ApiException> { call, cause -> call.respondError(cause.status, cause.message) }
    exception<BadRequestException> { call, _ -> call.respondError(HttpStatusCode.BadRequest) }
    exception<NotFoundException> { call, _ -> call.respondError(HttpStatusCode.NotFound) }
    exception<PayloadTooLargeException> { call, _ -> call.respondError(HttpStatusCode.PayloadTooLarge) }
    // A body that cannot be read as what the route takes, mostly for its content type.
    exception<ContentTransformationException> { call, _ -> call.respondError(HttpStatusCode.UnsupportedMediaType) }
    exception<Throwable> { call, cause ->
      call.application.log.error("Unhandled exception: {}", cause.describeWithoutMessages())
      call.respondError(HttpStatusCode.InternalServerError)
    }

    // Statuses that Ktor answers with no body, such as an unknown route.
    val failures = HttpStatusCode.allStatusCodes.filter { it.value >= 400 }
    status(*failures.toTypedArray()) { call, status -> call.respondError(status) }
  }
}

private suspend fun ApplicationCall.respondError(
  status: HttpStatusCode,
  message: String = status.description,
) {
  val code = status.description.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
  respond(status, ErrorDto(code, message))
}

/**
 * The types and stack frames of an exception and its causes. Messages are left out because they can quote a secret, such
 * as a database URL with its password.
 */
private fun Throwable.describeWithoutMessages(): String =
  generateSequence(this) { it.cause }
    .take(8)
    .joinToString("\nCaused by: ") { error ->
      error.javaClass.name + error.stackTrace.joinToString("") { "\n\tat $it" }
    }
