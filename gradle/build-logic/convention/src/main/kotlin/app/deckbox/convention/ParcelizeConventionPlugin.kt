// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

/** Applies the Parcelize compiler plugin and has it process `app.deckbox.core.parcelize.Parcelize` on Android. */
class ParcelizeConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) = with(target) {
    pluginManager.apply("org.jetbrains.kotlin.plugin.parcelize")

    extensions.configure<KotlinMultiplatformExtension> {
      targets.configureEach {
        if (platformType == KotlinPlatformType.androidJvm) {
          compilations.configureEach {
            compileTaskProvider.configure {
              compilerOptions {
                freeCompilerArgs.addAll(
                  "-P",
                  "plugin:org.jetbrains.kotlin.parcelize:additionalAnnotation=app.deckbox.core.parcelize.Parcelize",
                )
              }
            }
          }
        }
      }

      // Lint only knows Android's own @Parcelize, so it reports every class with ours as missing its CREATOR
      extensions.configure<KotlinMultiplatformAndroidLibraryExtension>("android") {
        lint.disable += "ParcelCreator"
      }
    }
  }
}
