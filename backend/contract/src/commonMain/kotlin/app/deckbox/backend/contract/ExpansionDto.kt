package app.deckbox.backend.contract

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A released group of cards within a game and language. Design 0002, "Wire types" and Appendix F.
 *
 * @property name in the expansion's language
 * @property attributes extras that only some games have, such as Magic's block
 */
@Serializable
data class ExpansionDto(
  val id: String,
  val game: String,
  val language: String,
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
  val attributes: JsonObject = JsonObject(emptyMap()),
  val updatedAt: Instant,
)

/**
 * The expansion of a card. Design 0002, "Wire types" and Appendix F.
 *
 * [nameEn] and [code] are null when unknown. A code can stand for several expansions, so it is never a key.
 */
@Serializable
data class ExpansionRefDto(
  val id: String,
  val name: String,
  val nameEn: String? = null,
  val code: String? = null,
)
