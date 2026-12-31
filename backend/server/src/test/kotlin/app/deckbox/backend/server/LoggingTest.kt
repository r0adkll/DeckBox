// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.server.config.ServerConfig
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlin.test.Test

class LoggingTest {
  @Test
  fun `a request is logged without its headers or query`() {
    val logs = captureLogs {
      serverTest {
        client.get("/v1/config?platform=ios&token=query-canary") {
          header(HttpHeaders.Authorization, "Bearer authorization-canary")
          header("X-Firebase-AppCheck", "app-check-canary")
        }
      }
    }

    assertThat(logs).contains("200 GET /v1/config")
    assertThat(logs).doesNotContain("canary")
  }

  @Test
  fun `no configured secret is logged or served`() {
    val config = ServerConfig.fromEnvironment(SecretValues)
    var served = ""

    val logs = captureLogs {
      serverTest(config) {
        for (path in listOf("/healthz", "/v1/config", "/nope")) {
          val response = client.get(path)
          served += response.headers.toString() + response.bodyAsText()
        }
      }
    }

    assertThat(logs).contains("Configuration: ServerConfig(")
    assertThat(logs).doesNotContain("leak-canary")
    assertThat(served).doesNotContain("leak-canary")
  }
}
