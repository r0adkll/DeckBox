plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.data.db)
        api(projects.data.db.catalog)
        api(projects.data.db.user)
        api(libs.assertk)
        api(libs.kotlinx.coroutines.test)
        api(libs.turbine)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.sqldelight.sqlite)
      }
    }

    iosMain {
      dependencies {
        implementation(libs.sqldelight.native)
      }
    }

    jvmMain {
      dependencies {
        implementation(libs.sqldelight.sqlite)
      }
    }
  }
}
