package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPrice
import app.deckbox.backend.scrydex.dto.ScrydexVariant
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.time.FatherTime
import app.deckbox.network.catalog.ChargedFailureException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope

internal fun TestScope.directCatalogApi(
  api: ScrydexApi,
  ledger: CreditLedger,
  keySaves: StateFlow<Int> = MutableStateFlow(0),
  fatherTime: FatherTime = FakeFatherTime(),
): DirectCatalogApi = DirectCatalogApi(api, ledger, keySaves, fatherTime, asTestDispatcherProvider(), backgroundScope)

/** Without what says that a failure was paid for. */
internal fun Result<*>.unwrapped(): Result<*> =
  exceptionOrNull()?.let { Result.failure<Nothing>((it as? ChargedFailureException)?.cause ?: it) } ?: this

// Everything here is invented. Never copy a real answer of Scrydex: it has not said yet whether they may be published.

internal fun expansion(id: String, isOnlineOnly: Boolean = false) =
  ScrydexExpansion(id = id, name = "Expansion $id", languageCode = "EN", isOnlineOnly = isOnlineOnly)

internal fun card(
  id: String,
  languageCode: String = "EN",
  isOnlineOnly: Boolean = false,
  prices: List<ScrydexPrice> = listOf(rawPrice),
) = ScrydexPokemonCard(
  id = id,
  name = "Card $id",
  languageCode = languageCode,
  expansion = ScrydexPokemonCard.Expansion(id.substringBeforeLast('-'), isOnlineOnly = isOnlineOnly),
  variants = listOf(ScrydexVariant(name = "normal", prices = prices)),
)

internal val rawPrice = ScrydexPrice(type = "raw", condition = "NM", market = 1.11, currency = "USD")
internal val gradedPrice =
  ScrydexPrice(type = "graded", company = "Nobody", grade = "1", market = 2.22, currency = "USD")

internal fun <T> pageOf(
  vararg items: T,
  page: Int = 1,
  totalCount: Int = items.size,
  unreadable: List<String?> = emptyList(),
) = ScrydexPage(items.toList(), page, pageSize = 100, count = items.size, totalCount, unreadable)
