// Copyright 2026, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.backend.server.config

/** A value that must not be logged or sent. Its string form hides it; only [reveal] gives it back. */
class Secret(private val value: String) {
  fun reveal(): String = value

  override fun toString(): String = "<redacted>"

  override fun equals(other: Any?): Boolean = other is Secret && other.value == value

  override fun hashCode(): Int = value.hashCode()
}
