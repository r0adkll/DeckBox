package app.deckbox.games.api

/**
 * How the filter sheet shows one field of the game's search schema. The schema has the field's kind, operators,
 * bounds and options. Design 0001, section 7 and design 0006, section 4.
 *
 * @property labelKey resolved by the game's `ui` module, as any icon is
 * @property group label key of the group the field is listed under. Fields with the same key form one group
 * @property order place in the whole sheet, lowest first. A group stands where its first field does
 */
data class FilterPresentation(
  val labelKey: String,
  val group: String,
  val order: Int,
  val control: ControlHint = ControlHint.Auto,
)

/** Which control a field prefers. Design 0006, Appendices A and F. */
enum class ControlHint {
  /** The sheet chooses from the field's kind. */
  Auto,
  Chips,

  /** A searchable list, for a choice with many options. */
  List,

  /** A grid of the game's symbols. */
  Symbols,
  Range,
  Text,
  Expansion,
}
