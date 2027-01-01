plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.parcelize")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)
        implementation(projects.common.screens)

        // A listing holds the contract's CardQuery
        api(projects.backend.contract)
        api(libs.androidx.paging.common)
      }
    }

    androidMain {
      dependencies {
        // The Parcelize plugin adds this for compiling only, and the query parceler needs it at runtime
        implementation(libs.kotlin.parcelize.runtime)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(libs.bundles.test.common)
      }
    }
  }
}
