package app.deckbox.features.cards.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CardKeyParceler
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.Presentation
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.parcelize.Parcelize

@Parcelize
@CommonTypeParceler<CardKey, CardKeyParceler>
data class CardDetailScreen(
  val key: CardKey,
  val cardName: String,
  val cardImageLarge: String? = null,
  val deckId: String? = null,
  val packId: String? = null,
) : BaseScreen(name = "CardDetail()") {
  /** Carries the printed name and the large front image, to show until the card has loaded. */
  constructor(
    card: Card,
    deckId: String? = null,
    packId: String? = null,
  ) : this(card.key, card.name, card.frontImage?.large, deckId, packId)

  override val arguments
    get() = mapOf(
      "key" to key.value,
      "cardName" to cardName,
      "cardImageLarge" to cardImageLarge,
      "deckId" to deckId,
      "packId" to packId,
    )

  @CommonIgnoredOnParcel
  override val presentation = Presentation.Fullscreen
}
