plugins {
  id("app.deckbox.ui")
}

// The Compose contract of a game's `ui` module. It knows no game. Design 0006, section 3.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.games.api)
      }
    }

    jvmTest {
      dependencies {
        implementation(compose.desktop.currentOs)
        implementation(libs.compose.ui.test)
      }
    }
  }
}
