package app.deckbox.ui.decks

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.core.games.Game
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckCard
import app.deckbox.features.decks.api.ui.DeckCardState
import app.deckbox.features.decks.test.FakeDeckCardConfigurator
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.ui.decks.list.Decks
import app.deckbox.ui.decks.list.DecksPresenter
import app.deckbox.ui.decks.picker.DeckPicker
import app.deckbox.ui.decks.picker.DeckPickerPresenter
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isLessThan
import com.slack.circuit.test.FakeNavigator
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

/** The real presenters and their UI together. */
@OptIn(ExperimentalTestApi::class)
class DeckListUiTest {

  private val repository = FakeUserDeckRepository()
  private val configurator = FakeDeckCardConfigurator()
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

  @Test
  fun theButtonForANewDeckIsNamed() = runComposeUiTest {
    setDecks(PokemonGameDefinition)

    onNodeWithContentDescription("New deck").assertHasClickAction()
  }

  @Test
  fun aDeckHasNoExportUntilItCanBeExported() = runComposeUiTest {
    configurator.update(headerOnly)
    repository.decks.value = listOf(deckSummary("1", name = null))
    setDecks(PokemonGameDefinition)

    onNodeWithText("A deck has no name").assertExists()
    onAllNodes(isButtonInACard).assertCountEquals(0)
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

  private fun ComposeUiTest.setDecks(definition: GameDefinition) {
    val presenter = DecksPresenter(
      navigator = navigator,
      screen = DecksScreen(Game.Pokemon),
      deckRepository = repository,
      games = GameDefinitions(mapOf(Game.Pokemon to definition)),
      deckCardConfigurator = configurator,
      settings = FakeDisplaySettings(),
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
