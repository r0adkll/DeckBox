plugins {
  id("app.deckbox.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.features.boosterpacks.api)
      }
    }
  }
}
