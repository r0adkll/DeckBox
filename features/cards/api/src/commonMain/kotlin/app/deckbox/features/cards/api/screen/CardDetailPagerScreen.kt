package app.deckbox.features.cards.api.screen

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.CommonParcelable
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.ExpansionKeyParceler
import app.deckbox.common.screens.Presentation
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize

/** Card detail for every card of a list, a page for each. */
@Parcelize
data class CardDetailPagerScreen(
  val pagedCards: PagedCards,
) : BaseScreen(name = "CardDetailPager()") {

  /** Where the cards come from. Design 0006, section 2 ("Favorites"). */
  @Parcelize
  sealed class PagedCards : CommonParcelable {

    /** The page to start at. The other pages are about the same deck or booster pack, if it has one. */
    abstract val initialCard: CardDetailScreen

    data class AsDeck(
      override val initialCard: CardDetailScreen,
      val deckId: String,
    ) : PagedCards()

    data class AsBoosterPack(
      override val initialCard: CardDetailScreen,
      val packId: String,
    ) : PagedCards()

    @CommonTypeParceler<ExpansionKey, ExpansionKeyParceler>
    data class AsExpansion(
      override val initialCard: CardDetailScreen,
      val expansionKey: ExpansionKey,
    ) : PagedCards()

    data class AsFavorites(
      override val initialCard: CardDetailScreen,
      val game: Game,
    ) : PagedCards()

    /** @property language a lower-case code, such as `en` or `ja` */
    @CommonTypeParceler<CardQuery, CardQueryParceler>
    data class AsSearch(
      override val initialCard: CardDetailScreen,
      val game: Game,
      val language: String,
      val query: CardQuery,
    ) : PagedCards()
  }

  override val arguments: Map<String, *>
    get() = mapOf(
      "pagedCards" to pagedCards,
    )

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation.Fullscreen
}
