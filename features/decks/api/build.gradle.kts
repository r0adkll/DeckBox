plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.parcelize")
  id("app.deckbox.compose")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)
        api(projects.games.api)
        implementation(projects.common.screens)
        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
      }
    }
  }
}
