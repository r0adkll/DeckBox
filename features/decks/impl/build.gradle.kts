import app.deckbox.convention.addKspDependencyForCommon

plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  id("app.deckbox.compose")
  alias(libs.plugins.ksp)
}

@OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)
kotlin {
  sourceSets {
    commonMain {
      dependencies {
        implementation(projects.core)
        implementation(projects.common.settings)
        implementation(projects.data.db)

        api(projects.features.decks.api)
        api(projects.features.cards.api)
        api(projects.features.expansions.api)

        implementation(compose.runtime)
        implementation(compose.ui)
        implementation(libs.coil.compose)
        implementation(libs.store)
        implementation(libs.kotlinx.atomicfu)
      }
    }

    commonTest {
      dependencies {
        implementation(projects.common.test)
        implementation(libs.bundles.test.common)
        implementation(libs.bundles.test.impl)
      }
    }
  }
}

addKspDependencyForCommon(projects.di.kotlinInjectMerge)
