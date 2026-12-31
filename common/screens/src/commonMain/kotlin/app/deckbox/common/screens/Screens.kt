package app.deckbox.common.screens

import app.deckbox.core.model.BoosterPack
import app.deckbox.core.model.Card
import app.deckbox.core.model.Deck as DeckModel
import app.deckbox.core.model.ExpansionId
import app.deckbox.core.model.SuperType
import app.deckbox.core.parcelize.Parcelize
import com.slack.circuit.runtime.screen.ParcelableScreen

/**
 * This is a dummy screen to fill a blank detail side content since the backstack/navigator requires a
 * non-empty state to be initialized. This will just render a blank screen but will be used to automatically
 * show/hide the side detail content pain
 */
@Parcelize
class RootScreen : DeckBoxScreen(name = "Root")

@Parcelize
class DecksScreen : DeckBoxScreen(name = "Decks()")

@Parcelize
class DeckPickerScreen : OverlayDeckBoxScreen<DeckPickerScreen.Response>(name = "DeckPicker()") {

  sealed interface Response {
    data class Deck(val deck: DeckModel) : Response
    data object NewDeck : Response
  }
}

@Parcelize
data class DeckBuilderScreen(
  val id: String,
) : DeckBoxScreen(name = "DeckBuilder()") {
  override val arguments get() = mapOf("id" to id)

  @CommonIgnoredOnParcel
  override val presentation = Presentation(hideBottomNav = true)
}

@Parcelize
class BoosterPackScreen : DeckBoxScreen(name = "BoosterPack()")

@Parcelize
data class BoosterPackBuilderScreen(
  val id: String,
) : DeckBoxScreen(name = "BoosterPackBuilder()") {
  override val arguments get() = mapOf("id" to id)

  @CommonIgnoredOnParcel
  override val presentation = Presentation(hideBottomNav = true)
}

@Parcelize
class BoosterPackPickerScreen : OverlayDeckBoxScreen<BoosterPackPickerScreen.Response>(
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
) : DeckBoxScreen(name = "Browse()") {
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
class ExpansionsScreen : DeckBoxScreen(name = "Expansions()")

@Parcelize
class ExpansionDetailScreen(
  val expansionId: String,
) : DeckBoxScreen(name = "ExpansionDetail()") {
  override val arguments get() = mapOf("expansionId" to expansionId)

  /*
   * This should push this screen during navigation into a sidePanel
   * content navigator so it can be displayed side-by-side to the screen
   * that pushed this one
   */
  @CommonIgnoredOnParcel
  override val presentation = Presentation(isDetailScreen = true)
}

@Parcelize
class CardCollectionEditorScreen(
  val cardId: String,
  val cardName: String,
  val cardImageLarge: String,
) : OverlayDeckBoxScreen<Unit>(name = "CardCollectionEditor()") {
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

@Parcelize
class CardDetailScreen(
  val cardId: String,
  val cardName: String,
  val cardImageLarge: String? = null,
  val deckId: String? = null,
  val packId: String? = null,
) : DeckBoxScreen(name = "CardDetail()") {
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

@Parcelize
class CardDetailPagerScreen(
  val pagedCards: PagedCards,
) : DeckBoxScreen(name = "CardDetailPager()") {

  @Parcelize
  sealed class PagedCards : CommonParcelable {
    data class AsList(
      val initialCard: CardDetailScreen,
      val cards: List<CardDetailScreen>,
    ) : PagedCards()

    data class AsDeck(
      val initialCard: CardDetailScreen,
      val deckId: String,
    ) : PagedCards()

    data class AsBoosterPack(
      val initialCard: CardDetailScreen,
      val packId: String,
    ) : PagedCards()

    data class AsExpansion(
      val initialCard: CardDetailScreen,
      val expansionId: ExpansionId,
    ) : PagedCards()
  }

  override val arguments: Map<String, *>
    get() = mapOf(
      "pagedCards" to pagedCards,
    )

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation.Fullscreen
}

sealed class ImportScreen(name: String) : DeckBoxScreen(name)

@Parcelize
class DeckTextImporterScreen : ImportScreen(name = "DeckTextImporter()") {

  @CommonIgnoredOnParcel
  override val presentation: Presentation = Presentation(hideBottomNav = true)
}

@Parcelize
class SettingsScreen : DeckBoxScreen(name = "Settings()")

//region Utility Screens

@Parcelize
data class UrlScreen(val url: String) : DeckBoxScreen(name = "UrlScreen()") {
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

abstract class OverlayDeckBoxScreen<ResponseT>(name: String) : DeckBoxScreen(name)

abstract class DeckBoxScreen(val name: String) : ParcelableScreen {
  open val arguments: Map<String, *>? = null
  open val presentation: Presentation = Presentation()
}

data class Presentation(
  val hideBottomNav: Boolean = false,
  val isDetailScreen: Boolean = false,
) {
  companion object {
    val Fullscreen: Presentation get() = Presentation(hideBottomNav = true)
  }
}
