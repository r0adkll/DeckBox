plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.cards.api)
        implementation(projects.features.collection.api)
        implementation(projects.ui.pricing)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.cards.test)
        implementation(projects.features.collection.test)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
      }
    }
  }
}
