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
        implementation(projects.ui.pricing)

        implementation(libs.compose.components.resources)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.data.db.mapping)
        implementation(projects.data.network.test)
        implementation(projects.features.cards.impl)
        // The prices are also tested over the real databases and repositories
        implementation(projects.features.decks.impl)
        implementation(projects.features.expansions.impl)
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
