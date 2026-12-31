plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.di")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)
        implementation(projects.games.api)

        api(projects.features.settings.api)
        api(libs.multiplatform.settings.core)
        api(libs.multiplatform.settings.coroutines)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
        implementation(libs.multiplatform.settings.test)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.androidx.preference)
      }
    }
  }
}
