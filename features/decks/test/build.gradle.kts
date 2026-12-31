plugins {
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.features.decks.api)

        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
      }
    }
  }
}
