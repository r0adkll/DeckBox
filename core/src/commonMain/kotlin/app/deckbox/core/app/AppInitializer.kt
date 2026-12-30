package app.deckbox.core.app

/** Work that must finish before the first screen is shown. Runs on the main thread, so it must be quick. */
interface AppInitializer {
  fun onInitialize()
}
