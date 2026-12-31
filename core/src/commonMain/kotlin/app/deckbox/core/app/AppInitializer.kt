package app.deckbox.core.app

/** Work that must finish before the first screen is shown. Runs on the main thread, so it must be quick. */
interface AppInitializer {
  /** Initializers with a higher priority run first. The order between equal priorities is not defined. */
  val priority: Int get() = DEFAULT_PRIORITY

  fun onInitialize()

  companion object {
    const val LOWEST_PRIORITY = Int.MIN_VALUE
    const val DEFAULT_PRIORITY = 0
    const val HIGHEST_PRIORITY = Int.MAX_VALUE
  }
}
