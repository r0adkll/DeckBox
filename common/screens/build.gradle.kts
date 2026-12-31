plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.parcelize")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(libs.circuit.runtime)
        api(libs.circuit.retained)
      }
    }
  }
}
