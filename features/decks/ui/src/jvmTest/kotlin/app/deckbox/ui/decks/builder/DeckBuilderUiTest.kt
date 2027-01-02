package app.deckbox.ui.decks.builder

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextRange
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.coroutines.testDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.decks.Deck
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.api.validate
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.decks.GameWithLegalities
import app.deckbox.ui.decks.deckSummary
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
  fun aDeckThatFailsToLoadSaysSoAndCanBeRetried() = runComposeUiTest {
    var isBroken = true
    val flaky = object : UserDeckRepository by repository {
      override fun observeDeck(deckId: String): Flow<Deck?> =
        if (isBroken) flow { error("broken") } else repository.observeDeck(deckId)
    }
    setBuilder(decks = flaky)

    onNodeWithText("Uh-oh! Unable to load your deck").assertIsDisplayed()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    val file = File("build/renders/deck-builder-failed.png").apply { parentFile.mkdirs() }
    ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)

    isBroken = false
    onNodeWithText("Retry").assertHasClickAction().performClick()
    waitForIdle()

    onNodeWithContentDescription("Add cards").assertIsDisplayed()
    onNodeWithText("Retry").assertDoesNotExist()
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

  /** "Only show cards in collection" was one, and did nothing. */
  @Test
  fun theSheetHasNoSwitch() = runTallUiTest {
    setDeck(abra.stack(4))
    setBuilder()

    onNodeWithText("Description").assertExists()
    onAllNodes(isToggleable()).assertCountEquals(0)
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
  fun aValidDeckSaysThatOnlyItsConstructionWasChecked() = runTallUiTest {
    setDeck(abra.stack(4), fireEnergy.stack(56))
    setBuilder()

    onNodeWithContentDescription("Add cards").assertExists()
    onNodeWithText("No problems found · 60 of 60").assertExists()
    onNodeWithText("Construction rules only. Tap for details.").performClick()
    onNodeWithText("Deck check").assertExists()
    onNodeWithText("Construction rules only. Not a legality check.").assertExists()
    onNodeWithText("No problems found").assertExists()
  }

  @Test
  fun copiesInTwoLanguagesCountTogether() = runTallUiTest {
    setDeck(
      abra.stack(3),
      builderCard("sv3_ja-80", "ケーシィ", type = "Psychic", language = "ja").copy(nameEn = "Abra").stack(2),
      fireEnergy.stack(55),
    )
    setBuilder()

    onNodeWithText("1 problem · 60 of 60").performClick()
    onNodeWithText("Too many copies of Abra").assertExists()
    onNodeWithText("5 copies; the limit is 4. English and Japanese prints of the same card count together.")
      .assertExists()
  }

  @Test
  fun onlyTheJapaneseCardsOfAMixedDeckHaveABadge() = runTallUiTest {
    setDeck(
      abra.stack(2),
      builderCard("sv3_ja-80", "ケーシィ", type = "Psychic", language = "ja").copy(nameEn = "Abra").stack(2),
    )
    setBuilder()

    onNodeWithText("ケーシィ, Abra, Japanese").assertExists()
    onNodeWithContentDescription("Abra").assertTextEquals("2")
    onAllNodesWithText("Japanese", substring = true).assertCountEquals(1)
  }

  @Test
  fun aCardWithoutAnEnglishNameIsListedAndMarkedAsNotChecked() = runTallUiTest {
    setDeck(abra.stack(4), unnamed.stack(4), fireEnergy.stack(52))
    setBuilder()

    onNodeWithText("Not checked").assertExists()
    // The header
    onNodeWithContentDescription("Not checked").assertExists()
    onAllNodesWithContentDescription("Has problems").assertCountEquals(0)
    onAllNodesWithText("No problems", substring = true).assertCountEquals(0)
    onNodeWithText("1 card not checked · 60 of 60").performClick()

    onNodeWithText("COULD NOT BE CHECKED").assertExists()
    onNodeWithText("No English name from Scrydex").assertExists()
    onNodeWithText("The copy limit could not be checked for this card.", substring = true).assertExists()
    onAllNodesWithText("PROBLEMS").assertCountEquals(0)
    onAllNodesWithText("No problems", substring = true).assertCountEquals(0)

    // The tile, and the name beside it
    onAllNodesWithText("ミュウex").assertCountEquals(2)
    onNode(hasText("ミュウex") and hasClickAction()).performClick()
    waitForIdle()
    assertThat(runBlocking { navigator.awaitNextScreen() })
      .isEqualTo(CardDetailPagerScreen(PagedCards.AsDeck(CardDetailScreen(unnamed, deckId = "deck"), "deck")))
    onAllNodesWithText("Deck check").assertCountEquals(0)
  }

  @Test
  fun sharedAndGameIssuesAreWorded() = runTallUiTest {
    setDeck(potion.stack(1))
    setBuilder()

    onNodeWithText("2 problems · 1 of 60").performClick()
    onNodeWithText("Too few cards").assertExists()
    onNodeWithText("1 card; the deck needs exactly 60.").assertExists()
    onNodeWithText("The deck has no Basic Pokémon").assertExists()
  }

  @Test
  fun theSummaryIsInViewWhenTheCheckArrivesLast() = runTallUiTest {
    repository.contents.value = contentsOf(abra.stack(4), fireEnergy.stack(56))
    repository.validations.value = emptyMap()
    setBuilder()
    onAllNodesWithText("Tap for details", substring = true).assertCountEquals(0)

    repository.validations.value = mapOf(null to Validation.Valid)
    waitForIdle()

    onNodeWithText("No problems found · 60 of 60").assertIsDisplayed()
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

  /** The deck with what Pokémon's own rules say about it. */
  private fun setDeck(vararg cards: Stacked<Card>) {
    val contents = contentsOf(*cards)
    repository.contents.value = contents
    repository.validations.value = mapOf(null to PokemonGameDefinition.validate(contents))
  }

  /** Tall enough for every section and tip. */
  private fun runTallUiTest(block: ComposeUiTest.() -> Unit) =
    runDesktopComposeUiTest(width = 400, height = 2000) { block() }

  private fun ComposeUiTest.setBuilder(
    definition: GameDefinition = PokemonGameDefinition,
    decks: UserDeckRepository = repository,
  ) {
    val presenter = DeckBuilderPresenter(
      navigator = navigator,
      screen = screen,
      deckRepository = decks,
      boosterPackRepository = FakeUserBoosterPackRepository(),
      catalogCardRepository = FakeCatalogCardRepository(),
      userCardRepository = userCards,
      games = GameDefinitions(mapOf(Game.Pokemon to definition)),
      dispatcherProvider = testDispatcherProvider(UnconfinedTestDispatcher()),
      valuePresenter = ValuePresenter(
        CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Backend, FakeFatherTime(), NoChargedFailures),
      ),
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
