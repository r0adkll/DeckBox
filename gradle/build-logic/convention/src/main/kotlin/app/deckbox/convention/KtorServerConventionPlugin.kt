// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** A Ktor server application on the JVM. The module sets `application.mainClass`. */
class KtorServerConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) = with(target) {
    with(pluginManager) {
      apply("app.deckbox.kotlin.jvm")
      apply("org.jetbrains.kotlin.plugin.serialization")
      apply("org.gradle.application")
    }

    dependencies {
      "implementation"(library("ktor-server-core"))
      "implementation"(library("ktor-server-netty"))
      "implementation"(library("ktor-server-content-negotiation"))
      "implementation"(library("ktor-server-status-pages"))
      "implementation"(library("ktor-server-call-logging"))
      "implementation"(library("ktor-serialization-kotlinx-json"))
      "runtimeOnly"(library("logback-classic"))

      "testImplementation"(library("kotlin-test"))
      "testImplementation"(library("assertk"))
      "testImplementation"(library("ktor-server-test-host"))
    }
  }

  private fun Project.library(alias: String) = libs.findLibrary(alias).get()
}
