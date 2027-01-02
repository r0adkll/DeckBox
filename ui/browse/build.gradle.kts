plugins {
  id("app.deckbox.ui")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.data.network.api)
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.boosterpacks.api)
        implementation(projects.features.expansions.api)
        implementation(projects.features.settings.api)
        implementation(projects.games.api)
        implementation(projects.games.publicUi)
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
        // Only tests see a game
        implementation(projects.games.pokemon.impl)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
        // To count the requests of a screen over the real repository and database
        implementation(projects.data.network.test)
        implementation(projects.features.cards.impl)
        implementation(projects.games.pokemon.ui)
      }
    }
  }
}
