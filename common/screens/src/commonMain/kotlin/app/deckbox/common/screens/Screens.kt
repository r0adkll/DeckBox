package app.deckbox.common.screens

import app.deckbox.core.games.Game
import app.deckbox.core.parcelize.Parcelize
import com.slack.circuit.runtime.screen.ParcelableScreen

/**
 * This is a dummy screen to fill a blank detail side content since the backstack/navigator requires a
 * non-empty state to be initialized. This will just render a blank screen but will be used to automatically
 * show/hide the side detail content pain
 */
@Parcelize
class RootScreen : BaseScreen(name = "Root")

@Parcelize
data class BoosterPackBuilderScreen(
  val id: String,
) : BaseScreen(name = "BoosterPackBuilder()") {
  override val arguments get() = mapOf("id" to id)

  @CommonIgnoredOnParcel
  override val presentation = Presentation(hideBottomNav = true)
}

@Parcelize
data class BoosterPackPickerScreen(
  val game: Game,
) : OverlayScreen<BoosterPackPickerScreen.Response>(
  name = "BoosterPackPicker()",
) {
  override val arguments get() = mapOf("game" to game)

  sealed interface Response {
    /** @property name null, or blank, for a booster pack that the user has not named */
    data class Pack(val id: String, val name: String?) : Response
    data object NewPack : Response
  }
}

/**
 * @property board the id of the deck's board that cards are added to; null for the main one
 * @property pickerId the picker of the game's `GameDefinition` whose cards are listed; null for every card. Design 0006,
 * section 3
 */
@Parcelize
data class BrowseScreen(
  override val game: Game,
  val deckId: String? = null,
  val packId: String? = null,
  val board: String? = null,
  val pickerId: String? = null,
) : BaseScreen(name = "Browse()"), GameScreen {
  override val arguments
    get() = mapOf(
      "game" to game,
      "deckId" to deckId,
      "packId" to packId,
      "board" to board,
      "pickerId" to pickerId,
    )

  @CommonIgnoredOnParcel
  override val presentation = Presentation(
    hideBottomNav = deckId != null || packId != null,
  )
}

//region Utility Screens

@Parcelize
data class UrlScreen(val url: String) : BaseScreen(name = "UrlScreen()") {
  override val arguments get() = mapOf("url" to url)
}

/**
 * This is a hack to pass data back from a screen that is in an Overlay container to
 * be returned in the [com.slack.circuit.overlay.OverlayNavigator]
 */
@Parcelize
data class OverlayResultScreen<T>(
  @CommonIgnoredOnParcel val result: T? = null,
) : ParcelableScreen

//endregion

/** A screen shown in an overlay that returns a [ResponseT] through [OverlayResultScreen]. */
abstract class OverlayScreen<ResponseT>(name: String) : BaseScreen(name)

/** The class that every other screen extends. A key that only one feature owns goes in that feature's `api` module. */
abstract class BaseScreen(val name: String) : ParcelableScreen {
  open val arguments: Map<String, *>? = null
  open val presentation: Presentation = Presentation()
}

/** A screen that is about one game. The root of the back stack is one, and the tabs are those of its [game]. */
interface GameScreen {
  val game: Game
}

/**
 * How a screen is presented: whether to hide the bottom navigation (if there is any), and whether the screen can be
 * shown as a detail screen, beside the one that opened it.
 */
data class Presentation(
  val hideBottomNav: Boolean = false,
  val isDetailScreen: Boolean = false,
) {
  companion object {
    val Fullscreen: Presentation get() = Presentation(hideBottomNav = true)
  }
}
