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

        implementation(compose.components.resources)
      }
    }
  }
}
