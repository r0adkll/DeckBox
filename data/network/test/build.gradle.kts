plugins {
  id("app.deckbox.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.data.network.api)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.kotlinx.coroutines.test)
      }
    }
  }
}
