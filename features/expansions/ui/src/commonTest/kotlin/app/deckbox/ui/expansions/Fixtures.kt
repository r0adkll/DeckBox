package app.deckbox.ui.expansions

import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.catalog.Stored
import app.deckbox.core.games.Game
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

fun expansionKey(id: String, language: String = "en") = ExpansionKey.of(Game.Pokemon, language, id)

fun catalogExpansion(id: String, name: String = id, series: String? = null, year: Int = 2000) = Expansion(
  key = expansionKey(id),
  name = name,
  nameEn = null,
  code = null,
  series = series,
  type = null,
  total = 110,
  printedTotal = 100,
  releaseDate = LocalDate(year, 1, 1),
  logo = null,
  symbol = null,
)

val japaneseExpansion = catalogExpansion("sv3_ja", "黒炎の支配者")
  .copy(key = expansionKey("sv3_ja", "ja"), nameEn = "Ruler of the Black Flame")

fun <T> stored(value: T) = Result.success(Stored(value, Freshness(Instant.DISTANT_PAST, Instant.DISTANT_PAST)))

/** What a screen says for each reason that the catalog cannot be asked. */
val blockedNotices = mapOf(
  CatalogAccess.NotInBuild to CatalogNotice.NotInBuild,
  CatalogAccess.NoKey to CatalogNotice.NoKey,
  CatalogAccess.LimitReached to CatalogNotice.LimitReached,
)
