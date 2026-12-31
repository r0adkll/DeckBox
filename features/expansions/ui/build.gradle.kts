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
        implementation(projects.features.settings.api)
        implementation(projects.ui.filter)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.cards.test)
        implementation(projects.features.collection.test)
        implementation(projects.features.expansions.test)
        implementation(projects.features.settings.test)
      }
    }
  }
}
