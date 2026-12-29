plugins {
  id("app.deckbox.ui")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.expansions.api)
        implementation(projects.features.cards.api)
        implementation(projects.features.collection.api)
        implementation(projects.ui.filter)
      }
    }
  }
}
