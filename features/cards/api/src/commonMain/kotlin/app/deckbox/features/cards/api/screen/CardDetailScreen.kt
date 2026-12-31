package app.deckbox.features.cards.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.Presentation
import app.deckbox.core.model.Card
import app.deckbox.core.parcelize.Parcelize

@Parcelize
class CardDetailScreen(
  val cardId: String,
  val cardName: String,
  val cardImageLarge: String? = null,
  val deckId: String? = null,
  val packId: String? = null,
) : BaseScreen(name = "CardDetail()") {
  constructor(
    card: Card,
    deckId: String? = null,
    packId: String? = null,
  ) : this(card.id, card.name, card.image.large, deckId, packId)

  override val arguments
    get() = mapOf(
      "cardId" to cardId,
      "cardName" to cardName,
      "cardImageLarge" to cardImageLarge,
      "deckId" to deckId,
      "packId" to packId,
    )

  @CommonIgnoredOnParcel
  override val presentation = Presentation.Fullscreen
}
