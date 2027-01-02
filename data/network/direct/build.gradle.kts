plugins {
  id("app.deckbox.multiplatform")
}

// Only the desktop app links this module. #431 adds direct mode itself, and Android for its debug builds.
kotlin {
  sourceSets {
    jvmMain {
      dependencies {
        api(projects.data.network.api)
        api(projects.infra.secrets.api)
        api(libs.multiplatform.settings.core)
        implementation(projects.core)

        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.serialization.json)
        implementation(libs.ktor.client.core)
        implementation(libs.ktor.client.logging)
        implementation(libs.ktor.client.okhttp)
      }
    }

    jvmTest {
      dependencies {
        implementation(projects.common.test)
        implementation(projects.infra.secrets.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
        implementation(libs.ktor.client.mock)
        implementation(libs.multiplatform.settings.test)
      }
    }
  }
}
