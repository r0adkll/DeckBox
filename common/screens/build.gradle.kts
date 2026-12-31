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

    androidMain {
      dependencies {
        // The Parcelize plugin adds this for compiling only, and the key parcelers need it at runtime
        implementation(libs.kotlin.parcelize.runtime)
      }
    }
  }
}
