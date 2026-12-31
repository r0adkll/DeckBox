plugins {
  id("app.deckbox.ui")
  alias(libs.plugins.kotlin.serialization)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.games.api)
        implementation(projects.games.publicUi)
        implementation(projects.features.cards.api)
        implementation(projects.features.expansions.api)
      }
    }

    commonTest {
      dependencies {
        // Only tests see a game. The sheet itself draws any game from its schema and presentation.
        implementation(projects.games.pokemon.impl)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
        implementation(projects.games.pokemon.ui)
      }

      // The query fixtures shared with the backend and direct mode. See the contract module's build file.
      resources.srcDir(rootProject.layout.projectDirectory.dir("backend/contract/src/queryFixtures/resources"))
    }
  }
}
