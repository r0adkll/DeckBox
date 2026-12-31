plugins {
  id("app.deckbox.ui")
  alias(libs.plugins.burst)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.settings.api)
      }
    }

    commonTest {
      dependencies {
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
