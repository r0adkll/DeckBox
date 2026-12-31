package app.deckbox.common.screens

import app.deckbox.core.model.BoosterPack
import app.deckbox.core.model.SuperType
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
class BoosterPackPickerScreen : OverlayScreen<BoosterPackPickerScreen.Response>(
  name = "BoosterPackPicker()",
) {

  sealed interface Response {
    data class Pack(val boosterPack: BoosterPack) : Response
    data object NewPack : Response
  }
}

@Parcelize
data class BrowseScreen(
  val deckId: String? = null,
  val packId: String? = null,
  val superType: SuperType? = null,
) : BaseScreen(name = "Browse()") {
  override val arguments
    get() = mapOf(
      "deckId" to deckId,
      "packId" to packId,
      "superType" to superType,
    )

  @CommonIgnoredOnParcel
  override val presentation = Presentation(
    hideBottomNav = deckId != null || packId != null,
  )
}

@Parcelize
class SettingsScreen : BaseScreen(name = "Settings()")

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
