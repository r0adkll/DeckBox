package app.deckbox.core.cards

import app.deckbox.core.games.Game
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * A released group of cards within a game and language. Design 0001, section 3 and the `expansions` table in
 * Appendix B. Stored as columns, so it is not serialised.
 *
 * The table's `attributes` column (extras such as Magic's block) is not exposed until a game reads one (section 8).
 */
data class Expansion(
  val key: ExpansionKey,
  /** The name in the expansion's language. */
  val name: String,
  val nameEn: String?,
  val code: String?,
  val series: String?,
  val type: String?,
  val total: Int?,
  val printedTotal: Int?,
  val releaseDate: LocalDate?,
  val logo: String?,
  val symbol: String?,
  val isOnlineOnly: Boolean = false,
) {
  val game: Game get() = key.game

  /** Lower-case language code, such as `en` or `ja`. */
  val language: String get() = key.language
}

/**
 * The partial expansion nested on a card, which has no logo or symbol. Design 0001, sections 2.1 and 8; the
 * properties are those of the wire type's expansion reference (design 0002, Appendix F).
 *
 * @property nameEn null when unknown; filled from the stored expansion where there is one
 * @property code null when unknown; filled in the same way
 */
@Serializable
data class ExpansionSummary(
  val key: ExpansionKey,
  val name: String,
  val nameEn: String?,
  val code: String?,
)
