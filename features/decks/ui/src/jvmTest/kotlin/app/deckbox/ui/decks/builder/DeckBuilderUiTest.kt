package app.deckbox.ui.decks.builder

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.coroutines.testDispatcherProvider
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.ui.decks.GameWithLegalities
import app.deckbox.ui.decks.deckSummary
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher

/** The real presenter and its UI together, with Pokémon's own sections and wording. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeckBuilderUiTest {

  private val screen = DeckBuilderScreen("deck")
  private val navigator = FakeNavigator(screen)
  private val userCards = FakeUserCardRepository()
  private val repository = FakeUserDeckRepository().apply {
    deck.value = deckSummary("deck", name = null).deck
    contents.value = contentsOf()
    validations.value = mapOf(null to Validation.Valid)
  }

  @Test
  fun theTipOfAnEmptySectionOpensItsPicker() = runTallUiTest {
    setBuilder()

    onNodeWithText("Adding Trainer Cards").assertExists()
    onAllNodesWithText("OTHER").assertCountEquals(0)
    onNodeWithText("Search for Trainer cards").performClick()

    assertThat(runBlocking { navigator.awaitNextScreen() })
      .isEqualTo(BrowseScreen(Game.Pokemon, deckId = "deck", board = "main", pickerId = "trainer"))
  }

  @Test
  fun aSuggestionWithoutItsCardIsTextAlone() = runTallUiTest {
    repository.contents.value = contentsOf(charmander.stack(4))
    setBuilder()

    onNodeWithText("Add 14 Fire Energy").assertHasNoClickAction()
  }

  @Test
  fun aSuggestionWithItsCardAddsTheCopiesOnTap() = runTallUiTest {
    userCards.cards.value = listOf(fireEnergy)
    repository.contents.value = contentsOf(charmander.stack(4))
    setBuilder()

    onNodeWithText("Add 14 Fire Energy").performClick()
    waitForIdle()

    assertThat(repository.invocations)
      .containsExactly(Invocation.AddCards("deck", listOf(fireEnergy.stack(14)), "main"))
  }

  @Test
  fun aCardWithoutAKnownKindIsUnderOther() = runTallUiTest {
    repository.contents.value = contentsOf(abra.copy(attributes = CardAttributes.Unreadable).stack(1))
    setBuilder()

    onNodeWithText("OTHER").assertExists()
    onNodeWithContentDescription("Abra").assertExists()
  }

  @Test
  fun copiesAreAddedAndRemovedWhileEditing() = runTallUiTest {
    repository.contents.value = contentsOf(abra.stack(2))
    setBuilder()

    onNodeWithContentDescription("Edit cards").performClick()
    onNodeWithContentDescription("Add a copy of Abra").performClick()
    onNodeWithContentDescription("Remove a copy of Abra").performClick()
    waitForIdle()

    assertThat(repository.invocations).containsExactly(
      Invocation.AddCards("deck", listOf(abra.stack(1)), "main"),
      Invocation.RemoveCopies("deck", abra.key, count = 1, board = "main"),
    )
  }

  @Test
  fun theNameIsStoredAsItIsTypedAndNotWhenOnlyTheCursorMoves() = runTallUiTest {
    setBuilder()
    val draft = repository.deck.value

    onNodeWithText("Name").performTextInputSelection(TextRange.Zero)
    waitForIdle()
    assertThat(repository.deck.value).isEqualTo(draft)

    onNodeWithText("Name").performTextInput("Charizard")
    waitForIdle()
    assertThat(repository.deck.value?.name).isEqualTo("Charizard")

    onNodeWithText("Name").performTextClearance()
    waitForIdle()
    assertThat(repository.deck.value?.name).isNull()
  }

  @Test
  fun theHeaderNamesTheFormatOnlyWithLegalityData() {
    repository.validations.value =
      (PokemonGameDefinition.formats.map { it.id } + null).associateWith { Validation.Valid }

    runTallUiTest {
      setBuilder(GameWithLegalities)
      onNodeWithText("STANDARD").assertExists()
    }
    runTallUiTest {
      setBuilder(PokemonGameDefinition)
      onAllNodesWithText("STANDARD").assertCountEquals(0)
    }
  }

  @Test
  fun aDeckThatIsNotThereOffersNothingToAdd() = runTallUiTest {
    repository.deck.value = null
    repository.contents.value = null
    repository.validations.value = emptyMap()
    setBuilder()

    onAllNodesWithText("Add cards").assertCountEquals(0)
    onAllNodesWithContentDescription("Add a booster pack").assertCountEquals(0)
    onNodeWithContentDescription("Back").assertExists()
  }

  /** Tall enough for every section and tip. */
  private fun runTallUiTest(block: ComposeUiTest.() -> Unit) =
    runDesktopComposeUiTest(width = 400, height = 2000) { block() }

  private fun ComposeUiTest.setBuilder(definition: GameDefinition = PokemonGameDefinition) {
    val presenter = DeckBuilderPresenter(
      navigator = navigator,
      screen = screen,
      deckRepository = repository,
      boosterPackRepository = FakeUserBoosterPackRepository(),
      catalogCardRepository = FakeCatalogCardRepository(),
      userCardRepository = userCards,
      games = GameDefinitions(mapOf(Game.Pokemon to definition)),
      dispatcherProvider = testDispatcherProvider(UnconfinedTestDispatcher()),
    )
    setContent {
      CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
        DeckBoxTheme {
          ContentWithOverlays {
            DeckBuilder(presenter.present())
          }
        }
      }
    }
    waitForIdle()
  }
}
