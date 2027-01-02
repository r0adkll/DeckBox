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

dependencies {
  compileOnly(libs.android.gradle.plugin)
  compileOnly(libs.compose.compiler.gradle.plugin)
  compileOnly(libs.compose.gradle.plugin)
  compileOnly(libs.kotlin.gradle.plugin)
  implementation(libs.metro.gradle.plugin)

  testImplementation(libs.junit)
  testImplementation(libs.kotlin.test)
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

    register("kotlinMultiplatformJvm") {
      id = "app.deckbox.multiplatform.jvm"
      implementationClass = "app.deckbox.convention.KotlinMultiplatformJvmConventionPlugin"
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

    register("ktorServer") {
      id = "app.deckbox.ktor.server"
      implementationClass = "app.deckbox.convention.KtorServerConventionPlugin"
    }

    register("parcelize") {
      id = "app.deckbox.parcelize"
      implementationClass = "app.deckbox.convention.ParcelizeConventionPlugin"
    }
  }
}
