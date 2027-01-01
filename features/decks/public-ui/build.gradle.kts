plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.features.decks.api)

        implementation(libs.compose.components.resources)
      }
    }
  }
}
