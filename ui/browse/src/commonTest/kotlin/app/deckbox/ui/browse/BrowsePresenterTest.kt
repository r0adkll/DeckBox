package app.deckbox.ui.browse

import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.core.model.SearchFilter
import app.deckbox.core.model.SuperType
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.expansions.test.FakeExpansionsRepository
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.cards.test.FakeRarityStore
import app.deckbox.features.cards.test.FakeSubtypeStore
import app.deckbox.features.cards.test.paging.FakeCardPagingSourceFactory
import app.deckbox.features.cards.test.paging.FakeCardRemoteMediatorFactory
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.ui.filter.BrowseFilterPresenter
import app.deckbox.ui.filter.FilterUiEvent
import app.deckbox.ui.filter.spec.Attribute
import app.deckbox.ui.filter.spec.AttributeFilterAction
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BrowsePresenterTest {

  private val navigator = FakeNavigator(BrowseScreen(Game.Pokemon))
  private val cardRepository = FakeCardRepository()
  private val pagingSourceFactory = FakeCardPagingSourceFactory()
  private val remoteMediatorFactory = FakeCardRemoteMediatorFactory()
  private val deckBuilderRepository = FakeDeckBuilderRepository()
  private val boosterPackRepository = FakeBoosterPackRepository()
  private val expansionsRepository = FakeExpansionsRepository()
  private val rarityStore = FakeRarityStore(listOf("Common", "Rare Holo"))
  private val subtypeStore = FakeSubtypeStore(listOf("Basic", "Stage 1"))
  private val settings = FakeDisplaySettings()

  private fun presenter(screen: BrowseScreen = BrowseScreen(Game.Pokemon)) = BrowsePresenter(
    navigator = navigator,
    screen = screen,
    cardRepository = cardRepository,
    cardPagingSourceFactory = pagingSourceFactory,
    cardRemoteMediatorFactory = remoteMediatorFactory,
    deckBuilderRepository = deckBuilderRepository,
    boosterPackRepository = boosterPackRepository,
    filterPresenter = BrowseFilterPresenter(expansionsRepository, rarityStore, subtypeStore),
    settings = settings,
  )

  private val card = testCard("base1-4")
  private val defaultQuery = CardQuery(orderBy = "-set.releaseDate", pageSize = 50)
  private val trainers = SearchFilter(superTypes = setOf(SuperType.TRAINER))
  private val addTrainers = FilterUiEvent.FilterChange(
    AttributeFilterAction.AddAttribute(Attribute.Supertype(SuperType.TRAINER)),
  )

  // region State

  @Test
  fun browsesTheNewestCardsByDefault() = testState(BrowseScreen(Game.Pokemon)) { state ->
    assertThat(state.isEditing).isFalse()
    assertThat(state.query).isNull()
    assertThat(state.countState).isNull()
    assertThat(state.cardGridStyle).isEqualTo(CardGridStyle.Small)
    assertThat(state.filterUiState.filter).isEqualTo(SearchFilter())
    assertThat(remoteMediatorFactory.queries).containsExactly(defaultQuery)
  }

  @Test
  fun offersExpansionsRaritiesAndSubtypesAsFilters() {
    val expansion = testExpansion()
    expansionsRepository.expansions.value = Result.success(listOf(expansion))

    testState(BrowseScreen(Game.Pokemon)) { state ->
      assertThat(state.filterUiState.expansions).containsExactly(expansion)
      assertThat(state.filterUiState.rarities).containsExactly("Common", "Rare Holo")
      assertThat(state.filterUiState.subtypes).containsExactly("Basic", "Stage 1")
    }
  }

  @Test
  fun staysUsableWhenTheExpansionsOfTheFilterFailToLoad() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)

      expansionsRepository.expansions.value = Result.failure(IllegalStateException("failed to load"))
      advanceUntilIdle()
      state.eventSink(BrowseUiEvent.GridStyleChanged(CardGridStyle.Large))

      val updated = awaitSettledItem(this@runTest)
      assertThat(updated.cardGridStyle).isEqualTo(CardGridStyle.Large)
      assertThat(updated.filterUiState.expansions).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun startsFilteredByTheSuperTypeOfTheScreen() =
    testState(BrowseScreen(Game.Pokemon, superType = SuperType.TRAINER)) { state ->
      assertThat(state.filterUiState.filter).isEqualTo(trainers)
      assertThat(remoteMediatorFactory.queries).containsExactly(defaultQuery.copy(filter = trainers))
    }

  @Test
  fun showsTheCountsOfTheDeckWhenEditingIt() {
    cardRepository.deckCards.value = Result.success(listOf(card.stack(2)))

    testState(BrowseScreen(Game.Pokemon, deckId = "deck")) { state ->
      assertThat(state.isEditing).isTrue()
      assertThat(state.countState).isEqualTo(mapOf("base1-4" to card.stack(2)))
      assertThat(cardRepository.observedDeckIds).containsExactly("deck")
    }
  }

  @Test
  fun showsTheCountsOfTheBoosterPackWhenEditingIt() {
    cardRepository.boosterPackCards.value = Result.success(listOf(card.stack(3)))

    testState(BrowseScreen(Game.Pokemon, packId = "pack")) { state ->
      assertThat(state.isEditing).isTrue()
      assertThat(state.countState).isEqualTo(mapOf("base1-4" to card.stack(3)))
      assertThat(cardRepository.observedBoosterPackIds).containsExactly("pack")
    }
  }

  // endregion

  // region Search and filter

  @Test
  fun searchWaitsUntilTypingPauses() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(BrowseUiEvent.SearchUpdated("char"))
      advanceTimeBy(499)
      state.eventSink(BrowseUiEvent.SearchUpdated("charizard"))
      advanceTimeBy(499)
      runCurrent()
      expectNoEvents()

      val searched = awaitSettledItem(this@runTest)

      assertThat(searched.query).isEqualTo("charizard")
      assertThat(searched.cardsPager).isNotSameInstanceAs(state.cardsPager)
      assertThat(remoteMediatorFactory.queries).containsExactly(
        defaultQuery,
        defaultQuery.copy(query = "charizard*", filter = SearchFilter()),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clearingTheSearchBrowsesEverythingAgain() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated("charizard"))
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchCleared)

      assertThat(awaitSettledItem(this@runTest).query).isNull()
      assertThat(remoteMediatorFactory.queries.last()).isEqualTo(defaultQuery)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // The filter registry outlives a presenter, so this test has a screen of its own
  @Test
  fun filteringAppliesToTheSearch() = runTest {
    presenter(BrowseScreen(Game.Pokemon, deckId = "filter-search")).test {
      awaitSettledItem(this@runTest).filterUiState.eventSink(addTrainers)
      val filtered = awaitSettledItem(this@runTest)
      assertThat(filtered.filterUiState.filter).isEqualTo(trainers)

      filtered.eventSink(BrowseUiEvent.SearchUpdated("oak"))
      val searched = awaitSettledItem(this@runTest)

      searched.filterUiState.eventSink(FilterUiEvent.ClearFilter)
      awaitSettledItem(this@runTest)

      assertThat(remoteMediatorFactory.queries).containsExactly(
        defaultQuery,
        defaultQuery.copy(filter = trainers),
        defaultQuery.copy(query = "oak*", filter = trainers),
        defaultQuery.copy(query = "oak*", filter = SearchFilter()),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_blankSearchWithAFilterSearchesForAWildcard() = runTest {
    presenter(BrowseScreen(Game.Pokemon, superType = SuperType.TRAINER)).test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated(""))
      awaitSettledItem(this@runTest)

      assertThat(remoteMediatorFactory.queries.last()).isEqualTo(defaultQuery.copy(query = "*", filter = trainers))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun thePagerReadsFromASourceForTheQuery() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(pagingSourceFactory.queries).isEmpty()

      state.cardsPager.flow.first()

      assertThat(pagingSourceFactory.queries).containsExactly(defaultQuery)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun keepsThePagerWhenTheQueryIsUnchanged() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(BrowseUiEvent.GridStyleChanged(CardGridStyle.Large))

      assertThat(awaitSettledItem(this@runTest).cardsPager).isSameInstanceAs(state.cardsPager)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Events

  @Test
  fun navigateBackPops() = testEvent(BrowseScreen(Game.Pokemon), BrowseUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun clickingACardOpensIt() = testEvent(BrowseScreen(Game.Pokemon), BrowseUiEvent.CardClicked(card)) {
    assertOpensCard(deckId = null, packId = null)
  }

  @Test
  fun clickingACardWhileEditingADeckAddsIt() = testEvent(
    BrowseScreen(Game.Pokemon, deckId = "deck"),
    BrowseUiEvent.CardClicked(card),
  ) {
    assertThat(deckBuilderRepository.invocations)
      .containsExactly(FakeDeckBuilderRepository.Invocation.IncrementCard("deck", "base1-4", amount = 1))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun clickingACardWhileEditingABoosterPackAddsIt() = testEvent(
    BrowseScreen(Game.Pokemon, packId = "pack"),
    BrowseUiEvent.CardClicked(card),
  ) {
    assertThat(boosterPackRepository.invocations)
      .containsExactly(FakeBoosterPackRepository.Invocation.IncrementCard("pack", "base1-4", amount = 1))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun longClickingACardWhileEditingADeckOpensIt() = testEvent(
    BrowseScreen(Game.Pokemon, deckId = "deck"),
    BrowseUiEvent.CardLongClicked(card),
  ) {
    assertOpensCard(deckId = "deck", packId = null)
    assertThat(deckBuilderRepository.invocations).isEmpty()
  }

  @Test
  fun longClickingACardWhileEditingABoosterPackOpensIt() = testEvent(
    BrowseScreen(Game.Pokemon, packId = "pack"),
    BrowseUiEvent.CardLongClicked(card),
  ) {
    assertOpensCard(deckId = null, packId = "pack")
    assertThat(boosterPackRepository.invocations).isEmpty()
  }

  @Test
  fun changingTheGridStyleSavesAndShowsIt() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.GridStyleChanged(CardGridStyle.Compact))

      assertThat(awaitSettledItem(this@runTest).cardGridStyle).isEqualTo(CardGridStyle.Compact)
      assertThat(settings.browseCardGridStyle).isEqualTo(CardGridStyle.Compact)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  private suspend fun assertOpensCard(deckId: String?, packId: String?) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(CardDetailScreen(card, deckId, packId))
  }

  private fun testState(screen: BrowseScreen, assertions: (BrowseUiState) -> Unit) = runTest {
    presenter(screen).test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    screen: BrowseScreen,
    event: BrowseUiEvent,
    assertions: suspend () -> Unit,
  ) = runTest {
    presenter(screen).test {
      awaitItem().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }
}
