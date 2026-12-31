package app.deckbox.ui.expansions.detail

import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Collection
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.SearchFilter
import app.deckbox.core.model.SuperType
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.test.FakeExpansionsRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.cards.test.FakeExpansionCardRepository
import app.deckbox.features.collection.test.FakeCollectionRepository
import app.deckbox.features.collection.test.FakeCollectionRepository.Increment
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.ui.filter.FilterUiEvent
import app.deckbox.ui.filter.spec.Attribute
import app.deckbox.ui.filter.spec.AttributeFilterAction
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ExpansionDetailPresenterTest {

  private val navigator = FakeNavigator(ExpansionDetailScreen(expansionKey("base1")))
  private val expansionsRepository = FakeExpansionsRepository()
  private val expansionCardRepository = FakeExpansionCardRepository()
  private val cardRepository = FakeCardRepository()
  private val collectionRepository = FakeCollectionRepository()
  private val settings = FakeDisplaySettings()

  private fun presenter(expansionId: String = "base1") = ExpansionDetailPresenter(
    navigator = navigator,
    screen = ExpansionDetailScreen(expansionKey(expansionId)),
    expansionRepository = expansionsRepository,
    expansionCardRepository = expansionCardRepository,
    cardRepository = cardRepository,
    collectionRepository = collectionRepository,
    settings = settings,
  )

  private val expansion = testExpansion("base1")
  private val alakazam = testCard("base1-1").copy(rarity = "Rare Holo", subtypes = listOf("Stage 2"))
  private val blastoise = testCard("base1-2").copy(rarity = "Rare Holo", subtypes = listOf("Stage 2"))
  private val bill = testCard("base1-91").copy(rarity = "Common", supertype = SuperType.TRAINER)

  @Test
  fun showsLoadingUntilTheExpansionArrives() = runTest {
    presenter().test {
      assertThat(awaitItem()).isEqualTo(ExpansionDetailUiState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }

    assertThat(expansionsRepository.requestedIds).containsExactly("base1")
    assertThat(collectionRepository.observedExpansionIds).containsExactly("base1")
  }

  @Test
  fun showsTheExpansionWhileItsCardsLoad() = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)

    presenter().test {
      val state = awaitSettledItem(this@runTest).loaded()

      assertThat(state.expansion).isEqualTo(expansion)
      assertThat(state.cards).isEqualTo(LoadState.Loading)
      assertThat(state.cardGridStyle).isEqualTo(CardGridStyle.Small)
      assertThat(state.filterState.filter).isEqualTo(SearchFilter())
      assertThat(expansionCardRepository.requestedExpansions).containsExactly(expansion)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun sortsCardsByNumber() = testLoaded(listOf(bill, blastoise, alakazam)) { state ->
    assertThat(state.cards.dataOrNull).isEqualTo(listOf(alakazam, blastoise, bill))
  }

  @Test
  fun currentBehaviour_cardsWithoutANumericNumberSortAsNumberOne() {
    val promo = testCard("base1-TG01")

    testLoaded(listOf(bill, blastoise, promo, alakazam)) { state ->
      assertThat(state.cards.dataOrNull).isEqualTo(listOf(promo, alakazam, blastoise, bill))
    }
  }

  @Test
  fun showsNoCardsForAnEmptyExpansion() = testLoaded(emptyList()) { state ->
    assertThat(state.cards.dataOrNull).isEqualTo(emptyList())
  }

  @Test
  fun showsTheCollectionOfTheExpansion() {
    val collection = Collection(mapOf("base1-1" to 3))
    collectionRepository.expansionCollection.value = collection

    testLoaded(listOf(alakazam)) { state ->
      assertThat(state.collection).isEqualTo(collection)
    }
  }

  @Test
  fun showsFavoritesWithoutLoadingAnExpansion() = runTest {
    cardRepository.favoriteCards.value = Result.success(listOf(bill, alakazam))

    presenter(Expansion.FAVORITES).test {
      val state = awaitSettledItem(this@runTest).loaded()

      assertThat(state.expansion).isEqualTo(Expansion.Favorites)
      // Favorites keep the repository's order
      assertThat(state.cards.dataOrNull).isEqualTo(listOf(bill, alakazam))
      cancelAndIgnoreRemainingEvents()
    }

    assertThat(expansionsRepository.requestedIds).isEmpty()
    assertThat(expansionCardRepository.requestedExpansions).isEmpty()
  }

  @Test
  fun updatesWhenFavoritesChange() = runTest {
    cardRepository.favoriteCards.value = Result.success(listOf(bill))

    presenter(Expansion.FAVORITES).test {
      awaitSettledItem(this@runTest)

      cardRepository.favoriteCards.value = Result.success(emptyList())

      assertThat(awaitSettledItem(this@runTest).loaded().cards.dataOrNull).isEqualTo(emptyList())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun offersTheRaritiesAndSubtypesOfTheCardsAsFilters() = testLoaded(listOf(alakazam, blastoise, bill)) { state ->
    assertThat(state.filterState.rarities).containsExactly("Rare Holo", "Common")
    assertThat(state.filterState.subtypes).containsExactly("Stage 2")
    assertThat(state.filterState.expansions).isEmpty()
  }

  // The filter registry outlives a presenter, so this test has an expansion id of its own
  @Test
  fun filtersTheCards() = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)
    expansionCardRepository.cards.value = Result.success(listOf(alakazam, bill))

    presenter("filtered").test {
      awaitSettledItem(this@runTest).loaded().filterState.eventSink(
        FilterUiEvent.FilterChange(
          AttributeFilterAction.AddAttribute(Attribute.Supertype(SuperType.TRAINER)),
        ),
      )
      val filtered = awaitSettledItem(this@runTest).loaded()
      assertThat(filtered.cards.dataOrNull).isEqualTo(listOf(bill))

      filtered.filterState.eventSink(FilterUiEvent.ClearFilter)

      assertThat(awaitSettledItem(this@runTest).loaded().cards.dataOrNull).isEqualTo(listOf(alakazam, bill))
      cancelAndIgnoreRemainingEvents()
    }
  }

  // The screen has no error state for the expansion itself
  @Test
  fun currentBehaviour_expansionFailureStaysLoading() = runTest {
    presenter().test {
      assertThat(awaitSettledItem(this@runTest)).isEqualTo(ExpansionDetailUiState.Loading)

      expansionsRepository.expansion.value = Result.failure(IllegalStateException("failed to load"))

      val settled = cancelAndConsumeSettledItems(this@runTest)
      assertThat(settled.filter { it != ExpansionDetailUiState.Loading }).isEmpty()
    }
  }

  @Test
  fun showsTheExpansionWithAnErrorWhenItsCardsFailToLoad() = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)

    presenter().test {
      assertThat(awaitSettledItem(this@runTest).loaded().cards).isEqualTo(LoadState.Loading)

      expansionCardRepository.cards.value = Result.failure(IllegalStateException("failed to load"))

      val state = awaitSettledItem(this@runTest).loaded()
      assertThat(state.expansion).isEqualTo(expansion)
      assertThat(state.cards).isEqualTo(LoadState.Error)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun navigateBackPops() = testEvent(ExpansionDetailUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun selectingACardOpensItInTheExpansionPager() = testEvent(ExpansionDetailUiEvent.CardSelected(alakazam)) {
    val pagedCards = (navigator.awaitNextScreen() as CardDetailPagerScreen).pagedCards as PagedCards.AsExpansion
    assertThat(pagedCards.expansionKey).isEqualTo(expansionKey("base1"))
    assertThat(pagedCards.initialCard).isEqualTo(
      CardDetailScreen(
        key = CardKey.of(Game.Pokemon, "en", "base1-1"),
        cardName = "Card base1-1",
        cardImageLarge = "base1-1-large",
        deckId = null,
        packId = null,
      ),
    )
  }

  @Test
  fun changingTheGridStyleSavesAndShowsIt() = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)

    presenter().test {
      awaitSettledItem(this@runTest).loaded()
        .eventSink(ExpansionDetailUiEvent.ChangeGridStyle(CardGridStyle.Large))

      assertThat(awaitSettledItem(this@runTest).loaded().cardGridStyle).isEqualTo(CardGridStyle.Large)
      assertThat(settings.expansionCardGridStyle).isEqualTo(CardGridStyle.Large)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // The variant and the amount are dropped on the way to the repository
  @Test
  fun currentBehaviour_incrementingTheCollectionAddsNothing() = testEvent(
    ExpansionDetailUiEvent.IncrememntCollectionCount(alakazam, Card.Variant.Holofoil),
  ) {
    assertThat(collectionRepository.increments).containsExactly(Increment("base1-1"))
  }

  @Test
  fun currentBehaviour_decrementingTheCollectionRemovesNothing() = testEvent(
    ExpansionDetailUiEvent.DecrememntCollectionCount(alakazam, Card.Variant.Holofoil),
  ) {
    assertThat(collectionRepository.increments).containsExactly(Increment("base1-1"))
  }

  private fun testLoaded(
    cards: List<Card>,
    assertions: (ExpansionDetailUiState.Loaded) -> Unit,
  ) = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)
    expansionCardRepository.cards.value = Result.success(cards)

    presenter().test {
      assertions(awaitSettledItem(this@runTest).loaded())
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    event: ExpansionDetailUiEvent,
    assertions: suspend () -> Unit,
  ) = runTest {
    expansionsRepository.expansion.value = Result.success(expansion)

    presenter().test {
      awaitSettledItem(this@runTest).loaded().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun ExpansionDetailUiState.loaded() = this as ExpansionDetailUiState.Loaded
}

private fun expansionKey(id: String) = ExpansionKey.of(Game.Pokemon, "en", id)
