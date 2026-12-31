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
        api(libs.multiplatform.settings.core)
        api(libs.multiplatform.settings.coroutines)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.androidx.preference)
      }
    }
  }
}
