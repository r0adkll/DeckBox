package app.deckbox.features.boosterpacks.ui

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository.Invocation
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilder
import app.deckbox.features.boosterpacks.ui.builder.BoosterPackBuilderPresenter
import app.deckbox.features.boosterpacks.ui.list.BoosterPack
import app.deckbox.features.boosterpacks.ui.list.BoosterPackPresenter
import app.deckbox.features.boosterpacks.ui.picker.BoosterPackPicker
import app.deckbox.features.boosterpacks.ui.picker.BoosterPackPickerPresenter
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** The real presenters and their UI together. */
@OptIn(ExperimentalTestApi::class)
class BoosterPackUiTest {

  private val repository = FakeUserBoosterPackRepository()
  private val navigator = FakeNavigator(BoosterPackScreen(Game.Pokemon))

  @Test
  fun theBuilderDrawsTheSectionsWithCardsAndNoTips() = runComposeUiTest {
    repository.boosterPack.value = boosterPack("1", "Starters")
    repository.cards.value = listOf(card("sv3-26", "Charmander").stack(2), card("sv3-190", "Potion", "Trainer").stack())
    setBuilder()

    onNodeWithText("POKÉMON").assertIsDisplayed()
    onNodeWithText("TRAINER").assertIsDisplayed()
    onNodeWithContentDescription("Potion").assertIsDisplayed()
    onNodeWithText("ENERGY").assertDoesNotExist()
    onNodeWithText("OTHER").assertDoesNotExist()
  }

  @Test
  fun anEmptyPackShowsNoSectionsAndCanBeNamed() = runComposeUiTest {
    repository.boosterPack.value = boosterPack("1", name = null)
    setBuilder()

    onNodeWithText("POKÉMON").assertDoesNotExist()
    onNodeWithContentDescription("Add cards").assertHasClickAction()
    onNodeWithText("Enter pack name").performClick()
    onNodeWithText("Name").performTextInput("Starters")
    waitForIdle()

    assertThat(repository.invocations).contains(Invocation.Rename("1", "Starters"))
  }

  @Test
  fun aPackThatDoesNotExistOffersNothingToAdd() = runComposeUiTest {
    setBuilder()

    onNodeWithContentDescription("Back").assertIsDisplayed()
    onNodeWithContentDescription("Add cards").assertDoesNotExist()
  }

  @Test
  fun aJapaneseCardInAPackHasABadge() = runComposeUiTest {
    repository.boosterPack.value = boosterPack("1", "Starters")
    repository.cards.value = listOf(
      card("sv3-26", "Charmander").stack(),
      testPokemonCard("sv3_ja-11", "ヒトカゲ", language = "ja").copy(nameEn = "Charmander").stack(),
    )
    setBuilder()

    onNodeWithText("ヒトカゲ, Charmander, Japanese").assertExists()
    onNodeWithContentDescription("Charmander").assertTextEquals()
  }

  /** The states are tested with the deck builder, which shows the same summary. */
  @Test
  fun thePacksValueIsInTheSheet() = runComposeUiTest {
    repository.boosterPack.value = boosterPack("1", name = null)
    repository.cards.value = listOf(card("sv3-26", "Charmander").stack(4))
    repository.value.value = Valuation(
      subtotals = listOf(Subtotal(Money(450, "USD"), 3)),
      pricedCards = 3,
      unpricedCards = 1,
      notLoadedCards = 0,
      missingCards = 0,
      stalePrices = 0,
      oldestPriceAt = Instant.parse("2026-12-21T09:30:00Z"),
    )
    setBuilder()
    onNodeWithText("Enter pack name").performClick()

    onNodeWithText("Pack value").performScrollTo().assertIsDisplayed()
    onNodeWithText("$4.50").performScrollTo().assertIsDisplayed()
    onNodeWithText("1 of 4 cards has no price.").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun theListCallsItsPacksPacks() = runComposeUiTest {
    repository.boosterPacks.value = listOf(boosterPack("1", name = null).summary())
    setList()

    onNodeWithText("Unnamed pack").assertExists()
    onNodeWithContentDescription("Duplicate pack").assertExists()
    onNodeWithContentDescription("Delete pack").assertExists()
    onNodeWithContentDescription("New pack").assertHasClickAction()
  }

  @Test
  fun theListOffersNoLegalityOrder() = runComposeUiTest {
    repository.boosterPacks.value = listOf(boosterPack("1", "Starters").summary())
    setList()

    onNodeWithText("Starters").assertIsDisplayed()
    onNodeWithText("Last updated").performClick()
    onNodeWithText("Alphabetically").assertExists()
    onNodeWithText("Legality").assertDoesNotExist()
  }

  @Test
  fun thePickerListsAPackWithoutANameAndReturnsIt() = runComposeUiTest {
    val screen = BoosterPackPickerScreen(Game.Pokemon)
    repository.boosterPacks.value = listOf(boosterPack("1").summary(), boosterPack("2", name = null).summary())
    setContent { Themed { BoosterPackPicker(BoosterPackPickerPresenter(navigator, screen, repository).present()) } }

    onNodeWithText("Unnamed pack").performClick()

    val result = runBlocking { navigator.awaitNextScreen() }
    assertThat(result).isEqualTo(OverlayResultScreen(BoosterPackPickerScreen.Response.Pack("2", null)))
  }

  private fun ComposeUiTest.setList() {
    val presenter = BoosterPackPresenter(
      navigator,
      BoosterPackScreen(Game.Pokemon),
      repository,
      FakeUserDeckRepository(),
      FakeDisplaySettings(),
    )
    setContent { Themed { BoosterPack(presenter.present()) } }
  }

  private fun ComposeUiTest.setBuilder() {
    val main = Dispatchers.Unconfined
    val presenter = BoosterPackBuilderPresenter(
      navigator = navigator,
      screen = BoosterPackBuilderScreen("1"),
      repository = repository,
      deckRepository = FakeUserDeckRepository(),
      games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      dispatcherProvider = DispatcherProvider(main, main, main, main, main),
      valuePresenter = ValuePresenter(CatalogMode.Backend, FakeScrydexCredentialStore(), FakeDirectModeUsage()),
    )
    setContent { Themed { BoosterPackBuilder(presenter.present()) } }
  }

  @Composable
  private fun Themed(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme {
        Surface(Modifier.requiredSize(400.dp, 800.dp)) { ContentWithOverlays { content() } }
      }
    }
  }
}
