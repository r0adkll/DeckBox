plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.di")
}

// No Compose here. Every feature may depend on this module, so it knows no game. Design 0006, section 3.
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
        api(projects.core)
        api(projects.backend.contract)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
      }
    }
  }
}
