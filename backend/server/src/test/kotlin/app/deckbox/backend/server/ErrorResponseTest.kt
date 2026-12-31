// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.ErrorDto
import app.deckbox.backend.server.http.ApiException
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlin.test.Test
import kotlinx.serialization.Serializable

@Serializable
private data class TestBody(val id: String)

class ErrorResponseTest {
  private suspend fun HttpResponse.error() = ContractJson.decodeFromString<ErrorDto>(bodyAsText())

  private fun errorTest(block: suspend io.ktor.server.testing.ApplicationTestBuilder.() -> Unit) = serverTest {
    routing {
      get("/test/boom") { throw IllegalStateException("password=hunter2", RuntimeException("jdbc:hunter3")) }
      get("/test/missing") { throw ApiException(HttpStatusCode.NotFound, "no such expansion") }
      get("/test/bare") { call.respond(HttpStatusCode.TooManyRequests) }
      post("/test/body") { call.respond(call.receive<TestBody>()) }
    }
    block()
  }

  @Test
  fun `an unknown route`() = errorTest {
    for (path in listOf("/nope", "/v1/nope", "/v1")) {
      val response = client.get(path)

      assertThat(response.status).isEqualTo(HttpStatusCode.NotFound)
      assertThat(response.error()).isEqualTo(ErrorDto("not_found", "Not Found"))
    }
  }

  @Test
  fun `a wrong method`() = errorTest {
    val response = client.post("/healthz")

    assertThat(response.status).isEqualTo(HttpStatusCode.MethodNotAllowed)
    assertThat(response.error().code).isEqualTo("method_not_allowed")
  }

  @Test
  fun `a bad query parameter`() = errorTest {
    val response = client.get("/v1/config?platform=windows")

    assertThat(response.status).isEqualTo(HttpStatusCode.BadRequest)
    assertThat(response.error()).isEqualTo(ErrorDto("bad_request", "platform must be 'android' or 'ios'"))
  }

  @Test
  fun `a body that does not parse`() = errorTest {
    val response = client.post("/test/body") {
      contentType(ContentType.Application.Json)
      setBody("""{"id": """)
    }

    assertThat(response.status).isEqualTo(HttpStatusCode.BadRequest)
    assertThat(response.error()).isEqualTo(ErrorDto("bad_request", "Bad Request"))
  }

  @Test
  fun `a body of the wrong type`() = errorTest {
    val response = client.post("/test/body") {
      contentType(ContentType.Text.Plain)
      setBody("id")
    }

    assertThat(response.status).isEqualTo(HttpStatusCode.UnsupportedMediaType)
    assertThat(response.error().code).isEqualTo("unsupported_media_type")
  }

  @Test
  fun `a route's own failure keeps its message`() = errorTest {
    val response = client.get("/test/missing")

    assertThat(response.status).isEqualTo(HttpStatusCode.NotFound)
    assertThat(response.error()).isEqualTo(ErrorDto("not_found", "no such expansion"))
  }

  @Test
  fun `a status with no body gets one`() = errorTest {
    assertThat(client.get("/test/bare").error()).isEqualTo(ErrorDto("too_many_requests", "Too Many Requests"))
  }

  @Test
  fun `an unhandled exception shows nothing internal, in the response or the log`() {
    val logs = captureLogs {
      errorTest {
        val response = client.get("/test/boom")

        assertThat(response.status).isEqualTo(HttpStatusCode.InternalServerError)
        assertThat(response.bodyAsText())
          .isEqualTo("""{"code":"internal_server_error","message":"Internal Server Error"}""")
      }
    }

    assertThat(logs).contains("java.lang.IllegalStateException")
    assertThat(logs).contains("Caused by: java.lang.RuntimeException")
    assertThat(logs).doesNotContain("hunter")
  }
}
