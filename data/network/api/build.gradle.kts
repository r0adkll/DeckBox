plugins {
  id("app.deckbox.multiplatform")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        // CatalogApi returns the contract's wire types.
        api(projects.backend.contract)
        implementation(projects.core)
        implementation(libs.kotlinx.coroutines.core)
      }
    }
  }
}
