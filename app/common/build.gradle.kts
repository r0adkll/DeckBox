plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  id("app.deckbox.di")
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(projects.common.screens)
        api(projects.common.compose)

        // Data Modules
        api(projects.data.db)
        // The databases of the new repositories. The graphs have to see what these contribute.
        api(projects.data.db.catalog)
        api(projects.data.db.user)
        api(projects.data.network.impl)
        // Temporary, until the real CatalogApi is bound (#440)
        api(projects.data.network.demo)

        // Feature Modules
        api(projects.features.expansions.impl)
        api(projects.features.expansions.ui)

        api(projects.features.cards.impl)
        api(projects.features.cards.ui)

        api(projects.features.collection.impl)
        api(projects.features.collection.ui)

        api(projects.features.decks.impl)
        api(projects.features.decks.ui)

        api(projects.features.boosterpacks.impl)
        api(projects.features.boosterpacks.ui)

        api(projects.features.sharing.impl)

        api(projects.features.settings.impl)
        api(projects.features.settings.ui)

        // Game Modules
        api(projects.games.pokemon.impl)
        api(projects.games.pokemon.ui)

        // UI Modules
        api(projects.ui.browse)
        api(projects.ui.filter)
        api(projects.ui.pricing)

        api(libs.compose.runtime)
        api(libs.compose.foundation)
        api(libs.compose.material)
        api(libs.compose.material3)
        api(libs.compose.material.icons.extended)
        api(libs.compose.components.resources)
        api(libs.compose.ui)

        api(libs.circuit.foundation)
        api(libs.circuit.overlay)
        api(libs.circuit.runtime)
        api(libs.circuitx.gesture.navigation)
      }
    }

    androidMain {
      dependencies {
        api(libs.androidx.activity.activity)
        api(libs.androidx.activity.compose)
      }
    }

    commonTest {
      dependencies {
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.ui)
      }
    }

    // Robolectric has the real Parcel that screen keys are saved in
    named("androidHostTest") {
      dependencies {
        implementation(libs.junit)
        implementation(libs.robolectric)
      }
    }

    jvmTest {
      dependencies {
        implementation(projects.common.test)
        implementation(libs.compose.ui.test)
      }
    }
  }
}
