package app.deckbox.backend.scrydex.dto

import kotlinx.serialization.Serializable

/**
 * An expansion in the expansion list.
 *
 * @property name as printed
 * @property code not unique, and often missing
 * @property language its English name, such as `Japanese`
 * @property languageCode in upper case, such as `JA`
 * @property releaseDate `2023/08/31`
 * @property isOnlineOnly true for Pokémon TCG Pocket
 * @property translation only on an expansion that is not in English
 */
@Serializable
data class ScrydexExpansion(
  val id: String,
  val name: String? = null,
  val code: String? = null,
  val series: String? = null,
  val type: String? = null,
  val total: LooseInt = null,
  val printedTotal: LooseInt = null,
  val language: String? = null,
  val languageCode: String? = null,
  val releaseDate: String? = null,
  val logo: String? = null,
  val symbol: String? = null,
  val isOnlineOnly: Boolean = false,
  val translation: Translation? = null,
) {
  @Serializable
  data class Translation(val en: English? = null)

  @Serializable
  data class English(val name: String? = null)
}
