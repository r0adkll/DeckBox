package app.deckbox.games.api

import app.deckbox.core.cards.CardKey

/**
 * The result of checking a deck. Design 0001, section 9.
 *
 * @property issues empty when everything was checked and nothing is wrong
 */
data class Validation(val issues: List<ValidationIssue> = emptyList()) {
  /** False while any card is unchecked, even when no rule is broken. Design 0006, section 2. */
  val isValid: Boolean get() = issues.isEmpty()

  companion object {
    val Valid = Validation()
  }
}

/**
 * Something to tell the user about a deck, as data that the UI words. Design 0006, section 3 and Appendix A.
 *
 * Shared UI words every case except [GameSpecific], which the game's own `ui` module words.
 */
sealed interface ValidationIssue {
  /** The cards concerned, each once. Empty when the issue is about the deck as a whole. */
  val cards: List<CardKey>

  /** The deck has too few or too many cards. A null bound is open. */
  data class DeckSize(
    val actual: Int,
    val min: Int?,
    val max: Int?,
    override val cards: List<CardKey> = emptyList(),
  ) : ValidationIssue

  /**
   * Too many copies of the cards that share one name.
   *
   * @property name canonical English
   * @property actual copies across every print, in any language
   */
  data class CopyLimit(
    val name: String,
    val actual: Int,
    val limit: Int,
    override val cards: List<CardKey>,
  ) : ValidationIssue

  /** Cards that could not be checked. They may or may not break a rule. */
  data class Unchecked(
    val reason: UncheckedReason,
    override val cards: List<CardKey>,
  ) : ValidationIssue

  /**
   * An issue only one game has.
   *
   * @property code identifies the message in the game's `ui` module
   * @property args the values the message needs, in the order the code documents
   */
  data class GameSpecific(
    val code: String,
    val args: List<String>,
    override val cards: List<CardKey>,
  ) : ValidationIssue
}

/** Why a card could not be checked. Design 0006, Appendix A. */
enum class UncheckedReason {
  /** Its English name is unknown, so it cannot be matched with its other prints. */
  NoEnglishName,

  /** Another canonical value is unknown, or this build cannot read the card's attributes. */
  Incomplete,
}
