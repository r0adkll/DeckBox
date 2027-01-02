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

rootProject.name = "DeckBox"

// `-Pdeckbox.serverOnly=true` builds the server without the app: only the backend modules and the build logic are
// included, so no Android SDK is needed. The multiplatform convention plugins read the same property.
val serverOnly = providers.gradleProperty("deckbox.serverOnly").orNull == "true"

include(
  ":backend:contract",
  ":backend:scrydex",
  ":backend:server",
)

if (serverOnly) {
  // The app's root build script declares the Android and Compose plugins, so the server has its own.
  rootProject.buildFileName = "build.server-only.gradle.kts"
} else {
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
    ":common:test",
  )
  include(
    ":data:network:api",
    ":data:network:demo",
    ":data:network:direct",
    ":data:network:impl",
    ":data:network:test",
    ":data:db:catalog",
    ":data:db:mapping",
    ":data:db:user",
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
    ":features:settings:api",
    ":features:settings:impl",
    ":features:settings:ui",
    ":features:settings:test",
  )
  include(
    ":infra:secrets:api",
    ":infra:secrets:impl",
    ":infra:secrets:test",
  )
  include(
    ":ui:browse",
    ":ui:filter",
    ":ui:pricing",
  )
  include(
    ":thirdparty:shimmer",
  )
  include(
    ":games:api",
    ":games:public-ui",
    ":games:pokemon:impl",
    ":games:pokemon:ui",
  )
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
