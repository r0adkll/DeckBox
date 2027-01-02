package app.deckbox.network.direct

import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings

/**
 * Preferences that are written to memory and saved only by [flush], as those of desktop are.
 *
 * @property isBroken whether [flush] fails
 */
internal class SavedSettings private constructor(
  private val memory: MutableMap<String, Any>,
) : Settings by MapSettings(memory) {

  constructor() : this(mutableMapOf())

  var isBroken = false
  private var saved = emptyMap<String, Any>()

  fun flush() {
    if (isBroken) error("The preferences cannot be saved")
    saved = toMap()
  }

  /** What the app finds when it starts again after it was quit. */
  fun afterQuit() = SavedSettings(memory.toMutableMap())

  /** What it finds after a crash. */
  fun afterCrash() = SavedSettings(saved.toMutableMap())

  fun toMap(): Map<String, Any> = memory.toMap()
}
