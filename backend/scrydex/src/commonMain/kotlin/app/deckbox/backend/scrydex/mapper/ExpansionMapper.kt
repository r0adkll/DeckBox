package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.ExpansionRefDto
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

internal const val POKEMON_GAME = "pokemon"
internal const val ENGLISH = "en"

/** The language code as the routes have it. What has none is in English. */
internal fun String?.toLanguage(): String = orNullIfBlank()?.lowercase() ?: ENGLISH

/**
 * This expansion as the server and direct mode send it. Design 0002, "Wire types".
 *
 * @param receivedAt when Scrydex answered
 */
fun ScrydexExpansion.toExpansionDto(receivedAt: Instant): ExpansionDto {
  val language = languageCode.toLanguage()
  val printedName = name.name()
  val nameEn = if (language == ENGLISH) printedName else translation?.en?.name.name()
  return ExpansionDto(
    id = id,
    game = POKEMON_GAME,
    language = language,
    name = printedName ?: nameEn ?: id,
    nameEn = nameEn,
    code = code.orNullIfBlank(),
    series = series.text(),
    type = type.orNullIfBlank(),
    total = total,
    printedTotal = printedTotal,
    releaseDate = releaseDate?.toDate(),
    logo = logo.orNullIfBlank(),
    symbol = symbol.orNullIfBlank(),
    isOnlineOnly = isOnlineOnly,
    updatedAt = receivedAt,
  )
}

/** Scrydex writes `2001/02/03`. */
private fun String.toDate(): LocalDate? = LocalDate.Formats.ISO.parseOrNull(replace('/', '-'))

/** The card's expansion. An id that is missing is the part of the card's id before the number. */
internal fun ScrydexPokemonCard.expansionRef(isEnglish: Boolean): ExpansionRefDto {
  val id = expansion?.id.orNullIfBlank() ?: id.substringBeforeLast('-')
  val printedName = expansion?.name.name()
  val nameEn = if (isEnglish) printedName else expansion?.translation?.en?.name.name()
  return ExpansionRefDto(
    id = id,
    name = printedName ?: nameEn ?: id,
    nameEn = nameEn,
    code = expansion?.code.orNullIfBlank(),
  )
}
