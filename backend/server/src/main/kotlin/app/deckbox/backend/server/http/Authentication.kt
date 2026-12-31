// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.http

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationContext
import io.ktor.server.auth.AuthenticationProvider

/** Who is calling. Every caller is anonymous until verification arrives. */
data class ClientPrincipal(val entitlement: String)

const val ANONYMOUS_ENTITLEMENT = "anonymous"

/** The seam for App Check and, later, accounts. Design 0002, "Abuse protection". */
fun Application.installAuthentication() {
  install(Authentication) {
    register(AnonymousProvider(AnonymousProvider.Config()))
  }
}

private class AnonymousProvider(config: Config) : AuthenticationProvider(config) {
  class Config : AuthenticationProvider.Config(name = null)

  override suspend fun onAuthenticate(context: AuthenticationContext) {
    context.principal(ClientPrincipal(ANONYMOUS_ENTITLEMENT))
  }
}
