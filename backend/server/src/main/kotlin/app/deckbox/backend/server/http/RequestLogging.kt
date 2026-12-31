// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.http

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.calllogging.processingTimeMillis
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import org.slf4j.event.Level

/** One line a request. Headers and query strings are never written, so no token can be. */
fun Application.installRequestLogging() {
  install(CallLogging) {
    level = Level.INFO
    format { call ->
      val status = call.response.status()?.value
      "$status ${call.request.httpMethod.value} ${call.request.path()} ${call.processingTimeMillis()}ms"
    }
  }
}
