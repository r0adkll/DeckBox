package app.deckbox.network.direct

import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexPage
import app.deckbox.backend.scrydex.ScrydexResponse
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.network.catalog.RequestToken

/**
 * One request that can cost credits. Two that are equal are the same request, so that one that failed is recognised.
 * See design 0002's table under "Direct mode".
 */
internal sealed interface ScrydexRequest<T> : RequestToken {

  /** What to reserve for it. What it did cost is in its answer. */
  val credits: Int

  suspend fun sendTo(api: ScrydexApi): Result<ScrydexResponse<T>>

  data class Expansions(val language: String, val page: Int) : ScrydexRequest<ScrydexPage<ScrydexExpansion>> {
    override val credits get() = CreditCosts.EXPANSION_LIST_PAGE
    override suspend fun sendTo(api: ScrydexApi) = api.expansions(language, page)
  }

  data class ExpansionCards(
    val language: String,
    val expansionId: String,
    val page: Int,
  ) : ScrydexRequest<ScrydexPage<ScrydexPokemonCard>> {
    override val credits get() = CreditCosts.EXPANSION_CARDS_PAGE
    override suspend fun sendTo(api: ScrydexApi) =
      api.expansionCards(language, expansionId, page).map { it.copy(value = it.value.withoutPocket()) }

    /**
     * An expansion of Pokémon TCG Pocket is hidden as a whole, so it ends here. Otherwise every page of it would be
     * paid for, only to be dropped.
     */
    private fun ScrydexPage<ScrydexPokemonCard>.withoutPocket(): ScrydexPage<ScrydexPokemonCard> =
      if (items.isNotEmpty() && items.all { it.expansion?.isOnlineOnly == true }) {
        copy(items = emptyList(), count = 0, totalCount = 0, unreadable = emptyList())
      } else {
        this
      }
  }

  data class Search(
    val language: String,
    val q: String,
    val orderBy: String,
    val page: Int,
  ) : ScrydexRequest<ScrydexPage<ScrydexPokemonCard>> {
    override val credits get() = CreditCosts.SEARCH_PAGE
    override suspend fun sendTo(api: ScrydexApi) = api.cards(language, q, orderBy, page)
  }

  data class Cards(val ids: Set<String>) : ScrydexRequest<ScrydexPage<ScrydexPokemonCard>> {
    override val credits get() = CreditCosts.CARD_BATCH
    override suspend fun sendTo(api: ScrydexApi) = api.cardsById(ids)
  }

  /** @property language not sent, but the same card is an answer in one language and a failure in another */
  data class Card(val language: String, val id: String) : ScrydexRequest<ScrydexPokemonCard> {
    override val credits get() = CreditCosts.CARD
    override suspend fun sendTo(api: ScrydexApi) = api.card(id)
  }
}
