package app.deckbox.ui.decks.builder

import app.deckbox.common.compose.widgets.builder.model.CardUiModel
import app.deckbox.common.compose.widgets.builder.model.CardUiModel.Tip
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
import app.deckbox.core.model.BoosterPack
import app.deckbox.core.model.Card
import app.deckbox.core.model.Evolution
import app.deckbox.core.model.SuperType
import app.deckbox.core.model.Type
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.usecase.BasicEnergyUseCase
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.cards.test.usecase.FakeBasicEnergyUseCase
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.validation.DeckValidation
import app.deckbox.features.decks.api.validation.Validation
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository.Invocation
import app.deckbox.features.decks.test.testDeck
import app.deckbox.features.decks.test.validation.FakeDeckValidator
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DeckBuilderPresenterTest {

  private val screen = DeckBuilderScreen("deck")
  private val navigator = FakeNavigator(screen)
  private val repository = FakeDeckBuilderRepository()
  private val cardRepository = FakeCardRepository()
  private val deckValidator = FakeDeckValidator()
  private val basicEnergyUseCase = FakeBasicEnergyUseCase()

  private val TestScope.presenter
    get() = DeckBuilderPresenter(
      navigator = navigator,
      screen = screen,
      repository = repository,
      cardRepository = cardRepository,
      deckValidator = deckValidator,
      basicEnergyUseCase = basicEnergyUseCase,
      dispatcherProvider = asTestDispatcherProvider(),
    )

  private val deck = testDeck("deck")
  private val charmander = card("charmander", "Charmander", SuperType.POKEMON, types = listOf(Type.FIRE))
    .copy(evolvesTo = listOf("Charmeleon"))
  private val charmeleon = card("charmeleon", "Charmeleon", SuperType.POKEMON, types = listOf(Type.FIRE))
    .copy(evolvesFrom = "Charmander")
  private val abra = card("abra", "Abra", SuperType.POKEMON, types = listOf(Type.PSYCHIC))
  private val zubat = card("zubat", "Zubat", SuperType.POKEMON, types = listOf(Type.PSYCHIC))
  private val potion = card("potion", "Potion", SuperType.TRAINER)
  private val nestBall = card("nest-ball", "Nest Ball", SuperType.TRAINER)
  private val fireEnergy = card("fire-energy", "Basic Fire Energy", SuperType.ENERGY)
  private val psychicEnergy = card("psychic-energy", "Basic Psychic Energy", SuperType.ENERGY)

  @Test
  fun showsLoadingUntilDataArrives() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.session).isEqualTo(DeckSession.Loading)
      assertThat(state.cards).isEqualTo(LoadState.Loading)
      assertThat(state.validation).isEqualTo(LoadState.Loading)
      assertThat(state.price).isEqualTo(LoadState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }

    assertThat(repository.observedDeckIds).containsExactly("deck")
    assertThat(cardRepository.observedDeckIds).containsExactly("deck")
    assertThat(basicEnergyUseCase.requestedExpansionIds)
      .containsExactly(BasicEnergyUseCase.DefaultEnergyExpansionId)
  }

  @Test
  fun showsTheDeckBeforeItsCardsLoad() = runTest {
    repository.session.value = Result.success(deck)

    presenter.test {
      val state = awaitItemMatching(
        pending = { it.session == DeckSession.Loading },
      ) { it.session == DeckSession.Loaded(deck) }

      assertThat(state.cards).isEqualTo(LoadState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsTipsForAnEmptyDeck() = testLoadedCards(emptyList()) { state ->
    assertThat(state.cards.models()).isEqualTo(
      listOf(
        header(SuperType.POKEMON, 0),
        Tip.Pokemon,
        header(SuperType.TRAINER, 0),
        Tip.Trainer,
        header(SuperType.ENERGY, 0),
        Tip.Energy.Default,
      ),
    )
    assertThat(state.price.dataOrNull).isEqualTo(DeckPriceState(tcgPlayer = null, cardMarket = null))
  }

  @Test
  fun groupsCardsBySuperTypeWithEvolutionLinesFirst() = testLoadedCards(
    listOf(
      potion.stack(4),
      zubat.stack(1),
      fireEnergy.stack(8),
      abra.stack(3),
      charmeleon.stack(2),
      nestBall.stack(2),
      charmander.stack(4),
    ),
  ) { state ->
    assertThat(state.cards.models()).isEqualTo(
      listOf(
        header(SuperType.POKEMON, 10),
        CardUiModel.EvolutionLine(Evolution.create(listOf(charmander.stack(4), charmeleon.stack(2))).single()),
        CardUiModel.Single(abra.stack(3)),
        CardUiModel.Single(zubat.stack(1)),
        header(SuperType.TRAINER, 6),
        CardUiModel.Single(nestBall.stack(2)),
        CardUiModel.Single(potion.stack(4)),
        header(SuperType.ENERGY, 8),
        CardUiModel.Single(fireEnergy.stack(8)),
      ),
    )
  }

  @Test
  fun suggestsBasicEnergyForTheMostCommonType() {
    basicEnergyUseCase.result = Result.success(listOf(psychicEnergy, fireEnergy))
    testLoadedCards(listOf(charmander.stack(3), abra.stack(1), zubat.stack(1))) { state ->
      assertThat(state.cards.models()?.last())
        .isEqualTo(Tip.Energy.Suggested(fireEnergy.stack(Tip.Energy.DefaultEnergyAmount)))
    }
  }

  @Test
  fun suggestsOnlyAsMuchEnergyAsFitsInTheDeck() {
    basicEnergyUseCase.result = Result.success(listOf(fireEnergy))
    testLoadedCards(listOf(charmander.stack(4), potion.stack(51))) { state ->
      assertThat(state.cards.models()?.last()).isEqualTo(Tip.Energy.Suggested(fireEnergy.stack(5)))
    }
  }

  @Test
  fun suggestsNoEnergyForAFullDeck() {
    basicEnergyUseCase.result = Result.success(listOf(fireEnergy))
    testLoadedCards(listOf(charmander.stack(4), potion.stack(56))) { state ->
      assertThat(state.cards.models()?.last()).isEqualTo(Tip.Energy.Default)
    }
  }

  @Test
  fun showsTheDefaultEnergyTipWhenBasicEnergyFailsToLoad() {
    basicEnergyUseCase.result = Result.failure(BasicEnergyUseCase.Errors.NoEnergyCardsFound)
    testLoadedCards(listOf(charmander.stack(4))) { state ->
      assertThat(state.cards.models()?.last()).isEqualTo(Tip.Energy.Default)
    }
  }

  @Test
  fun validatesTheCards() {
    val validation = DeckValidation(
      isEmpty = false,
      ruleValidations = listOf(Validation.Invalid(rule = "size", reason = "too small")),
    )
    deckValidator.validation = validation
    testLoadedCards(listOf(abra.stack(2))) { state ->
      assertThat(state.validation.dataOrNull).isEqualTo(validation)
      assertThat(deckValidator.validatedCards).containsExactly(listOf(abra.stack(2)))
    }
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
      potion.stack(4),
    ),
  ) { state ->
    assertThat(state.price.dataOrNull).isEqualTo(
      DeckPriceState(
        tcgPlayer = DeckPrice(lastUpdated = "February 1, 2024", market = 7.0),
        cardMarket = DeckPrice(lastUpdated = "April 1, 2024", market = 3.0),
      ),
    )
  }

  @Test
  fun currentBehaviour_unpricedCardsStillAgeThePrice() = testLoadedCards(
    listOf(
      abra.copy(tcgPlayer = tcgPlayer(market = 1.0, updatedAt = LocalDate(2024, 3, 1))).stack(1),
      zubat.copy(tcgPlayer = tcgPlayer(market = null, updatedAt = LocalDate(2020, 1, 1))).stack(1),
    ),
  ) { state ->
    assertThat(state.price.dataOrNull?.tcgPlayer)
      .isEqualTo(DeckPrice(lastUpdated = "January 1, 2020", market = 1.0))
  }

  @Test
  fun updatesWhenTheCardsChange() = runTest {
    cardRepository.deckCards.value = Result.success(listOf(potion.stack(1)))

    presenter.test {
      val before = awaitItemMatching(pending = { it.isAnyLoading }) { !it.isAnyLoading }

      cardRepository.deckCards.value = Result.success(listOf(potion.stack(2)))

      val after = awaitItemMatching(
        pending = { it.cards.models() == before.cards.models() },
      ) { it.cards.models() != before.cards.models() }
      assertThat(after.cards.models()).isEqualTo(
        listOf(
          header(SuperType.POKEMON, 0),
          Tip.Pokemon,
          header(SuperType.TRAINER, 2),
          CardUiModel.Single(potion.stack(2)),
          header(SuperType.ENERGY, 0),
          Tip.Energy.Default,
        ),
      )
      advanceUntilIdle()
      assertThat(deckValidator.validatedCards)
        .containsExactly(listOf(potion.stack(1)), listOf(potion.stack(2)))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_sessionFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().session).isEqualTo(DeckSession.Loading)
      advanceUntilIdle()
      assertThat(repository.session.subscriptionCount.value).isEqualTo(1)

      repository.session.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun currentBehaviour_cardsFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().cards).isEqualTo(LoadState.Loading)
      advanceUntilIdle()
      assertThat(cardRepository.deckCards.subscriptionCount.value).isEqualTo(1)

      cardRepository.deckCards.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun navigateBackPops() = testEvent(DeckBuilderUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun addCardsBrowsesForTheDeck() = testEvent(DeckBuilderUiEvent.AddCards(SuperType.TRAINER)) {
    assertThat(navigator.awaitNextScreen())
      .isEqualTo(BrowseScreen(Game.Pokemon, deckId = "deck", superType = SuperType.TRAINER))
  }

  @Test
  fun clickingACardOpensItInTheDeckPager() = testEvent(DeckBuilderUiEvent.CardClick(abra)) {
    val pagedCards = (navigator.awaitNextScreen() as CardDetailPagerScreen).pagedCards as PagedCards.AsDeck
    assertThat(pagedCards.deckId).isEqualTo("deck")
    assertThat(pagedCards.initialCard).isEqualTo(
      CardDetailScreen(
        key = CardKey.of(Game.Pokemon, "en", "abra"),
        cardName = "Abra",
        cardImageLarge = "abra-large",
        deckId = "deck",
        packId = null,
      ),
    )
  }

  @Test
  fun currentBehaviour_newBoosterPackUsesARandomIdWithoutASession() = runTest {
    presenter.test {
      val state = awaitItem()
      state.eventSink(DeckBuilderUiEvent.NewBoosterPack)
      val first = navigator.awaitNextScreen()
      state.eventSink(DeckBuilderUiEvent.NewBoosterPack)
      val second = navigator.awaitNextScreen()

      assertThat(first).isInstanceOf<BoosterPackBuilderScreen>()
      assertThat(second).isInstanceOf<BoosterPackBuilderScreen>()
      assertThat(second).isNotEqualTo(first)
      assertThat(repository.invocations).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun editNameUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.EditName("New name"),
    Invocation.EditName("deck", "New name"),
  )

  @Test
  fun editDescriptionUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.EditDescription("New description"),
    Invocation.EditDescription("deck", "New description"),
  )

  @Test
  fun addTagUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.AddTag("tag"),
    Invocation.AddTag("deck", "tag"),
  )

  @Test
  fun removeTagUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.RemoveTag("tag"),
    Invocation.RemoveTag("deck", "tag"),
  )

  @Test
  fun incrementCardUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.IncrementCard("abra", amount = 2),
    Invocation.IncrementCard("deck", "abra", amount = 2),
  )

  @Test
  fun decrementCardUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.DecrementCard("abra", amount = 2),
    Invocation.DecrementCard("deck", "abra", amount = 2),
  )

  @Test
  fun removeCardUpdatesTheDeck() = testMutation(
    DeckBuilderUiEvent.RemoveCard("abra"),
    Invocation.RemoveCard("deck", "abra"),
  )

  @Test
  fun addBoosterPackUpdatesTheDeck() {
    val timestamp = LocalDateTime(2024, 1, 1, 0, 0)
    testMutation(
      DeckBuilderUiEvent.AddBoosterPack(BoosterPack(id = "pack", createdAt = timestamp, updatedAt = timestamp)),
      Invocation.AddBoosterPack("deck", "pack"),
    )
  }

  /**
   * Presents [cards] and passes [assertions] the state in which everything derived from them loaded.
   */
  private fun testLoadedCards(
    cards: List<Stacked<Card>>,
    assertions: (DeckBuilderUiState) -> Unit,
  ) = runTest {
    cardRepository.deckCards.value = Result.success(cards)

    presenter.test {
      val loaded = awaitItemMatching(pending = { it.isAnyLoading }) { !it.isAnyLoading }
      // The basic energy cards can arrive after the deck's cards, which updates the energy tip
      assertions(cancelAndConsumeSettledItems(this@runTest).lastOrNull() ?: loaded)
    }
  }

  private fun testMutation(event: DeckBuilderUiEvent, expected: Invocation) = testEvent(event) {
    assertThat(repository.invocations).containsExactly(expected)
    navigator.expectNoGoToEvents()
  }

  private fun testEvent(
    event: DeckBuilderUiEvent,
    assertions: suspend TestScope.() -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private val DeckBuilderUiState.isAnyLoading: Boolean
    get() = cards == LoadState.Loading || validation == LoadState.Loading || price == LoadState.Loading

  private fun card(id: String, name: String, superType: SuperType, types: List<Type>? = null) =
    testCard(id, name = name).copy(supertype = superType, types = types)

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
