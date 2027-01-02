package app.deckbox.features.boosterpacks.ui.builder

import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository.Invocation
import app.deckbox.features.boosterpacks.ui.boosterPack
import app.deckbox.features.boosterpacks.ui.card
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation as DeckWrite
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BoosterPackBuilderPresenterTest {

  private val screen = BoosterPackBuilderScreen("pack")
  private val navigator = FakeNavigator(screen)
  private val repository = FakeUserBoosterPackRepository()
  private val deckRepository = FakeUserDeckRepository()

  private val pack = boosterPack("pack")
  private val charmander = card("sv3-26", "Charmander")
  private val charmeleon = card("sv3-27", "Charmeleon", evolvesFrom = "Charmander")
  private val abra = card("sv3-80", "Abra")
  private val potion = card("sv3-190", "Potion", "Trainer")
  private val nestBall = card("sv3-191", "Nest Ball", "Trainer")
  private val fireEnergy = card("sve-2", "Basic Fire Energy", "Energy")
  private val unknown = card("sv3-999", "Mystery", supertype = null)

  private val mixedCards = listOf(
    fireEnergy.stack(3),
    potion.stack(2),
    abra.stack(1),
    charmeleon.stack(1),
    unknown.stack(1),
    nestBall.stack(1),
    charmander.stack(2),
  )

  @Test
  fun aPackThatDoesNotExistIsAnError() = testSettled { state ->
    assertThat(state.pack).isEqualTo(LoadState.Error)
  }

  @Test
  fun showsLoadingUntilThePackArrives() = runTest {
    presenter(repository).test {
      assertThat(awaitItem().pack).isEqualTo(LoadState.Loading)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun anEmptyPackHasNoItems() {
    repository.boosterPack.value = pack
    testSettled { state ->
      assertThat(state.pack.dataOrNull?.boosterPack).isEqualTo(pack)
      assertThat(state.pack.dataOrNull!!.sections.flatMap { it.items }).isEmpty()
    }
  }

  @Test
  fun aMixedPackIsArrangedAndCountedByItsGame() {
    repository.boosterPack.value = pack
    repository.cards.value = mixedCards
    testSettled { state ->
      val loaded = state.pack.dataOrNull!!

      assertThat(loaded.sections.associate { it.id to it.items }).isEqualTo(
        mapOf(
          "pokemon" to listOf(
            DeckItem.Group(listOf(listOf(charmander.stack(2)), listOf(charmeleon.stack(1)))),
            DeckItem.Single(abra.stack(1)),
          ),
          "trainer" to listOf(DeckItem.Single(nestBall.stack(1)), DeckItem.Single(potion.stack(2))),
          "energy" to listOf(DeckItem.Single(fireEnergy.stack(3))),
          "other" to listOf(DeckItem.Single(unknown.stack(1))),
        ),
      )
      assertThat(loaded.counters.map { it.count }).containsExactly(4, 3, 3, 1)

      val board = PokemonGameDefinition.boards.single()
      assertThat(loaded.sections).isEqualTo(PokemonGameDefinition.sections(board, mixedCards))
      assertThat(loaded.counters)
        .isEqualTo(PokemonGameDefinition.counters(DeckContents(Game.Pokemon, null, mapOf(board.id to mixedCards))))
    }
  }

  @Test
  fun followsThePackAndItsCards() = runTest {
    repository.boosterPack.value = pack
    presenter(repository).test {
      awaitSettledItem(this@runTest)

      repository.cards.value = listOf(potion.stack(2))
      val withCards = awaitSettledItem(this@runTest).pack.dataOrNull!!
      assertThat(withCards.sections.flatMap { it.items }).containsExactly(DeckItem.Single(potion.stack(2)))

      repository.boosterPack.value = pack.copy(name = "Starters")
      assertThat(awaitSettledItem(this@runTest).pack.dataOrNull?.boosterPack?.name).isEqualTo("Starters")
    }
  }

  @Test
  fun aLoadFailureIsShown() {
    repository.boosterPack.value = pack
    val withoutPack = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPack(id: String): Flow<BoosterPack?> = flow { error("failed to load") }
    }
    val withoutCards = object : UserBoosterPackRepository by repository {
      override fun observeCards(id: String): Flow<List<Stacked<Card>>> = flow { error("failed to load") }
    }
    testSettled(withoutPack) { assertThat(it.pack).isEqualTo(LoadState.Error) }
    testSettled(withoutCards) { assertThat(it.pack).isEqualTo(LoadState.Error) }
  }

  @Test
  fun retryLoadsThePackAgain() = runTest {
    repository.boosterPack.value = pack
    var isBroken = true
    val flaky = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPack(id: String): Flow<BoosterPack?> =
        if (isBroken) flow { error("broken") } else repository.observeBoosterPack(id)
    }

    presenter(flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.pack).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(BoosterPackBuilderUiEvent.RetryPack)

      assertThat(awaitSettledItem(this@runTest).pack.dataOrNull?.boosterPack).isEqualTo(pack)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun openingAPackAsksForNoPrices() {
    repository.boosterPack.value = pack
    repository.cards.value = mixedCards
    testSettled { assertThat(it.pack.dataOrNull).isNotNull() }

    assertThat(repository.priceRefreshes).isEmpty()
    assertThat(repository.invocations).isEmpty()
  }

  @Test
  fun navigateBackPops() = testEvent(BoosterPackBuilderUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun newDeckOpensADraftWithThePacksCards() = testEvent(BoosterPackBuilderUiEvent.NewDeck) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen(deckRepository.draftId))
    assertThat(deckRepository.invocations).containsExactly(
      DeckWrite.CreateDraft(Game.Pokemon),
      DeckWrite.AddBoosterPack(deckRepository.draftId, "pack", MAIN_BOARD),
    )
  }

  @Test
  fun addCardsBrowsesForTheBoosterPack() = testEvent(BoosterPackBuilderUiEvent.AddCards) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BrowseScreen(Game.Pokemon, packId = "pack"))
  }

  @Test
  fun clickingACardOpensItAmongTheCardsOfThePack() = testEvent(BoosterPackBuilderUiEvent.CardClick(potion)) {
    assertThat(navigator.awaitNextScreen())
      .isEqualTo(CardDetailPagerScreen(PagedCards.AsBoosterPack(CardDetailScreen(potion, packId = "pack"), "pack")))
  }

  @Test
  fun editsAreWrittenToThePack() {
    testWrite(BoosterPackBuilderUiEvent.EditName("New name"), Invocation.Rename("pack", "New name"))
    testWrite(BoosterPackBuilderUiEvent.IncrementCard(abra), Invocation.AddCards("pack", listOf(abra.stack())))
    testWrite(BoosterPackBuilderUiEvent.DecrementCard(abra.key), Invocation.RemoveCopies("pack", abra.key, 1))
  }

  @Test
  fun aRefusedWriteIsNotACrash() {
    val refusing = object : UserBoosterPackRepository by repository {
      override suspend fun rename(id: String, name: String): Boolean = error("refused")
    }
    testEvent(BoosterPackBuilderUiEvent.EditName("New name"), refusing) { navigator.expectNoGoToEvents() }
  }

  @Test
  fun addToDeckAddsTheBoosterPackToTheDeck() = testEvent(
    BoosterPackBuilderUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck")),
  ) {
    assertThat(deckRepository.invocations).containsExactly(DeckWrite.AddBoosterPack("deck", "pack", MAIN_BOARD))
    navigator.expectNoGoToEvents()
  }

  /** When it refreshes is tested in `ValuePresenterTest`. */
  @Test
  fun theValueIsThatOfThisPackAndItsButtonsRefreshIt() {
    repository.priceRefresh.value = PriceRefresh.Automatic
    repository.onRefreshPrices = { Result.failure(Exception("offline")) }
    testEvent(BoosterPackBuilderUiEvent.RetryValue) {
      assertThat(repository.priceRefreshes).containsExactly("pack", "pack")
    }
    testEvent(BoosterPackBuilderUiEvent.RefreshValue) {
      assertThat(repository.priceRefreshes).containsExactly("pack", "pack", "pack", "pack")
    }
  }

  @Test
  fun theCreditLimitOpensTheScrydexSettings() = testEvent(BoosterPackBuilderUiEvent.OpenDirectModeSettings) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
  }

  private fun TestScope.presenter(repository: UserBoosterPackRepository) = BoosterPackBuilderPresenter(
    navigator = navigator,
    screen = screen,
    repository = repository,
    deckRepository = deckRepository,
    games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    dispatcherProvider = asTestDispatcherProvider(),
    valuePresenter = ValuePresenter(
      CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Backend, FakeFatherTime(), NoChargedFailures),
    ),
  )

  private fun testSettled(
    repository: UserBoosterPackRepository = this.repository,
    assertions: (BoosterPackBuilderUiState) -> Unit,
  ) = runTest {
    presenter(repository).test { assertions(awaitSettledItem(this@runTest)) }
  }

  private fun testWrite(event: BoosterPackBuilderUiEvent, expected: Invocation) {
    repository.invocations.clear()
    testEvent(event) {
      assertThat(repository.invocations).containsExactly(expected)
      navigator.expectNoGoToEvents()
    }
  }

  /** Sends [event] once the pack with the mixed cards has loaded. */
  private fun testEvent(
    event: BoosterPackBuilderUiEvent,
    repository: UserBoosterPackRepository = this.repository,
    assertions: suspend () -> Unit,
  ) = runTest {
    this@BoosterPackBuilderPresenterTest.repository.boosterPack.value = pack
    this@BoosterPackBuilderPresenterTest.repository.cards.value = mixedCards
    presenter(repository).test {
      awaitSettledItem(this@runTest).eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }
}
