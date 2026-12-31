plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.decks.publicUi)
        implementation(projects.features.sharing.api)
        implementation(projects.features.settings.api)

        implementation(libs.compose.components.resources)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.cards.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.settings.test)
        implementation(projects.features.sharing.test)
      }
    }
  }
}
