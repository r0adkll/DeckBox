plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.di")
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.sqldelight)
}

// Circuit code generation is off because it would put the Compose runtime on the classpath.
@OptIn(dev.zacsweers.metro.gradle.ExperimentalMetroGradleApi::class)
metro {
  enableCircuitCodegen.set(false)
}

sqldelight {
  databases {
    create("CatalogDatabase") {
      packageName.set("app.deckbox.db.catalog")
      // Upserts need SQLite 3.24. Android 12 (minSdk 31) has 3.32, and there is no dialect between 3.30 and 3.33.
      dialect(libs.sqldelight.dialect.sqlite)
    }
  }
  linkSqlite.set(true)
}

kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)

        api(libs.sqldelight.coroutines)
        implementation(libs.sqldelight.primitive)
        implementation(libs.kotlinx.atomicfu)
        implementation(libs.kotlinx.serialization.json)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }

    androidMain {
      dependencies {
        implementation(libs.sqldelight.android)
      }
    }

    getByName("androidHostTest") {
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
