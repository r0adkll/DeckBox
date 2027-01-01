package app.deckbox.features.cards.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Stat
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.overlay.ContentWithOverlays
import com.slack.circuit.test.FakeNavigator
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** The screen with its presenter, over fake repositories and with Pokémon as its game. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class CardDetailTest {

  private val charizard = testPokemonCard("base1-4", "Charizard", variants = listOf("holofoil", "newFinish")).run {
    copy(
      printedNumber = "4/102",
      rarity = "Rare Holo",
      attributes = (attributes as CardAttributes.Pokemon).copy(hp = Stat("120", 120)),
    )
  }
  private val similar = testPokemonCard("sv3-125", "Charizard ex")

  private val navigator = FakeNavigator(CardDetailScreen(charizard))
  private val catalog = FakeCatalogCardRepository()

  @BeforeTest
  fun setUp() {
    // Paging uses it, and a desktop test has none
    Dispatchers.setMain(UnconfinedTestDispatcher())
  }

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun showsTheCardWithTheAttributesOfItsGame() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    setScreen()

    waitUntilExactlyOneExists(hasText("HP 120"))
    onNodeWithText("4/102").assertExists()
    onNodeWithText("Rare Holo").assertExists()
    onNodeWithText("Evolves to").assertDoesNotExist()
  }

  @Test
  fun offersTheVariantsOfTheCardByTheirLabels() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    setScreen()

    waitUntilExactlyOneExists(hasText("HP 120"))
    onNodeWithText("in Collection", useUnmergedTree = true).performScrollTo().performClick()

    waitUntilExactlyOneExists(hasText("Holofoil"))
    onNodeWithText("New Finish").assertExists()
  }

  @Test
  fun aRelatedRowLeavesOutTheCardAndOpensAnother() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    catalog.listedCards.value = listOf(charizard, similar)
    setScreen()

    waitUntilExactlyOneExists(hasContentDescription("Charizard ex"))
    onNodeWithText("Similar cards").assertExists()
    // Only the large image at the top, which cannot be clicked
    onNodeWithContentDescription("Charizard").assertExists()
    onNodeWithContentDescription("Charizard ex").performScrollTo().assertHasClickAction().performClick()

    assertThat(navigator.awaitNextScreen()).isEqualTo(CardDetailScreen(similar))
  }

  @Test
  fun aRelatedRowWithoutCardsSaysSo() {
    val states = mapOf(
      PagingLoadState.NotLoading(endOfPaginationReached = true) to "No cards found",
      PagingLoadState.Error(IllegalStateException("offline")) to "Uh-oh! Unable to load these cards",
    )
    states.forEach { (refresh, text) ->
      runComposeUiTest {
        val idle = PagingLoadState.NotLoading(endOfPaginationReached = true)
        val pages = object : CatalogCardRepository by catalog {
          override fun pageCards(listing: CardListing): Flow<PagingData<Card>> =
            flowOf(PagingData.empty(LoadStates(refresh, idle, idle)))
        }
        catalog.card.value = Result.success(charizard.stored())
        setScreen(pages)

        waitUntilExactlyOneExists(hasText(text))
      }
    }
  }

  @Test
  fun inDirectModeARowShowsItsStoredCards() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    catalog.storedListedCards.value = listOf(charizard, similar)
    setScreen(mode = CatalogMode.Direct)

    waitUntilExactlyOneExists(hasContentDescription("Charizard ex"))
    onNodeWithText("Similar cards").assertExists()
  }

  @Test
  fun inDirectModeAStoredSearchWithoutCardsSaysSo() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    catalog.storedListedCards.value = listOf(charizard)
    setScreen(mode = CatalogMode.Direct)

    waitUntilExactlyOneExists(hasText("No cards found"))
  }

  @Test
  fun inDirectModeARowThatIsNotStoredIsLeftOut() = runComposeUiTest {
    catalog.card.value = Result.success(charizard.stored())
    setScreen(mode = CatalogMode.Direct)

    waitUntilExactlyOneExists(hasText("HP 120"))
    onNodeWithText("Similar cards").assertDoesNotExist()
  }

  @Test
  fun aCardThatFailsToLoadSaysSoAndKeepsItsName() = runComposeUiTest {
    catalog.card.value = Result.failure(IllegalStateException("offline"))
    setScreen()

    waitUntilExactlyOneExists(hasText("Uh-oh! Unable to load this card"))
    onNodeWithText("Charizard").assertExists()
    assertThat(onAllNodesWithText("Similar cards").fetchSemanticsNodes().size).isEqualTo(0)
  }

  private fun Card.stored() = StoredCard(this, Freshness(Instant.fromEpochSeconds(0), 1.days), prices = null)

  private fun ComposeUiTest.setScreen(
    catalog: CatalogCardRepository = this@CardDetailTest.catalog,
    mode: CatalogMode = CatalogMode.Backend,
  ) {
    val presenter = CardDetailPresenter(
      navigator = navigator,
      screen = CardDetailScreen(charizard),
      catalogCardRepository = catalog,
      userCardRepository = FakeUserCardRepository(),
      favoriteRepository = FakeFavoriteRepository(),
      deckRepository = FakeUserDeckRepository(),
      boosterPackRepository = FakeUserBoosterPackRepository(),
      collectionRepository = FakeUserCollectionRepository(),
      gameDefinitions = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      gameSettings = FakeGameSettings(),
      catalogMode = mode,
    )
    setContent {
      CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
        DeckBoxTheme(useDarkColors = false) {
          Surface(Modifier.size(400.dp, 800.dp)) {
            ContentWithOverlays { CardDetail(presenter.present()) }
          }
        }
      }
    }
  }
}
