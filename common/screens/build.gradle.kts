plugins {
  id("app.deckbox.android.library")
  id("app.deckbox.multiplatform")
  alias(libs.plugins.kotlin.parcelize)
}

kotlin {
  androidTarget {
    compilerOptions {
      // K2 no longer sees @Parcelize through the expect/actual typealias, so name our annotation explicitly.
      // https://kotlinlang.org/docs/whatsnew20.html
      freeCompilerArgs.addAll(
        "-P",
        "plugin:org.jetbrains.kotlin.parcelize:additionalAnnotation=app.deckbox.common.screens.CommonParcelize",
      )
    }
  }

  sourceSets {
    commonMain {
      dependencies {
        api(projects.core)
        api(libs.circuit.runtime)
        api(libs.circuit.retained)
      }
    }
  }
}
