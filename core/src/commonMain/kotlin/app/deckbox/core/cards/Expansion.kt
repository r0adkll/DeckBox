package app.deckbox.core.cards

import app.deckbox.core.games.Game
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/**
 * A released group of cards within a game and language. Design 0001, section 3 and the `expansions` table in
 * Appendix B. Stored as columns, so it is not serialised.
 *
 * GAP: the table's `attributes` column (game-specific extras, such as Magic's block) has no domain type in the
 * design and none is named for Pokémon, so it is left out.
 */
data class Expansion(
  val key: ExpansionKey,
  val game: Game,
  /** Lower-case language code, as in [key]. */
  val language: String,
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
)

/**
 * The partial expansion nested on a card, which has no logo or symbol. Design 0001, sections 2.1 and 8; the
 * properties are those of the wire type's expansion reference (design 0002, Appendix F).
 */
@Serializable
data class ExpansionSummary(
  val key: ExpansionKey,
  val name: String,
  val nameEn: String?,
  val code: String?,
)
