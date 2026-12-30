plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.features.cards.api)
        implementation(projects.features.collection.api)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.features.cards.test)
        implementation(projects.features.collection.test)
      }
    }
  }
}
