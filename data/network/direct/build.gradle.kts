plugins {
  id("app.deckbox.android.library")
  // No iOS targets: direct mode is never on iOS, and iOS must not link :backend:scrydex
  id("app.deckbox.multiplatform.jvm")
}

// Only the desktop app links this module so far. Android's debug builds come with a later part of #431.
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.data.network.api)
        api(projects.core)
        api(projects.backend.scrydex)
        api(libs.multiplatform.settings.core)

        implementation(libs.kotlinx.coroutines.core)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        // The real repositories, to prove that what they have stored costs no credits
        implementation(projects.features.cards.impl)
        implementation(projects.features.expansions.impl)
        implementation(libs.multiplatform.settings.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }

    jvmMain {
      dependencies {
        api(projects.infra.secrets.api)

        implementation(libs.kotlinx.serialization.json)
      }
    }

    jvmTest {
      dependencies {
        implementation(projects.infra.secrets.test)
      }
    }
  }
}
