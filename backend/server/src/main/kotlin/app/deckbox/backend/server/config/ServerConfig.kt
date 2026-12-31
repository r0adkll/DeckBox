// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.config

/** Which deployment this is. [Production] refuses to start without its secrets. */
enum class ServerEnvironment(val value: String) {
  Local("local"),
  Production("production"),
}

/**
 * Everything the server reads from its environment. See `backend/server/README.md` for the variables.
 *
 * Every value that is a credential, or may hold one, is a [Secret], so this class can be logged.
 */
data class ServerConfig(
  val environment: ServerEnvironment,
  val host: String,
  val port: Int,
  val database: DatabaseConfig,
  val scrydex: ScrydexConfig,
  val originSecret: Secret?,
  val alerts: AlertConfig,
  val minimumAppVersions: MinimumAppVersions,
) {
  companion object {
    /**
     * Reads the configuration from [variables], normally `System.getenv()`. A blank variable counts as unset.
     *
     * @throws ConfigurationException naming every variable that is wrong or missing, and never repeating a value
     */
    fun fromEnvironment(variables: Map<String, String>): ServerConfig {
      val reader = VariableReader(variables)

      val environment = reader.optional("DECKBOX_ENVIRONMENT")?.let { name ->
        ServerEnvironment.entries.firstOrNull { it.value == name }
          ?: reader.invalid("DECKBOX_ENVIRONMENT", "must be 'local' or 'production'")
      } ?: ServerEnvironment.Local
      val isProduction = environment == ServerEnvironment.Production

      fun required(name: String): Secret? = reader.secret(name).also {
        if (it == null && isProduction) reader.invalid(name, "is required in production")
      }

      val config = ServerConfig(
        environment = environment,
        // A local run is not reachable from the network unless it asks to be.
        host = reader.optional("DECKBOX_HOST") ?: if (isProduction) "0.0.0.0" else "127.0.0.1",
        port = reader.number("DECKBOX_PORT", 1..65535) ?: 8080,
        database = DatabaseConfig(
          url = required("DECKBOX_DATABASE_URL"),
          user = reader.secret("DECKBOX_DATABASE_USER"),
          password = reader.secret("DECKBOX_DATABASE_PASSWORD"),
        ),
        scrydex = ScrydexConfig(
          apiKey = required("DECKBOX_SCRYDEX_API_KEY"),
          teamId = required("DECKBOX_SCRYDEX_TEAM_ID"),
        ),
        originSecret = required("DECKBOX_ORIGIN_SECRET"),
        alerts = AlertConfig(
          discordWebhookUrl = reader.secret("DECKBOX_ALERT_DISCORD_WEBHOOK_URL"),
          email = reader.secret("DECKBOX_ALERT_EMAIL"),
        ),
        minimumAppVersions = MinimumAppVersions(
          android = reader.number("DECKBOX_MIN_APP_VERSION_ANDROID", 1..Int.MAX_VALUE),
          ios = reader.number("DECKBOX_MIN_APP_VERSION_IOS", 1..Int.MAX_VALUE),
        ),
      )
      reader.check()
      return config
    }
  }
}

/**
 * Only the `migrate` command connects so far.
 *
 * @property url a JDBC URL, which can hold the user and password too
 */
data class DatabaseConfig(val url: Secret?, val user: Secret?, val password: Secret?)

/** The project's Scrydex credentials. Not used yet. */
data class ScrydexConfig(val apiKey: Secret?, val teamId: Secret?)

/** Where alerts to the maintainer go. Not used yet. */
data class AlertConfig(val discordWebhookUrl: Secret?, val email: Secret?)

/** The oldest supported version code of each app, or null when every version is supported. */
data class MinimumAppVersions(val android: Int?, val ios: Int?)

class ConfigurationException(message: String) : RuntimeException(message)

/** Collects every problem, so one failed start reports all of them. */
private class VariableReader(private val variables: Map<String, String>) {
  private val problems = mutableListOf<String>()

  fun optional(name: String): String? = variables[name]?.trim()?.takeIf { it.isNotEmpty() }

  fun secret(name: String): Secret? = optional(name)?.let(::Secret)

  fun number(name: String, range: IntRange): Int? {
    val text = optional(name) ?: return null
    return text.toIntOrNull()?.takeIf { it in range }
      ?: invalid(name, "must be a whole number from ${range.first} to ${range.last}")
  }

  /** Records a problem. The value is left out on purpose: it may be a secret set in the wrong variable. */
  fun invalid(name: String, problem: String): Nothing? {
    problems += "$name $problem"
    return null
  }

  fun check() {
    if (problems.isNotEmpty()) throw ConfigurationException(problems.joinToString("; "))
  }
}
