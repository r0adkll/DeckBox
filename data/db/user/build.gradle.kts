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

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sqldelight {
    databases {
      create("UserDatabase") {
        packageName.set("app.deckbox.db.user")
        // Android 12 (API 31), the minimum, has SQLite 3.32.
        dialect(libs.sqldelight.dialect.sqlite)
        // `generateCommonMainUserDatabaseSchema` writes the current version here, and `verifySqlDelightMigration`
        // checks that every version before it migrates to the schema in the `.sq` files.
        schemaOutputDirectory.set(file("src/commonMain/sqldelight/databases"))
        verifyMigrations.set(true)
      }
    }
    linkSqlite.set(true)
  }

  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)

        api(libs.sqldelight.coroutines)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.sqldelight.primitive)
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

    named("androidHostTest") {
      dependencies {
        implementation(libs.junit)
        implementation(libs.robolectric)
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

// CI runs `jvmTest`, not `check`, and a schema change without a migration has to fail there.
tasks.named("jvmTest") {
  dependsOn("verifySqlDelightMigration")
}
