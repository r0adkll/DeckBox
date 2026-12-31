// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

fun Project.configureLauncherTasks() {
  androidComponents {
    onVariants { variant ->
      val variantName = variant.name.capitalized()
      tasks.register<Exec>("open$variantName") {
        dependsOn("install$variantName")

        commandLine =
          "adb shell monkey -p ${variant.applicationId.get()} -c android.intent.category.LAUNCHER 1".split(" ")
      }
    }
  }
}

internal fun String.capitalized(): String = replaceFirstChar { it.titlecase() }

private fun Project.androidComponents(action: ApplicationAndroidComponentsExtension.() -> Unit) =
  extensions.configure<ApplicationAndroidComponentsExtension>(action)
