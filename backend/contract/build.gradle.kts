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

    jvmTest {
      // Search queries as JSON, read by the JVM tests of every module that builds or answers one. Each adds this
      // directory to its test resources. Design 0002, "Search" and design 0006, Appendix F.
      resources.srcDir("src/queryFixtures/resources")
    }
  }
}
