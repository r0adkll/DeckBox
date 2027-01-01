plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
}

// Temporary: made-up card data for development builds until there is a Scrydex key. Removed before #440 is done.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.data.network.api)
        // The placeholder images are drawn by a Coil fetcher.
        api(libs.coil.core)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(libs.bundles.test.common)
        implementation(libs.kotlinx.coroutines.test)
      }
    }

    jvmTest {
      // The query fixtures shared with the backend and direct mode. See the contract module's build file.
      resources.srcDir(rootProject.layout.projectDirectory.dir("backend/contract/src/queryFixtures/resources"))
    }
  }
}
