package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.Presentation
import app.deckbox.core.parcelize.Parcelize

@Parcelize
data class DeckBuilderScreen(
  val id: String,
) : BaseScreen(name = "DeckBuilder()") {
  override val arguments get() = mapOf("id" to id)

  @CommonIgnoredOnParcel
  override val presentation = Presentation(hideBottomNav = true)
}
