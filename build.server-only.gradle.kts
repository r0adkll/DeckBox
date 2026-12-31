import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

// The root build script of a server-only build, chosen in settings.gradle.kts. It declares no Android or Compose plugin.
plugins {
  id("app.deckbox.root")

  alias(libs.plugins.kotlin.jvm) apply false
  alias(libs.plugins.kotlin.multiplatform) apply false
  alias(libs.plugins.kotlin.serialization) apply false
  alias(libs.plugins.sqldelight) apply false
}

allprojects {
  tasks.withType<KotlinCompilationTask<*>>().configureEach {
    // Treat all Kotlin warnings as errors, as the app's build does
    compilerOptions.allWarningsAsErrors.set(true)
  }
}
