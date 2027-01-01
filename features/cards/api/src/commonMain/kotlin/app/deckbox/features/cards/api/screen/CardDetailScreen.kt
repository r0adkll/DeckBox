package app.deckbox.features.cards.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CardKeyParceler
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.Presentation
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.parcelize.Parcelize

/**
 * @property isSwipedTo whether this is a page of the pager that the user gets to by swiping, and not the card that they
 * opened. In direct mode such a page fetches nothing by itself, because each card would cost a credit. Design 0006,
 * amendment 4, A34
 */
@Parcelize
@CommonTypeParceler<CardKey, CardKeyParceler>
data class CardDetailScreen(
  val key: CardKey,
  val cardName: String,
  val cardImageLarge: String? = null,
  val deckId: String? = null,
  val packId: String? = null,
  val isSwipedTo: Boolean = false,
) : BaseScreen(name = "CardDetail()") {
  /** Carries the printed name and the large front image, to show until the card has loaded. */
  constructor(
    card: Card,
    deckId: String? = null,
    packId: String? = null,
    isSwipedTo: Boolean = false,
  ) : this(card.key, card.name, card.frontImage?.large, deckId, packId, isSwipedTo)

  override val arguments
    get() = mapOf(
      "key" to key.value,
      "cardName" to cardName,
      "cardImageLarge" to cardImageLarge,
      "deckId" to deckId,
      "packId" to packId,
      "isSwipedTo" to isSwipedTo,
    )

  @CommonIgnoredOnParcel
  override val presentation = Presentation.Fullscreen
}
