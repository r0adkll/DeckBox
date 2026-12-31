package app.deckbox.expansions.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.Presentation
import app.deckbox.core.parcelize.Parcelize

@Parcelize
class ExpansionDetailScreen(
  val expansionId: String,
) : BaseScreen(name = "ExpansionDetail()") {
  override val arguments get() = mapOf("expansionId" to expansionId)

  /*
   * This should push this screen during navigation into a sidePanel
   * content navigator so it can be displayed side-by-side to the screen
   * that pushed this one
   */
  @CommonIgnoredOnParcel
  override val presentation = Presentation(isDetailScreen = true)
}
