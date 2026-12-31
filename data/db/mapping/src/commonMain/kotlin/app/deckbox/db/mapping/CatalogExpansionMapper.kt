package app.deckbox.db.mapping

import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.contract.ExpansionRefDto
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.db.catalog.Expansions
import kotlin.time.Instant

/**
 * The row of this expansion. Design 0001, section 8.
 *
 * @throws IllegalArgumentException if the game is unknown or the id cannot form a key
 */
fun ExpansionDto.toExpansionRow(fetchedAt: Instant): Expansions {
  val key = ExpansionKey.of(gameOf(game), language, id)
  return Expansions(
    key = key,
    game = key.game,
    language = key.language,
    id = key.id,
    name = name,
    name_en = nameEn,
    code = code,
    series = series,
    type = type,
    total = total,
    printed_total = printedTotal,
    release_date = releaseDate,
    logo = logo,
    symbol = symbol,
    is_online_only = isOnlineOnly,
    attributes = attributes.toString(),
    is_complete = true,
    fetched_at = fetchedAt,
  )
}

/** The rows of these expansions, in order. One that [toExpansionRow] refuses is logged and left out. */
fun List<ExpansionDto>.toExpansionRows(fetchedAt: Instant): List<Expansions> = mapNotNull { expansion ->
  orSkip("expansion ${expansion.game}:${expansion.language}:${expansion.id}") { expansion.toExpansionRow(fetchedAt) }
}

/**
 * This expansion as if it had been stored and read back.
 *
 * @throws IllegalArgumentException as [toExpansionRow] does
 */
fun ExpansionDto.toExpansion(): Expansion = toExpansionRow(fetchedAt = updatedAt).toExpansion()

/** The expansion in this row. Its extras stay in the row (design 0001, section 8). */
fun Expansions.toExpansion(): Expansion = Expansion(
  key = key,
  name = name,
  nameEn = name_en,
  code = code,
  series = series,
  type = type,
  total = total,
  printedTotal = printed_total,
  releaseDate = release_date,
  logo = logo,
  symbol = symbol,
  isOnlineOnly = is_online_only,
)

internal fun Expansions.toSummary() = ExpansionSummary(key = key, name = name, nameEn = name_en, code = code)

/** The incomplete row of an expansion known only from a card. */
internal fun ExpansionRefDto.toRow(key: ExpansionKey, fetchedAt: Instant) = Expansions(
  key = key,
  game = key.game,
  language = key.language,
  id = key.id,
  name = name,
  name_en = nameEn,
  code = code,
  series = null,
  type = null,
  total = null,
  printed_total = null,
  release_date = null,
  logo = null,
  symbol = null,
  is_online_only = false,
  attributes = "{}",
  is_complete = false,
  fetched_at = fetchedAt,
)
