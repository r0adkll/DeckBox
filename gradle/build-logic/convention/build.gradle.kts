// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

plugins {
  `kotlin-dsl`
}

java {
  toolchain {
    languageVersion.set(JavaLanguageVersion.of(21))
  }
}

kotlin {
  compilerOptions {
    // Gradle 8.14 compiles this build with its own Kotlin 2.0, which refuses to read the metadata of Metro's and
    // Kotlin's Gradle plugins. Gradle 9 does not need this: https://github.com/r0adkll/DeckBox/issues/408
    freeCompilerArgs.add("-Xskip-metadata-version-check")
  }
}

dependencies {
  compileOnly(libs.android.gradlePlugin)
  compileOnly(libs.composeMultiplatform.gradlePlugin)
  compileOnly(libs.kotlin.gradlePlugin)
  implementation(libs.metro.gradlePlugin)
}

gradlePlugin {
  plugins {
    register("root") {
      id = "app.deckbox.root"
      implementationClass = "app.deckbox.convention.RootConventionPlugin"
    }

    register("ui") {
      id = "app.deckbox.ui"
      implementationClass = "app.deckbox.convention.UiConventionPlugin"
    }

    register("di") {
      id = "app.deckbox.di"
      implementationClass = "app.deckbox.convention.DiConventionPlugin"
    }

    register("compose") {
      id = "app.deckbox.compose"
      implementationClass = "app.deckbox.convention.ComposeConventionPlugin"
    }

    register("kotlinMultiplatform") {
      id = "app.deckbox.multiplatform"
      implementationClass = "app.deckbox.convention.KotlinMultiplatformConventionPlugin"
    }

    register("kotlinAndroid") {
      id = "app.deckbox.kotlin.android"
      implementationClass = "app.deckbox.convention.KotlinAndroidConventionPlugin"
    }

    register("kotlinJvm") {
      id = "app.deckbox.kotlin.jvm"
      implementationClass = "app.deckbox.convention.KotlinJvmConventionPlugin"
    }

    register("androidApplication") {
      id = "app.deckbox.android.application"
      implementationClass = "app.deckbox.convention.AndroidApplicationConventionPlugin"
    }

    register("androidLibrary") {
      id = "app.deckbox.android.library"
      implementationClass = "app.deckbox.convention.AndroidLibraryConventionPlugin"
    }

    register("androidTest") {
      id = "app.deckbox.android.test"
      implementationClass = "app.deckbox.convention.AndroidTestConventionPlugin"
    }
  }
}
