plugins {
  id("app.deckbox.ui")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        implementation(projects.data.network.api)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.data.network.test)
      }
    }

    // Robolectric gives the tests Android's own number and date formats
    named("androidHostTest") {
      dependencies {
        implementation(libs.junit)
        implementation(libs.robolectric)
      }
    }

    jvmTest {
      dependencies {
        implementation(libs.compose.ui.test)
      }
    }
  }
}
