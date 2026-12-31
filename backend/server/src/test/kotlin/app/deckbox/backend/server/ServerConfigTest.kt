// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.server.config.ConfigurationException
import app.deckbox.backend.server.config.Secret
import app.deckbox.backend.server.config.ServerConfig
import app.deckbox.backend.server.config.ServerEnvironment
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.test.assertFailsWith

private val SecretVariables = listOf(
  "DECKBOX_DATABASE_URL",
  "DECKBOX_DATABASE_USER",
  "DECKBOX_DATABASE_PASSWORD",
  "DECKBOX_SCRYDEX_API_KEY",
  "DECKBOX_SCRYDEX_TEAM_ID",
  "DECKBOX_ORIGIN_SECRET",
  "DECKBOX_ALERT_DISCORD_WEBHOOK_URL",
  "DECKBOX_ALERT_EMAIL",
)

/** A marker value for each secret, so that a leak of any one is found. */
val SecretValues = SecretVariables.associateWith { "leak-canary-$it".lowercase() }

class ServerConfigTest {
  @Test
  fun `an empty environment is a local server without secrets`() {
    val config = testConfig()

    assertThat(config.environment).isEqualTo(ServerEnvironment.Local)
    assertThat(config.host).isEqualTo("127.0.0.1")
    assertThat(config.port).isEqualTo(8080)
    assertThat(config.scrydex.apiKey).isNull()
    assertThat(config.originSecret).isNull()
    assertThat(config.minimumAppVersions.android).isNull()
  }

  @Test
  fun `variables are read and blank ones count as unset`() {
    val config = testConfig(
      "DECKBOX_HOST" to "0.0.0.0",
      "DECKBOX_PORT" to "9000",
      "DECKBOX_SCRYDEX_API_KEY" to " key ",
      "DECKBOX_SCRYDEX_TEAM_ID" to "  ",
      "DECKBOX_MIN_APP_VERSION_IOS" to "7",
    )

    assertThat(config.host).isEqualTo("0.0.0.0")
    assertThat(config.port).isEqualTo(9000)
    assertThat(config.scrydex.apiKey).isEqualTo(Secret("key"))
    assertThat(config.scrydex.teamId).isNull()
    assertThat(config.minimumAppVersions.ios).isEqualTo(7)
  }

  @Test
  fun `production names every missing setting at once`() {
    val failure = assertFailsWith<ConfigurationException> {
      testConfig("DECKBOX_ENVIRONMENT" to "production")
    }

    assertThat(failure.message!!).contains("DECKBOX_DATABASE_URL is required in production")
    assertThat(failure.message!!).contains("DECKBOX_SCRYDEX_API_KEY is required in production")
    assertThat(failure.message!!).contains("DECKBOX_SCRYDEX_TEAM_ID is required in production")
    assertThat(failure.message!!).contains("DECKBOX_ORIGIN_SECRET is required in production")
  }

  @Test
  fun `production starts with its required settings`() {
    val config = ServerConfig.fromEnvironment(SecretValues + ("DECKBOX_ENVIRONMENT" to "production"))

    assertThat(config.environment).isEqualTo(ServerEnvironment.Production)
    assertThat(config.host).isEqualTo("0.0.0.0")
  }

  @Test
  fun `an unusable value fails without being repeated`() {
    val failure = assertFailsWith<ConfigurationException> {
      testConfig(
        "DECKBOX_ENVIRONMENT" to "prod-secret-a",
        "DECKBOX_PORT" to "secret-b",
        "DECKBOX_MIN_APP_VERSION_ANDROID" to "0",
      )
    }

    assertThat(failure.message!!).contains("DECKBOX_ENVIRONMENT")
    assertThat(failure.message!!).contains("DECKBOX_PORT")
    assertThat(failure.message!!).contains("DECKBOX_MIN_APP_VERSION_ANDROID")
    assertThat(failure.message!!).doesNotContain("secret-")
  }

  @Test
  fun `the string form holds no secret`() {
    val text = ServerConfig.fromEnvironment(SecretValues).toString()

    assertThat(text).contains("<redacted>")
    assertThat(text).doesNotContain("leak-canary")
  }
}
