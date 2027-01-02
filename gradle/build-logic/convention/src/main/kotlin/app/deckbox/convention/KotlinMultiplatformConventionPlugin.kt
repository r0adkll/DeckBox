// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompileCommon

@OptIn(ExperimentalKotlinGradlePluginApi::class)
open class KotlinMultiplatformConventionPlugin : Plugin<Project> {
  /** Whether the module has the iOS targets, which a server-only build leaves out everywhere. */
  protected open val hasIosTargets: Boolean = true

  override fun apply(target: Project) = with(target) {
    with(pluginManager) {
      apply("org.jetbrains.kotlin.multiplatform")
    }

    extensions.configure<KotlinMultiplatformExtension> {
      applyDefaultHierarchyTemplate()

      jvm()
      if (pluginManager.hasPlugin("com.android.kotlin.multiplatform.library")) {
        extensions.configure<KotlinMultiplatformAndroidLibraryExtension>("android") {
          namespace = androidNamespace(target.path)
          compileSdk {
            version = release(Versions.compileSdk) { minorApiLevel = Versions.compileSdkMinor }
          }
          minSdk = Versions.minSdk
          // Compose Multiplatform resources need this on Android
          androidResources { enable = true }

          // Runs commonTest on Android too, with the testAndroidHostTest task. Host tests are off by default.
          withHostTest {
            // The Compose runtime calls android.os.Trace, which is not implemented in host tests
            isReturnDefaultValues = true
          }
        }
      }

      if (hasIosTargets && !isServerOnly) {
        listOf(
          iosArm64(),
          iosSimulatorArm64(),
        ).forEach { target ->
          target.binaries.framework {
            baseName = path.substring(1).replace(':', '-')
          }
        }
      }

      targets.withType<KotlinNativeTarget>().configureEach {
        binaries.all {
          // Add linker flag for SQLite. See:
          // https://github.com/touchlab/SQLiter/issues/77
          linkerOpts("-lsqlite3")
        }

        compilations.configureEach {
          compileTaskProvider.configure {
            compilerOptions {
              // Enable debug symbols:
              // https://kotlinlang.org/docs/native-ios-symbolication.html
              freeCompilerArgs.add("-Xadd-light-debug=enable")

              // Various opt-ins
              freeCompilerArgs.addAll(
                "-opt-in=kotlinx.cinterop.ExperimentalForeignApi",
                "-opt-in=kotlinx.cinterop.BetaInteropApi",
              )
            }
          }
        }
      }

      targets.configureEach {
        compilations.configureEach {
          compileTaskProvider.configure {
            compilerOptions {
              freeCompilerArgs.add("-Xexpect-actual-classes")
            }
          }
        }
      }

      metadata {
        compilations.configureEach {
          if (name == KotlinSourceSet.COMMON_MAIN_SOURCE_SET_NAME) {
            compileTaskProvider.configure {
              // We replace the default library names with something more unique (the project path).
              // This allows us to avoid the annoying issue of `duplicate library name: foo_commonMain`
              // https://youtrack.jetbrains.com/issue/KT-57914
              val projectPath = this@with.path.substring(1).replace(":", "_")
              this as KotlinCompileCommon
              // Deprecated without a replacement for metadata compilations
              @Suppress("DEPRECATION")
              moduleName.set("${projectPath}_commonMain")
            }
          }
        }
      }

      configureKotlin()
    }
  }
}

/** A multiplatform module that iOS must never link, such as `:backend:scrydex`: the JVM, and Android as above. */
class KotlinMultiplatformJvmConventionPlugin : KotlinMultiplatformConventionPlugin() {
  override val hasIosTargets: Boolean = false
}
