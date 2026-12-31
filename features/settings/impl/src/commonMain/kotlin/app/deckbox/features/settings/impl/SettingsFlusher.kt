package app.deckbox.features.settings.impl

/**
 * Saves what has been written to the app-wide store before it returns. An ordinary write is saved some time later,
 * and is lost if the app ends first.
 */
fun interface SettingsFlusher {

  /** Throws if the store could not be saved. */
  fun flush()
}
