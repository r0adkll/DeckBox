import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
  id("app.deckbox.root")

  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.android.library) apply false
  alias(libs.plugins.android.lint) apply false
  alias(libs.plugins.android.test) apply false
  alias(libs.plugins.cacheFixPlugin) apply false
  alias(libs.plugins.composeMultiplatform) apply false
  alias(libs.plugins.kotlin.android) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.kotlin.parcelize) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.ksp) apply false
  alias(libs.plugins.sqldelight) apply false
}

allprojects {
  val projectName = this.path
  tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
      // Treat all Kotlin warnings as errors
      allWarningsAsErrors.set(true)

      // Compose Multiplatform 1.10 and AndroidX publish shared source sets with the same library names, and the
      // compiler warns about each pair when it compiles our shared iOS metadata. There is no flag for that warning.
      // The same sources are still compiled with warnings as errors, once per target.
      if (this@configureEach.name == "compileIosMainKotlinMetadata") {
        allWarningsAsErrors.set(false)
      }

      // KSP1 pins its own tasks to language version 1.9, which Kotlin 2.2 warns about. This silences only
      // that warning, and only for the KSP tasks. Remove with KSP in https://github.com/r0adkll/DeckBox/issues/407.
      if (this@configureEach.name.startsWith("ksp")) {
        freeCompilerArgs.add("-Xsuppress-version-warnings")
      }

      if (project.hasProperty("deckbox.enableComposeCompilerReports") && projectName != ":common:compose") {
        freeCompilerArgs.addAll(
          "-P",
          "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=" +
            project.layout.buildDirectory.asFile.get().absolutePath + "/compose_metrics",
        )
        freeCompilerArgs.addAll(
          "-P",
          "plugin:androidx.compose.compiler.plugins.kotlin:metricsDestination=" +
            project.layout.buildDirectory.asFile.get().absolutePath + "/compose_metrics",
        )
      }
    }
  }
}

tasks.register<Copy>("bootstrap") {
  from(file("scripts/pre-push"))
  into(file(".git/hooks"))
}
