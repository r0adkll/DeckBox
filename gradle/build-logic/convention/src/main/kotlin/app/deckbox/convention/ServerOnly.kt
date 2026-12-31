// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.convention

import org.gradle.api.Project

/** True in a server-only build, `-Pdeckbox.serverOnly=true`. Shared modules then have only their JVM target. */
internal val Project.isServerOnly: Boolean
  get() = providers.gradleProperty("deckbox.serverOnly").orNull == "true"
