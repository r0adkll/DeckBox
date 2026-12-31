// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.contract.ConfigDto
import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.GameConfigDto
import app.deckbox.backend.server.http.ClientPrincipal
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlin.test.Test

class RoutesTest {
  private val versions = testConfig("DECKBOX_MIN_APP_VERSION_ANDROID" to "12", "DECKBOX_MIN_APP_VERSION_IOS" to "34")

  @Test
  fun `healthz answers`() = serverTest {
    val response = client.get("/healthz")

    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    assertThat(response.bodyAsText()).isEqualTo("""{"status":"ok"}""")
  }

  @Test
  fun `config lists the games and their languages`() = serverTest {
    val response = client.get("/v1/config")

    assertThat(response.status).isEqualTo(HttpStatusCode.OK)
    assertThat(response.contentType()?.withoutParameters()).isEqualTo(ContentType.Application.Json)
    assertThat(ContractJson.decodeFromString<ConfigDto>(response.bodyAsText()))
      .isEqualTo(ConfigDto(listOf(GameConfigDto("pokemon", listOf("en", "ja")))))
  }

  @Test
  fun `config reports the minimum version of the platform that asked`() = serverTest(versions) {
    suspend fun minimum(path: String) =
      ContractJson.decodeFromString<ConfigDto>(client.get(path).bodyAsText()).minimumAppVersion

    assertThat(minimum("/v1/config?platform=android")).isEqualTo(12)
    assertThat(minimum("/v1/config?platform=ios")).isEqualTo(34)
    assertThat(minimum("/v1/config")).isNull()
  }

  @Test
  fun `config is revalidated by its etag`() = serverTest(versions) {
    val first = client.get("/v1/config?platform=android")
    val etag = first.headers[HttpHeaders.ETag]

    assertThat(etag).isNotNull()
    assertThat(first.headers[HttpHeaders.CacheControl]).isEqualTo("private, max-age=300")

    val unchanged = client.get("/v1/config?platform=android") { header(HttpHeaders.IfNoneMatch, etag) }
    assertThat(unchanged.status).isEqualTo(HttpStatusCode.NotModified)
    assertThat(unchanged.bodyAsText()).isEqualTo("")

    val other = client.get("/v1/config?platform=ios") { header(HttpHeaders.IfNoneMatch, etag) }
    assertThat(other.status).isEqualTo(HttpStatusCode.OK)
    assertThat(other.headers[HttpHeaders.ETag]).isNotEqualTo(etag)
  }

  @Test
  fun `a v1 route sees an anonymous principal`() = serverTest {
    routing {
      authenticate {
        get("/v1/test/who") { call.respondText(call.principal<ClientPrincipal>()!!.entitlement) }
      }
    }

    assertThat(client.get("/v1/test/who").bodyAsText()).isEqualTo("anonymous")
  }
}
