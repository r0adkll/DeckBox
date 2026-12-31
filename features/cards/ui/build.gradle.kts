plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.cards.api)
        implementation(projects.features.decks.api)
        implementation(projects.features.expansions.api)
        implementation(projects.features.boosterpacks.api)
        implementation(projects.features.collection.api)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.boosterpacks.test)
        implementation(projects.features.cards.test)
        implementation(projects.features.collection.test)
        implementation(projects.features.decks.test)
        implementation(projects.features.expansions.test)
      }
    }

    jvmMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.compose.ui.tooling.preview)
      }
    }
  }
}
