package app.deckbox.shared.root

actual abstract class SavedStateTestCase {
  actual fun throughProcessDeath(state: Map<String, List<Any?>>): Map<String, List<Any?>> = state
}
