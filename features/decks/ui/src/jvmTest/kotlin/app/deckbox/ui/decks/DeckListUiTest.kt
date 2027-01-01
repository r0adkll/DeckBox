package app.deckbox.ui.decks

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckCard
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.FakeDeckCardConfigurator
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.sharing.api.DeckShareAction
import app.deckbox.sharing.test.FakeShareManager
import app.deckbox.ui.decks.builder.charmander
import app.deckbox.ui.decks.builder.contentsOf
import app.deckbox.ui.decks.builder.unnamed
import app.deckbox.ui.decks.list.Decks
import app.deckbox.ui.decks.list.DecksPresenter
import app.deckbox.ui.decks.picker.DeckPicker
import app.deckbox.ui.decks.picker.DeckPickerPresenter
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import com.slack.circuit.test.FakeNavigator
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking

/** The real presenters and their UI together. */
@OptIn(ExperimentalTestApi::class)
class DeckListUiTest {

  private val repository = FakeUserDeckRepository()
  private val configurator = FakeDeckCardConfigurator()
  private val shareManager = FakeShareManager()
  private val navigator = FakeNavigator(DecksScreen(Game.Pokemon))

  @Test
  fun aDeckShowsItsFormatInTheGamesWordsAndTheUsersOwnTags() = runComposeUiTest {
    repository.validations.value = legalEverywhere
    repository.decks.value = listOf(deckSummary("1", tags = setOf("Tournament")))
    setDecks(GameWithLegalities)

    onNodeWithText("Standard").assertExists()
    onNodeWithText("Tournament").assertExists()
  }

  @Test
  fun aPokemonDeckShowsNoFormatToday() = runComposeUiTest {
    repository.validations.value = legalEverywhere
    repository.decks.value = listOf(deckSummary("1", tags = setOf("Tournament")))
    setDecks(PokemonGameDefinition)

    onAllNodesWithText("Standard").assertCountEquals(0)
    onNodeWithText("Tournament").assertExists()
  }

  @Test
  fun onlyTheDecksOnScreenAreChecked() = runComposeUiTest {
    repository.validations.value = legalEverywhere
    repository.decks.value = List(50) { deckSummary("$it") }
    setDecks(GameWithLegalities)
    waitForIdle()

    assertThat(repository.checkedDecks).contains("0")
    assertThat(repository.checkedDecks.distinct().size).isLessThan(20)
    assertThat(repository.checkedDecks).doesNotContain("49")

    onNode(hasScrollToKeyAction()).performScrollToKey("49")
    waitForIdle()
    assertThat(repository.checkedDecks).contains("49")
    assertThat(repository.checkedDecks).doesNotContain("25")
  }

  /** An empty list welcomes the user, as if their decks were gone. */
  @Test
  fun decksThatFailToLoadSaySoAndCanBeRetried() = runComposeUiTest {
    var isBroken = true
    val broken = object : UserDeckRepository by repository {
      override fun observeDecks() = if (isBroken) flow { error("broken") } else repository.observeDecks()
    }
    repository.decks.value = listOf(deckSummary("1", name = "Charizard"))
    setDecks(PokemonGameDefinition, broken)

    onNodeWithText("Uh-oh! Unable to load your decks").assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    onNodeWithText("Welcome", substring = true, ignoreCase = true).assertDoesNotExist()
    val file = File("build/renders/decks-failed.png").apply { parentFile.mkdirs() }
    ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)

    isBroken = false
    onNodeWithText("Retry").performClick()
    waitForIdle()
    onNodeWithText("Charizard").assertExists()
    onNodeWithText("Retry").assertDoesNotExist()
  }

  /** An empty picker says that the user has no decks. */
  @Test
  fun thePickerSaysThatDecksFailedToLoadAndCanBeRetried() = runComposeUiTest {
    var isBroken = true
    val broken = object : UserDeckRepository by repository {
      override fun observeDecks() = if (isBroken) flow { error("broken") } else repository.observeDecks()
    }
    repository.decks.value = listOf(deckSummary("1", name = "Charizard"))
    val screen = DeckPickerScreen(Game.Pokemon)
    setContent { Themed { DeckPicker(DeckPickerPresenter(navigator, screen, broken).present()) } }

    onNodeWithText("Uh-oh! Unable to load your decks").assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    onNodeWithText("You don't have any decks", substring = true).assertDoesNotExist()
    val file = File("build/renders/deck-picker-failed.png").apply { parentFile.mkdirs() }
    ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)

    isBroken = false
    onNodeWithText("Retry").assertHasClickAction().performClick()
    waitForIdle()
    onNodeWithText("Charizard").assertExists()
  }

  @Test
  fun theButtonForANewDeckIsNamed() = runComposeUiTest {
    setDecks(PokemonGameDefinition)

    onNodeWithContentDescription("New deck").assertHasClickAction()
  }

  @Test
  fun aDeckIsExportedFromItsMenu() = runComposeUiTest {
    configurator.update(headerOnly)
    val summary = deckSummary("1", name = null)
    repository.decks.value = listOf(summary)
    repository.deck.value = summary.deck
    repository.contents.value = contentsOf(charmander.stack())
    setDecks(PokemonGameDefinition)

    onNodeWithText("A deck has no name").assertExists()
    onNode(isButtonInACard).performClick()
    onNodeWithText("Image").assertExists()
    onNodeWithText("Text").performClick()
    waitForIdle()

    assertThat(shareManager.shared).containsExactly(DeckShareAction(summary.deck, DeckShareAction.ExportType.Text))
  }

  @Test
  fun anEmptyDeckIsNotOfferedAsAnImage() = runComposeUiTest {
    configurator.update(headerOnly)
    repository.decks.value = listOf(deckSummary("1").copy(cardCount = 0))
    setDecks(PokemonGameDefinition)

    onNode(isButtonInACard).performClick()

    onNodeWithText("Text").assertExists()
    onAllNodesWithText("Image").assertCountEquals(0)
  }

  @Test
  fun aTextExportWithJapaneseCardsWarnsFirst() = runComposeUiTest {
    configurator.update(headerOnly)
    val summary = deckSummary("1")
    repository.decks.value = listOf(summary)
    repository.deck.value = summary.deck
    repository.contents.value = contentsOf(unnamed.stack())
    setDecks(PokemonGameDefinition)

    onNode(isButtonInACard).performClick()
    onNodeWithText("Text").performClick()
    waitForIdle()
    onNodeWithText("This deck has Japanese cards").assertExists()
    assertThat(shareManager.shared).isEmpty()

    onNodeWithText("Export").performClick()
    waitForIdle()
    onAllNodesWithText("This deck has Japanese cards").assertCountEquals(0)
    assertThat(shareManager.shared.size).isEqualTo(1)
  }

  @Test
  fun aDeckCardWithExportOptionsHasTheButton() = runComposeUiTest {
    setContent { Themed { DeckCard(DeckCardState(deckSummary("1")), headerOnly, onEvent = {}) } }

    onAllNodes(isButtonInACard).assertCountEquals(1)
  }

  @Test
  fun thePickerListsADeckWithoutANameAndReturnsIt() = runComposeUiTest {
    val screen = DeckPickerScreen(Game.Pokemon)
    repository.decks.value = listOf(deckSummary("1", name = "Charizard"), deckSummary("2", name = null))
    setContent { Themed { DeckPicker(DeckPickerPresenter(navigator, screen, repository).present()) } }

    onNodeWithText("Unnamed deck").performClick()

    val result = runBlocking { navigator.awaitNextScreen() }
    assertThat(result).isEqualTo(OverlayResultScreen(DeckPickerScreen.Response.Deck("2", null)))
  }

  private fun ComposeUiTest.setDecks(definition: GameDefinition, decks: UserDeckRepository = repository) {
    val presenter = DecksPresenter(
      navigator = navigator,
      screen = DecksScreen(Game.Pokemon),
      deckRepository = decks,
      games = GameDefinitions(mapOf(Game.Pokemon to definition)),
      deckCardConfigurator = configurator,
      settings = FakeDisplaySettings(),
      shareManager = shareManager,
    )
    setContent { Themed { Decks(presenter.present(), Modifier.requiredSize(400.dp, 800.dp)) } }
  }

  @Composable
  private fun Themed(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme(content = content)
    }
  }

  private companion object {
    val headerOnly = DeckCardConfig(listOf(DeckCardSlice.Header.Export))

    /** The card is a button itself. */
    val isButtonInACard = hasClickAction() and hasAnyAncestor(hasClickAction())

    val legalEverywhere = (PokemonGameDefinition.formats.map { it.id } + null).associateWith { Validation.Valid }
  }
}
