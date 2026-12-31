package app.deckbox.expansions.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.common.screens.CommonIgnoredOnParcel
import app.deckbox.common.screens.CommonTypeParceler
import app.deckbox.common.screens.ExpansionKeyParceler
import app.deckbox.common.screens.Presentation
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.parcelize.Parcelize

@Parcelize
@CommonTypeParceler<ExpansionKey, ExpansionKeyParceler>
data class ExpansionDetailScreen(
  val key: ExpansionKey,
) : BaseScreen(name = "ExpansionDetail()") {
  override val arguments get() = mapOf("key" to key.value)

  /*
   * This should push this screen during navigation into a sidePanel
   * content navigator so it can be displayed side-by-side to the screen
   * that pushed this one
   */
  @CommonIgnoredOnParcel
  override val presentation = Presentation(isDetailScreen = true)
}
