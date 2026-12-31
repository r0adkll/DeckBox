package app.deckbox.features.cards.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.CommonParcelable
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.ExpansionKeyParceler
import app.deckbox.common.screens.Presentation
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class CardDetailPagerScreen(
  val pagedCards: PagedCards,
) : BaseScreen(name = "CardDetailPager()") {

  @Parcelize
  sealed class PagedCards : CommonParcelable {
    data class AsList(
      val initialCard: CardDetailScreen,
      val cards: List<CardDetailScreen>,
    ) : PagedCards()

    data class AsDeck(
      val initialCard: CardDetailScreen,
      val deckId: String,
    ) : PagedCards()

    data class AsBoosterPack(
      val initialCard: CardDetailScreen,
      val packId: String,
    ) : PagedCards()

    @CommonTypeParceler<ExpansionKey, ExpansionKeyParceler>
    data class AsExpansion(
      val initialCard: CardDetailScreen,
      val expansionKey: ExpansionKey,
    ) : PagedCards()
  }

  override val arguments: Map<String, *>
    get() = mapOf(
      "pagedCards" to pagedCards,
    )

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation.Fullscreen
}
