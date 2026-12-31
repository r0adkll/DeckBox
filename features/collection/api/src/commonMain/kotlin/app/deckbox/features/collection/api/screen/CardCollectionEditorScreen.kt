package app.deckbox.features.collection.api.screen

import app.deckbox.common.screens.OverlayScreen
import app.deckbox.core.model.Card
import app.deckbox.core.parcelize.Parcelize

@Parcelize
class CardCollectionEditorScreen(
  val cardId: String,
  val cardName: String,
  val cardImageLarge: String,
) : OverlayScreen<Unit>(name = "CardCollectionEditor()") {
  constructor(
    card: Card,
  ) : this(card.id, card.name, card.image.large)

  override val arguments
    get() = mapOf(
      "cardId" to cardId,
      "cardName" to cardName,
      "cardImageLarge" to cardImageLarge,
    )
}
