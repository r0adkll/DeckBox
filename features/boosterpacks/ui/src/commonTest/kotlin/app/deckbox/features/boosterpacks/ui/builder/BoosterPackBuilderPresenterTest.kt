package app.deckbox.features.boosterpacks.ui.builder

import app.deckbox.common.compose.widgets.builder.model.CardUiModel
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Evolution
import app.deckbox.core.model.SuperType
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository.Invocation
import app.deckbox.features.boosterpacks.test.testBoosterPack
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class BoosterPackBuilderPresenterTest {

  private val screen = BoosterPackBuilderScreen("pack")
  private val navigator = FakeNavigator(screen)
  private val repository = FakeBoosterPackRepository()
  private val cardRepository = FakeCardRepository()
  private val deckBuilderRepository = FakeDeckBuilderRepository()

  private val TestScope.presenter
    get() = BoosterPackBuilderPresenter(
      navigator = navigator,
      screen = screen,
      repository = repository,
      cardRepository = cardRepository,
      deckBuilderRepository = deckBuilderRepository,
      dispatcherProvider = asTestDispatcherProvider(),
    )

  private val boosterPack = testBoosterPack("pack")
  private val charmander = card("charmander", "Charmander", SuperType.POKEMON)
    .copy(evolvesTo = listOf("Charmeleon"))
  private val charmeleon = card("charmeleon", "Charmeleon", SuperType.POKEMON)
    .copy(evolvesFrom = "Charmander")
  private val abra = card("abra", "Abra", SuperType.POKEMON)
  private val zubat = card("zubat", "Zubat", SuperType.POKEMON)
  private val potion = card("potion", "Potion", SuperType.TRAINER)
  private val nestBall = card("nest-ball", "Nest Ball", SuperType.TRAINER)
  private val fireEnergy = card("fire-energy", "Basic Fire Energy", SuperType.ENERGY)

  @Test
  fun showsLoadingUntilDataArrives() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.session).isEqualTo(BoosterPackSession.Loading)
      assertThat(state.cards).isEqualTo(LoadState.Loading)
      assertThat(state.price).isEqualTo(LoadState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }

    assertThat(repository.observedIds).containsExactly("pack")
    assertThat(cardRepository.observedBoosterPackIds).containsExactly("pack")
  }

  @Test
  fun showsTheBoosterPackBeforeItsCardsLoad() = runTest {
    repository.boosterPack.value = Result.success(boosterPack)

    presenter.test {
      val state = awaitItemMatching(
        pending = { it.session == BoosterPackSession.Loading },
      ) { it.session == BoosterPackSession.Loaded(boosterPack) }

      assertThat(state.cards).isEqualTo(LoadState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsNothingForAnEmptyBoosterPack() = testLoadedCards(emptyList()) { state ->
    assertThat(state.cards.models()).isEqualTo(emptyList())
    assertThat(state.price.dataOrNull).isEqualTo(PackPriceState(tcgPlayer = null, cardMarket = null))
  }

  @Test
  fun groupsCardsBySuperTypeWithEvolutionLinesFirst() = testLoadedCards(
    listOf(
      fireEnergy.stack(1),
      zubat.stack(1),
      potion.stack(2),
      abra.stack(1),
      charmeleon.stack(1),
      nestBall.stack(1),
      charmander.stack(2),
    ),
  ) { state ->
    assertThat(state.cards.models()).isEqualTo(
      listOf(
        header(SuperType.POKEMON, 5),
        CardUiModel.EvolutionLine(Evolution.create(listOf(charmander.stack(2), charmeleon.stack(1))).single()),
        CardUiModel.Single(abra.stack(1)),
        CardUiModel.Single(zubat.stack(1)),
        // Unlike in the deck builder, these keep the repository's order
        header(SuperType.TRAINER, 3),
        CardUiModel.Single(potion.stack(2)),
        CardUiModel.Single(nestBall.stack(1)),
        header(SuperType.ENERGY, 1),
        CardUiModel.Single(fireEnergy.stack(1)),
      ),
    )
  }

  @Test
  fun sumsPricesAndShowsTheOldestUpdate() = testLoadedCards(
    listOf(
      abra.copy(
        tcgPlayer = tcgPlayer(market = 1.5, updatedAt = LocalDate(2024, 3, 2)),
        cardMarket = cardMarket(averageSellPrice = 0.5, updatedAt = LocalDate(2024, 4, 1)),
      ).stack(2),
      zubat.copy(
        tcgPlayer = tcgPlayer(market = 4.0, updatedAt = LocalDate(2024, 2, 1)),
        cardMarket = cardMarket(averageSellPrice = 2.0, updatedAt = LocalDate(2024, 5, 1)),
      ).stack(1),
      potion.stack(1),
    ),
  ) { state ->
    assertThat(state.price.dataOrNull).isEqualTo(
      PackPriceState(
        tcgPlayer = PackPrice(lastUpdated = "February 1, 2024", market = 7.0),
        cardMarket = PackPrice(lastUpdated = "April 1, 2024", market = 3.0),
      ),
    )
  }

  @Test
  fun currentBehaviour_cardsOfUnknownSuperTypeArePricedButNotListed() = testLoadedCards(
    listOf(
      card("unknown", "Unknown", SuperType.UNKNOWN)
        .copy(tcgPlayer = tcgPlayer(market = 2.0, updatedAt = LocalDate(2024, 3, 1)))
        .stack(1),
    ),
  ) { state ->
    assertThat(state.cards.models()).isEqualTo(emptyList())
    assertThat(state.price.dataOrNull?.tcgPlayer)
      .isEqualTo(PackPrice(lastUpdated = "March 1, 2024", market = 2.0))
  }

  @Test
  fun updatesWhenTheCardsChange() = runTest {
    cardRepository.boosterPackCards.value = Result.success(listOf(potion.stack(1)))

    presenter.test {
      val before = awaitItemMatching(pending = { it.isAnyLoading }) { !it.isAnyLoading }

      cardRepository.boosterPackCards.value = Result.success(listOf(potion.stack(2)))

      val after = awaitItemMatching(
        pending = { it.cards.models() == before.cards.models() },
      ) { it.cards.models() != before.cards.models() }
      assertThat(after.cards.models())
        .isEqualTo(listOf(header(SuperType.TRAINER, 2), CardUiModel.Single(potion.stack(2))))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_sessionFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().session).isEqualTo(BoosterPackSession.Loading)
      advanceUntilIdle()
      assertThat(repository.boosterPack.subscriptionCount.value).isEqualTo(1)

      repository.boosterPack.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun currentBehaviour_cardsFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().cards).isEqualTo(LoadState.Loading)
      advanceUntilIdle()
      assertThat(cardRepository.boosterPackCards.subscriptionCount.value).isEqualTo(1)

      cardRepository.boosterPackCards.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun navigateBackPops() = testEvent(BoosterPackBuilderUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun newDeckOpensANewDeckSession() {
    deckBuilderRepository.nextSessionId = "session"
    testEvent(BoosterPackBuilderUiEvent.NewDeck) {
      assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("session"))
      assertThat(deckBuilderRepository.invocations)
        .containsExactly(FakeDeckBuilderRepository.Invocation.CreateSession)
    }
  }

  @Test
  fun addCardsBrowsesForTheBoosterPack() = testEvent(BoosterPackBuilderUiEvent.AddCards(SuperType.TRAINER)) {
    assertThat(navigator.awaitNextScreen())
      .isEqualTo(BrowseScreen(Game.Pokemon, packId = "pack", pickerId = "trainer"))
  }

  @Test
  fun clickingACardOpensItInTheBoosterPackPager() = testEvent(BoosterPackBuilderUiEvent.CardClick(abra)) {
    val pagedCards = (navigator.awaitNextScreen() as CardDetailPagerScreen).pagedCards as PagedCards.AsBoosterPack
    assertThat(pagedCards.packId).isEqualTo("pack")
    assertThat(pagedCards.initialCard).isEqualTo(
      CardDetailScreen(
        key = CardKey.of(Game.Pokemon, "en", "abra"),
        cardName = "Abra",
        cardImageLarge = "abra-large",
        deckId = null,
        packId = "pack",
      ),
    )
  }

  @Test
  fun editNameUpdatesTheBoosterPack() = testMutation(
    BoosterPackBuilderUiEvent.EditName("New name"),
    Invocation.EditName("pack", "New name"),
  )

  @Test
  fun incrementCardUpdatesTheBoosterPack() = testMutation(
    BoosterPackBuilderUiEvent.IncrementCard("abra", amount = 2),
    Invocation.IncrementCard("pack", "abra", amount = 2),
  )

  @Test
  fun decrementCardUpdatesTheBoosterPack() = testMutation(
    BoosterPackBuilderUiEvent.DecrementCard("abra", amount = 2),
    Invocation.DecrementCard("pack", "abra", amount = 2),
  )

  @Test
  fun addToDeckAddsTheBoosterPackToTheDeck() = testEvent(
    BoosterPackBuilderUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck")),
  ) {
    assertThat(deckBuilderRepository.invocations).containsExactly(
      FakeDeckBuilderRepository.Invocation.AddBoosterPack(deckId = "deck", boosterPackId = "pack"),
    )
    navigator.expectNoGoToEvents()
  }

  /**
   * Presents [cards] and passes [assertions] the state in which everything derived from them loaded.
   */
  private fun testLoadedCards(
    cards: List<Stacked<Card>>,
    assertions: (BoosterPackBuilderUiState) -> Unit,
  ) = runTest {
    cardRepository.boosterPackCards.value = Result.success(cards)

    presenter.test {
      assertions(awaitItemMatching(pending = { it.isAnyLoading }) { !it.isAnyLoading })
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  private fun testMutation(
    event: BoosterPackBuilderUiEvent,
    expected: Invocation,
  ) = testEvent(event) {
    assertThat(repository.invocations).containsExactly(expected)
    navigator.expectNoGoToEvents()
  }

  private fun testEvent(
    event: BoosterPackBuilderUiEvent,
    assertions: suspend () -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private val BoosterPackBuilderUiState.isAnyLoading: Boolean
    get() = cards == LoadState.Loading || price == LoadState.Loading

  private fun card(id: String, name: String, superType: SuperType) =
    testCard(id, name = name).copy(supertype = superType)

  private fun tcgPlayer(market: Double?, updatedAt: LocalDate) = Card.TcgPlayer(
    url = "",
    updatedAt = updatedAt,
    prices = Card.TcgPlayer.Prices(
      normal = Card.TcgPlayer.Price(market = market),
      // Dearer than normal, so the lowest market price is the normal one
      holofoil = market?.let { Card.TcgPlayer.Price(market = it + 1) },
      reverseHolofoil = null,
      firstEditionHolofoil = null,
      firstEditionNormal = null,
    ),
  )

  private fun cardMarket(averageSellPrice: Double, updatedAt: LocalDate) = Card.CardMarket(
    url = "",
    updatedAt = updatedAt,
    prices = Card.CardMarket.Prices(averageSellPrice = averageSellPrice),
  )

  /**
   * Section headers hold a composable title lambda, so compare them by super type and count instead.
   */
  private fun LoadState<out List<CardUiModel>>.models(): List<Any>? = dataOrNull?.map { model ->
    if (model is CardUiModel.SectionHeader) header(model.superType, model.count) else model
  }

  private fun header(superType: SuperType, count: Int): Any = superType to count
}
