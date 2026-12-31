// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Applies the Android KMP library plugin. Apply it before `app.deckbox.multiplatform`, which adds and configures the
 * Android target only when this plugin is already there.
 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
  override fun apply(target: Project) {
    with(target) {
      with(pluginManager) {
        apply("com.android.kotlin.multiplatform.library")
        // The KMP library plugin alone leaves the lint task without this module's own sources
        apply("com.android.lint")
        apply("org.gradle.android.cache-fix")
      }
    }
  }
}
