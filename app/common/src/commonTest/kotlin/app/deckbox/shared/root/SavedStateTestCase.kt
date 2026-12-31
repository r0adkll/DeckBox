package app.deckbox.shared.root

/** The base of tests that save state as the platform does. On Android it needs Robolectric's `Parcel`. */
expect abstract class SavedStateTestCase() {
  /** What a new process gets back of [state]. Android writes it to bytes; the other platforms keep the objects. */
  fun throughProcessDeath(state: Map<String, List<Any?>>): Map<String, List<Any?>>
}
