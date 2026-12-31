package app.deckbox.shared

import java.util.prefs.AbstractPreferences
import java.util.prefs.Preferences
import java.util.prefs.PreferencesFactory

/**
 * Keeps [Preferences] in memory for the whole test JVM, so building the desktop graph does not touch the
 * preferences of whoever runs the tests. Registered in `META-INF/services/java.util.prefs.PreferencesFactory`.
 */
class InMemoryPreferencesFactory : PreferencesFactory {
  private val system = InMemoryPreferences(parent = null, name = "")
  private val user = InMemoryPreferences(parent = null, name = "")

  override fun systemRoot(): Preferences = system
  override fun userRoot(): Preferences = user
}

class InMemoryPreferences(
  parent: InMemoryPreferences?,
  name: String,
) : AbstractPreferences(parent, name) {
  private val values = mutableMapOf<String, String>()
  private val children = mutableMapOf<String, InMemoryPreferences>()

  override fun putSpi(key: String, value: String) {
    values[key] = value
  }

  override fun getSpi(key: String): String? = values[key]

  override fun removeSpi(key: String) {
    values.remove(key)
  }

  override fun removeNodeSpi() {
    (parent() as? InMemoryPreferences)?.children?.remove(name())
  }

  override fun keysSpi(): Array<String> = values.keys.toTypedArray()

  override fun childrenNamesSpi(): Array<String> = children.keys.toTypedArray()

  override fun childSpi(name: String): AbstractPreferences =
    children.getOrPut(name) { InMemoryPreferences(this, name) }

  override fun syncSpi() = Unit

  override fun flushSpi() = Unit
}
