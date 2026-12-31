// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server

import app.deckbox.backend.server.config.ServerConfig
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.spi.ThrowableProxyUtil
import ch.qos.logback.core.read.ListAppender
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.slf4j.LoggerFactory

/** A local configuration read the way the server reads it, with [variables] set. */
fun testConfig(vararg variables: Pair<String, String>): ServerConfig = ServerConfig.fromEnvironment(mapOf(*variables))

/**
 * Runs the whole server in memory: no port is bound and nothing leaves the process. A test can add routes of its own
 * with `routing { }`.
 */
fun serverTest(
  config: ServerConfig = testConfig(),
  block: suspend ApplicationTestBuilder.() -> Unit,
) = testApplication {
  application { deckBoxModule(config) }
  block()
}

/** Runs [block] and returns everything logged during it, with exceptions written out. */
fun captureLogs(block: () -> Unit): String {
  val root = LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME) as Logger
  val appender = ListAppender<ILoggingEvent>().apply { start() }
  root.addAppender(appender)
  try {
    block()
  } finally {
    root.detachAppender(appender)
  }
  return appender.list.joinToString("\n") { event ->
    event.formattedMessage + event.throwableProxy?.let { "\n" + ThrowableProxyUtil.asString(it) }.orEmpty()
  }
}
