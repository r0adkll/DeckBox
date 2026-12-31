plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  id("app.deckbox.di")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)

        api(projects.features.sharing.api)
        api(projects.features.decks.api)

        api(libs.compose.runtime)
        api(libs.compose.ui)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.androidx.core)
      }
    }

    jvmTest {
      dependencies {
        implementation(projects.features.decks.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
        // Skiko's native library, for the image export
        implementation(compose.desktop.currentOs)
      }
    }
  }
}
