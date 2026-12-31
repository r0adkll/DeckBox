plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.boosterpacks.api)
        implementation(projects.features.settings.api)
        implementation(projects.ui.filter)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.boosterpacks.test)
        implementation(projects.features.cards.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.expansions.test)
        implementation(projects.features.settings.test)
      }
    }
  }
}
