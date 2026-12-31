plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.di")
}

// No Compose here. Only the app graph depends on this module, never a feature. Design 0006, section 3.
//
// Circuit code generation is off because it would put the Compose runtime on the classpath.
@OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)
metro {
  enableCircuitCodegen.set(false)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.games.api)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
      }
    }
  }
}
