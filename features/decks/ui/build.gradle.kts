plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.boosterpacks.api)
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.decks.publicUi)
        implementation(projects.features.settings.api)
        implementation(projects.features.sharing.api)
        implementation(projects.games.publicUi)

        implementation(libs.compose.components.resources)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.boosterpacks.test)
        implementation(projects.features.cards.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.settings.test)
        implementation(projects.features.sharing.test)
        // Only tests see a game
        implementation(projects.games.pokemon.impl)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
        implementation(projects.games.pokemon.ui)
      }
    }
  }
}
