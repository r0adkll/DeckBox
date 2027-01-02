plugins {
  id("app.deckbox.android.library")
  // No iOS targets: direct mode is never on iOS
  id("app.deckbox.multiplatform.jvm")
  alias(libs.plugins.kotlin.serialization)
}

// Shared by the server and direct mode, so this module never depends on :core or anything else of the app.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.backend.contract)
        api(libs.kotlinx.coroutines.core)

        implementation(libs.ktor.client.core)
        implementation(libs.ktor.client.logging)
        implementation(libs.ktor.client.okhttp)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
        implementation(libs.ktor.client.mock)
      }
    }

    jvmTest {
      // The query fixtures shared with the server and the app. See the contract module's build file.
      resources.srcDir(rootProject.layout.projectDirectory.dir("backend/contract/src/queryFixtures/resources"))
    }
  }
}
