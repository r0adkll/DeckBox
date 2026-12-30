package app.deckbox.convention

import dev.zacsweers.metro.gradle.DelicateMetroGradleApi
import dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi
import dev.zacsweers.metro.gradle.MetroPluginExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * Applies the Metro dependency injection compiler plugin, with Metro's built-in Circuit code
 * generation for `@CircuitInject` presenters and UIs.
 *
 * Apply this to every module that declares or contributes bindings. Pass
 * `-Pdeckbox.metro.reports=true` to write Metro's graph reports to `build/reports/metro`.
 */
class DiConventionPlugin : Plugin<Project> {
  @OptIn(ExperimentalMetroGradleApi::class, DelicateMetroGradleApi::class)
  override fun apply(target: Project) = with(target) {
    pluginManager.apply("dev.zacsweers.metro")

    extensions.configure<MetroPluginExtension> {
      enableCircuitCodegen.set(true)
      enableSwitchingProviders.set(true)

      if (providers.gradleProperty("deckbox.metro.reports").orNull == "true") {
        reportsDestination.set(layout.buildDirectory.dir("reports/metro"))
      }
    }

    // Contributed provider interfaces are the pattern here, as in Campfire, and warnings are errors
    tasks.withType<KotlinCompilationTask<*>>().configureEach {
      compilerOptions.freeCompilerArgs.add("-Xwarning-level=CONTRIBUTES_TO_COULD_BE_BINDING_CONTAINER:disabled")
    }

    // Metro adds circuit-codegen-annotations 0.33.0, which would raise circuit-runtime-screen above the rest of
    // Circuit. Remove once the catalog's Circuit is 0.33 or newer: https://github.com/r0adkll/DeckBox/issues/409
    val circuitVersion = libs.findVersion("circuit").get().requiredVersion
    configurations.configureEach {
      resolutionStrategy.eachDependency {
        if (requested.group == "com.slack.circuit") useVersion(circuitVersion)
      }
    }
  }
}
