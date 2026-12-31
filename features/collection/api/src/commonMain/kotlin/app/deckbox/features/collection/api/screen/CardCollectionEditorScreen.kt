package app.deckbox.features.collection.api.screen

import app.deckbox.common.screens.CardKeyParceler
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.OverlayScreen
import app.deckbox.core.cards.CardKey
import app.deckbox.core.parcelize.Parcelize

@Parcelize
@CommonTypeParceler<CardKey, CardKeyParceler>
data class CardCollectionEditorScreen(
  val key: CardKey,
) : OverlayScreen<Unit>(name = "CardCollectionEditor()") {
  override val arguments get() = mapOf("key" to key.value)
}
