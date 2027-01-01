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
        implementation(projects.games.publicUi)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.boosterpacks.test)
        implementation(projects.features.cards.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.settings.test)
        // Only tests see a game
        implementation(projects.games.pokemon.impl)
        // The builder is also tested over the real user database
        implementation(projects.features.boosterpacks.impl)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
        implementation(projects.games.pokemon.ui)
      }
    }

    jvmMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }
  }
}
