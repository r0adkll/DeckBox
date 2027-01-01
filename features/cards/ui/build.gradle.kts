plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.data.network.api)
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.expansions.api)
        implementation(projects.features.boosterpacks.api)
        implementation(projects.features.collection.api)
        implementation(projects.games.publicUi)
        implementation(projects.ui.pricing)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.data.network.test)
        implementation(projects.features.boosterpacks.test)
        implementation(projects.features.cards.test)
        implementation(projects.features.collection.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.expansions.test)
        implementation(projects.features.settings.test)
        // Only tests see a game. The screens draw any game from its definition and its GameUi.
        implementation(projects.games.pokemon.impl)
      }
    }

    jvmMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }

    jvmTest {
      dependencies {
        implementation(compose.desktop.currentOs)
        implementation(libs.compose.ui.test)
        // To count the requests of a screen over the real repository and database
        implementation(projects.data.db.mapping)
        implementation(projects.features.cards.impl)
        implementation(projects.games.pokemon.ui)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }
  }
}
