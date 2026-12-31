// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import com.android.build.api.dsl.ApplicationBaseFlavor
import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * Configures the Android application and test plugins. Library modules use the Android KMP library plugin, which has no
 * [CommonExtension] and is configured in [KotlinMultiplatformConventionPlugin].
 */
internal fun Project.configureAndroid(computeNamespace: Boolean = true) {
  extensions.configure<CommonExtension> {
    if (computeNamespace) {
      namespace = androidNamespace(path)
    }
    compileSdk {
      version = release(Versions.compileSdk) { minorApiLevel = Versions.compileSdkMinor }
    }

    with(defaultConfig) {
      minSdk = Versions.minSdk
      if (this is ApplicationBaseFlavor) {
        targetSdk = Versions.targetSdk
      }
    }

    // Source and target compatibility follow the Java toolchain, see Java.kt
    with(compileOptions) {
      // https://developer.android.com/studio/write/java8-support
      isCoreLibraryDesugaringEnabled = true
    }

    // The Compose runtime calls android.os.Trace, which is not implemented in local unit tests
    testOptions.unitTests.isReturnDefaultValues = true
  }

  dependencies {
    // https://developer.android.com/studio/write/java8-support
    "coreLibraryDesugaring"(libs.findLibrary("tools.desugarjdklibs").get())
  }
}

/** The namespace of the module at the Gradle [path], for example `app.deckbox.features.decks.public_ui`. */
internal fun androidNamespace(path: String): String =
  "app.deckbox.${path.removePrefix(":").replace(':', '.').replace('-', '_')}"
