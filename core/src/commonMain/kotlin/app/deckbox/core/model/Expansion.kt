package app.deckbox.core.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

typealias ExpansionId = String

data class Expansion(
  val id: ExpansionId,
  val name: String,
  val releaseDate: LocalDate,
  val total: Int,
  val series: String,
  val printedTotal: Int,
  val legalities: Legalities?,
  val ptcgoCode: String?,
  val updatedAt: LocalDateTime,
  val images: Images,
) {

  data class Images(
    val symbol: String,
    val logo: String,
  )
}
