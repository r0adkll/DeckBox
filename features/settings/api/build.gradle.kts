plugins {
  id("app.deckbox.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)
      }
    }
  }
}
