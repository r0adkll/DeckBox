plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  alias(libs.plugins.kotlin.serialization)
}

// Shared with the server, so this module depends on kotlinx libraries only: never on :core, and never on a Scrydex type.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(libs.kotlinx.datetime)
        api(libs.kotlinx.serialization.json)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
      }
    }
  }
}
