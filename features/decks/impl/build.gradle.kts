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
        implementation(projects.core)
        implementation(projects.data.db)
        implementation(projects.data.db.user)

        api(projects.features.decks.api)
        api(projects.features.cards.api)
        api(projects.features.expansions.api)

        implementation(projects.features.settings.api)

        implementation(libs.compose.runtime)
        implementation(libs.compose.ui)
        implementation(libs.coil.compose)
        implementation(libs.store)
        implementation(libs.kotlinx.atomicfu)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(projects.data.db.mapping)
        // The cards that deck text is tested with. Goes with the demo catalog (#440)
        implementation(projects.data.network.demo)
        implementation(projects.data.network.test)
        // The tests of decks without a catalog use the real catalog repository, rules and in-deck filter
        implementation(projects.features.cards.impl)
        implementation(projects.features.expansions.impl)
        implementation(projects.games.pokemon.impl)
        implementation(projects.ui.filter)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }
  }
}
