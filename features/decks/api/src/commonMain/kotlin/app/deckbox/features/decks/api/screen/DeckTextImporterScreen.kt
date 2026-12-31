package app.deckbox.features.decks.api.screen

import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.Presentation
import app.deckbox.core.parcelize.Parcelize

@Parcelize
class DeckTextImporterScreen : ImportScreen(name = "DeckTextImporter()") {

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation(hideBottomNav = true)
}
