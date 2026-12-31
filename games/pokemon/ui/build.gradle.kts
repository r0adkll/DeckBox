plugins {
  id("app.deckbox.ui")
}

// Only the app graph depends on this module, never a feature. Design 0006, section 3.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.games.publicUi)
        implementation(projects.games.pokemon.impl)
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
