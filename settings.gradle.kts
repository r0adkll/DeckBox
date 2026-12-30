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

val isCi = providers.environmentVariable("CI").isPresent
buildCache {
  local {
    isEnabled = !isCi
  }
}

rootProject.name = "DeckBox"
include(":androidApp")
include(":desktopApp")
include(":shared")
include(":core")
include(
  ":common:screens",
  ":common:compose",
  ":common:resources:strings",
  ":common:settings",
  ":common:test",
)
include(
  ":data:network:api",
  ":data:network:impl",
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
  ":di:kotlin-inject-merge",
  ":di:kotlin-inject-merge-annotations",
)
include(
  ":thirdparty:shimmer",
)
include(
  ":backend:contract",
)

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
