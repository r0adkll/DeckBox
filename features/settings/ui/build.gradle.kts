plugins {
  id("app.deckbox.ui")
  alias(libs.plugins.burst)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.data.network.api)
        implementation(projects.features.settings.api)
        implementation(projects.games.publicUi)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.data.network.test)
        implementation(projects.features.settings.test)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
      }
    }
  }
}
