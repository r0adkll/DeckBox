import kotlinx.kover.gradle.aggregation.settings.dsl.KoverSettingsExtension
import kotlinx.kover.gradle.plugin.dsl.CoverageUnit

pluginManagement {
  includeBuild("gradle/build-logic")
  repositories {
    google()
    gradlePluginPortal()
    mavenCentral()
  }
}

dependencyResolutionManagement {
  repositories {
    google()
    mavenCentral()

    // Prerelease versions of Compose Multiplatform
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
  }
}

plugins {
  id("org.jetbrains.kotlinx.kover.aggregation") version "0.9.11"
}

extensions.configure<KoverSettingsExtension> {
  enableCoverage()
  reports {
    excludedClasses.add("*.test.*")
    verify {
      rule {
        bound {
          minValue = 24
          coverageUnits = CoverageUnit.LINE
        }
      }
    }
  }
}

rootProject.name = "DeckBox"
include(
  ":app:android",
  ":app:common",
  ":app:desktop",
  ":app:ios",
)
include(":core")
include(
  ":common:screens",
  ":common:compose",
  ":common:settings",
  ":common:test",
)
include(
  ":data:network:api",
  ":data:network:impl",
  ":data:network:test",
  ":data:db",
)
include(
  ":features:expansions:api",
  ":features:expansions:impl",
  ":features:expansions:ui",
  ":features:expansions:test",
)
include(
  ":features:cards:api",
  ":features:cards:impl",
  ":features:cards:ui",
  ":features:cards:test",
)
include(
  ":features:boosterpacks:api",
  ":features:boosterpacks:impl",
  ":features:boosterpacks:ui",
  ":features:boosterpacks:test",
)
include(
  ":features:decks:api",
  ":features:decks:public-ui",
  ":features:decks:impl",
  ":features:decks:ui",
  ":features:decks:test",
)
include(
  ":features:collection:api",
  ":features:collection:impl",
  ":features:collection:ui",
  ":features:collection:test",
)
include(
  ":features:sharing:api",
  ":features:sharing:impl",
  ":features:sharing:test",
)
include(
  ":ui:browse",
  ":ui:filter",
  ":ui:settings",
)
include(
  ":thirdparty:shimmer",
)
include(
  ":backend:contract",
)
include(
  ":games:api",
  ":games:pokemon:impl",
)

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
