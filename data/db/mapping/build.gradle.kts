plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.backend.contract)
        api(projects.data.db.catalog)

        implementation(libs.store)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(projects.data.db.user)
        implementation(projects.data.network.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }
  }
}
