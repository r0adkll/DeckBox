package app.deckbox.features.cards.ui

import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.UrlScreen
import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.stack
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Card.Variant
import app.deckbox.core.model.CollectionCount
import app.deckbox.core.model.SearchFilter
import app.deckbox.core.model.SuperType
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.api.model.OrderByReleaseDate
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.cards.test.FakeCardRepository.Favorite
import app.deckbox.features.collection.test.FakeCollectionRepository
import app.deckbox.features.collection.test.FakeCollectionRepository.Increment
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailPresenterTest {

  private val key = CardKey.of(Game.Pokemon, "en", "base1-4")
  private val navigator = FakeNavigator(CardDetailScreen(key, "Charizard"))
  private val repository = FakeCardRepository()
  private val deckBuilderRepository = FakeDeckBuilderRepository()
  private val boosterPackRepository = FakeBoosterPackRepository()
  private val collectionRepository = FakeCollectionRepository()

  private fun presenter(
    cardImageLarge: String? = null,
    deckId: String? = null,
    packId: String? = null,
  ) = CardDetailPresenter(
    navigator = navigator,
    screen = CardDetailScreen(key, "Charizard", cardImageLarge, deckId, packId),
    repository = repository,
    deckBuilderRepository = deckBuilderRepository,
    boosterPackRepository = boosterPackRepository,
    collectionRepository = collectionRepository,
  )

  private val charizard = testCard("base1-4", name = "Charizard").copy(evolvesFrom = "Charmeleon")
  private val older = testCard("base1-46", expansion = testExpansion("base1"))
  private val newer = testCard(
    "sv3-26",
    expansion = testExpansion("sv3").copy(releaseDate = LocalDate(2023, 8, 11)),
  )

  private val similarQuery = CardQuery(
    orderBy = OrderByReleaseDate,
    queryOverride = "name:\"Charizard\" -id:base1-4",
  )
  private val evolvesFromQuery = CardQuery(query = "\"Charmeleon\"", orderBy = OrderByReleaseDate)
  private val evolvesToQuery = CardQuery(
    orderBy = OrderByReleaseDate,
    filter = SearchFilter(evolvesFrom = "Charizard"),
  )

  // region Loading the card

  @Test
  fun showsLoadingUntilTheCardArrives() = runTest {
    presenter().test {
      val state = awaitItem()

      assertThat(state.cardName).isEqualTo("Charizard")
      assertThat(state.cardImageUrl).isNull()
      assertThat(state.card).isEqualTo(LoadState.Loading)
      assertThat(state.similar).isEqualTo(LoadState.Loading)
      assertThat(state.evolvesFrom).isEqualTo(LoadState.Loading)
      assertThat(state.evolvesTo).isEqualTo(LoadState.Loading)
      assertThat(state.deckState).isNull()
      assertThat(state.collectionCount).isEqualTo(CollectionCount("base1-4"))
      assertThat(state.isFavorite).isFalse()
      assertThat(state.uiMessage).isNull()
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }

    assertThat(repository.requestedCardIds).containsExactly("base1-4")
    assertThat(repository.queries).isEmpty()
  }

  @Test
  fun showsTheCardAndItsImage() = testSettled(charizard) { state ->
    assertThat(state.card.dataOrNull).isEqualTo(charizard)
    assertThat(state.pokemonCard).isEqualTo(charizard)
    assertThat(state.cardImageUrl).isEqualTo("base1-4-large")
  }

  @Test
  fun prefersTheImageOfTheScreen() = testSettled(charizard, presenter(cardImageLarge = "from-screen")) { state ->
    assertThat(state.cardImageUrl).isEqualTo("from-screen")
  }

  @Test
  fun showsAnErrorWhenTheCardDoesNotExist() = testSettled(card = null) { state ->
    assertThat(state.card).isEqualTo(LoadState.Error)
  }

  @Test
  fun relatedCardsShowAnErrorWhenTheCardDoesNotExist() = testSettled(card = null) { state ->
    assertThat(state.similar).isEqualTo(LoadState.Error)
    assertThat(state.evolvesFrom).isEqualTo(LoadState.Error)
    assertThat(state.evolvesTo).isEqualTo(LoadState.Error)
    assertThat(repository.queries).isEmpty()
  }

  @Test
  fun showsAnErrorWhenTheCardFailsToLoad() = runTest {
    presenter().test {
      assertThat(awaitSettledItem(this@runTest).card).isEqualTo(LoadState.Loading)

      repository.card.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(awaitSettledItem(this@runTest).card).isEqualTo(LoadState.Error)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Related cards

  @Test
  fun queriesRelatedCards() = testSettled(charizard) {
    assertThat(repository.queries).containsExactly(similarQuery, evolvesFromQuery, evolvesToQuery)
  }

  @Test
  fun showsRelatedCardsNewestFirst() {
    val charmeleon = testCard("base1-24")
    repository.onQuery = { query ->
      when (query) {
        similarQuery -> listOf(older, newer)
        evolvesFromQuery -> listOf(charmeleon)
        else -> emptyList()
      }
    }

    testSettled(charizard) { state ->
      assertThat(state.similar.dataOrNull).isEqualTo(listOf(newer, older))
      assertThat(state.evolvesFrom.dataOrNull).isEqualTo(listOf(charmeleon))
      assertThat(state.evolvesTo.dataOrNull).isEqualTo(emptyList())
    }
  }

  @Test
  fun similarCardsIgnoreTheParenthesesInTheName() = testSettled(
    charizard.copy(name = "Professor's Research (Professor Oak)", supertype = SuperType.TRAINER, evolvesFrom = null),
  ) {
    assertThat(repository.queries.single().queryOverride).isEqualTo("name:\"Professor's Research\" -id:base1-4")
  }

  @Test
  fun showsNoEvolutionsForACardThatCannotEvolve() = testSettled(
    charizard.copy(supertype = SuperType.TRAINER, evolvesFrom = null),
  ) { state ->
    assertThat(state.evolvesFrom.dataOrNull).isEqualTo(emptyList())
    assertThat(state.evolvesTo.dataOrNull).isEqualTo(emptyList())
    assertThat(repository.queries.size).isEqualTo(1)
  }

  // The presenter quotes the name, and the query quotes it again because it contains a space
  @Test
  fun currentBehaviour_evolvesFromANameWithASpaceIsQuotedTwice() = testSettled(
    charizard.copy(evolvesFrom = "Galarian Mr. Mime"),
  ) {
    assertThat(repository.queries[1].asQueryOptions()["q"]).isEqualTo("name:\"\"Galarian Mr. Mime\"\"")
  }

  @Test
  fun relatedCardsLoadWhileTheCardShows() {
    repository.onQuery = { awaitCancellation() }

    testSettled(charizard) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertThat(state.similar).isEqualTo(LoadState.Loading)
      assertThat(state.evolvesFrom).isEqualTo(LoadState.Loading)
      assertThat(state.evolvesTo).isEqualTo(LoadState.Loading)
    }
  }

  @Test
  fun showsAnErrorWhenRelatedCardsFailToLoad() {
    repository.onQuery = { throw IllegalStateException("failed to load") }

    testSettled(charizard) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertThat(state.similar).isEqualTo(LoadState.Error)
      assertThat(state.evolvesFrom).isEqualTo(LoadState.Error)
      assertThat(state.evolvesTo).isEqualTo(LoadState.Error)
    }
  }

  @Test
  fun aFailedQueryDoesNotAffectTheOthers() {
    repository.onQuery = { query ->
      if (query == similarQuery) throw IllegalStateException("failed to load")
      listOf(newer)
    }

    testSettled(charizard) { state ->
      assertThat(state.similar).isEqualTo(LoadState.Error)
      assertThat(state.evolvesFrom.dataOrNull).isEqualTo(listOf(newer))
      assertThat(state.evolvesTo.dataOrNull).isEqualTo(listOf(newer))
    }
  }

  // endregion

  // region Deck, booster pack, collection and favorite state

  @Test
  fun showsTheCountInTheDeck() {
    repository.deckCards.value = Result.success(listOf(older.stack(1), charizard.stack(3)))

    testSettled(charizard, presenter(deckId = "deck")) { state ->
      assertThat(state.deckState).isEqualTo(DeckState(3))
      assertThat(repository.observedDeckIds).containsExactly("deck")
    }
  }

  @Test
  fun showsZeroWhenTheCardIsNotInTheDeck() {
    repository.deckCards.value = Result.success(listOf(older.stack(1)))

    testSettled(charizard, presenter(deckId = "deck")) { state ->
      assertThat(state.deckState).isEqualTo(DeckState(0))
    }
  }

  @Test
  fun showsTheCountInTheBoosterPack() {
    repository.boosterPackCards.value = Result.success(listOf(charizard.stack(2)))

    testSettled(charizard, presenter(packId = "pack")) { state ->
      assertThat(state.deckState).isEqualTo(DeckState(2))
      assertThat(repository.observedBoosterPackIds).containsExactly("pack")
    }
  }

  @Test
  fun showsZeroWhenTheCardIsNotInTheBoosterPack() {
    repository.boosterPackCards.value = Result.success(emptyList())

    testSettled(charizard, presenter(packId = "pack")) { state ->
      assertThat(state.deckState).isEqualTo(DeckState(0))
    }
  }

  @Test
  fun showsTheCollectionCountAndFavorite() {
    val count = CollectionCount("base1-4", holofoilCount = 2)
    collectionRepository.cardCount.value = count
    repository.favorites.value = mapOf("base1-4" to true)

    testSettled(charizard) { state ->
      assertThat(state.collectionCount).isEqualTo(count)
      assertThat(state.isFavorite).isTrue()
    }
  }

  // endregion

  // region Events

  @Test
  fun navigateBackPops() = testEvent(CardDetailUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun openUrlOpensIt() = testEvent(CardDetailUiEvent.OpenUrl("https://example.com")) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(UrlScreen("https://example.com"))
  }

  @Test
  fun clickingARelatedCardKeepsTheDeck() = testEvent(
    CardDetailUiEvent.CardClick(newer),
    presenter(deckId = "deck"),
  ) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(
      CardDetailScreen(
        key = CardKey.of(Game.Pokemon, "en", "sv3-26"),
        cardName = "Card sv3-26",
        cardImageLarge = "sv3-26-large",
        deckId = "deck",
        packId = null,
      ),
    )
  }

  @Test
  fun changingTheCountUpdatesTheDeck() = runTest {
    presenter(deckId = "deck").test {
      val state = awaitItem()
      state.eventSink(CardDetailUiEvent.IncrementCount)
      state.eventSink(CardDetailUiEvent.DecrementCount)

      assertThat(deckBuilderRepository.invocations).containsExactly(
        FakeDeckBuilderRepository.Invocation.IncrementCard("deck", "base1-4", amount = 1),
        FakeDeckBuilderRepository.Invocation.DecrementCard("deck", "base1-4", amount = 1),
      )
      assertThat(boosterPackRepository.invocations).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheCountUpdatesTheBoosterPack() = runTest {
    presenter(packId = "pack").test {
      val state = awaitItem()
      state.eventSink(CardDetailUiEvent.IncrementCount)
      state.eventSink(CardDetailUiEvent.DecrementCount)

      assertThat(boosterPackRepository.invocations).containsExactly(
        FakeBoosterPackRepository.Invocation.IncrementCard("pack", "base1-4", amount = 1),
        FakeBoosterPackRepository.Invocation.DecrementCard("pack", "base1-4", amount = 1),
      )
      assertThat(deckBuilderRepository.invocations).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheCollectionCountUpdatesOnlyTheVariant() = runTest {
    presenter().test {
      val state = awaitItem()
      Variant.entries.forEach { state.eventSink(CardDetailUiEvent.IncrementCollectionCount(it)) }
      state.eventSink(CardDetailUiEvent.DecrementCollectionCount(Variant.Holofoil))
      advanceUntilIdle()

      assertThat(collectionRepository.increments).containsExactly(
        Increment("base1-4", normal = 1),
        Increment("base1-4", holofoil = 1),
        Increment("base1-4", reverseHolofoil = 1),
        Increment("base1-4", firstEditionNormal = 1),
        Increment("base1-4", firstEditionHolofoil = 1),
        Increment("base1-4", holofoil = -1),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun favoriteUpdatesTheRepository() = testEvent(CardDetailUiEvent.Favorite(true)) {
    assertThat(repository.favoriteInvocations).containsExactly(Favorite("base1-4", favorited = true))
  }

  @Test
  fun newDeckStartsASessionWithTheCard() {
    deckBuilderRepository.nextSessionId = "session"

    testEvent(CardDetailUiEvent.NewDeck) {
      assertThat(deckBuilderRepository.invocations).containsExactly(
        FakeDeckBuilderRepository.Invocation.CreateSession,
        FakeDeckBuilderRepository.Invocation.IncrementCard("session", "base1-4", amount = 1),
      )
      assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("session"))
    }
  }

  @Test
  fun newBoosterPackStartsASessionWithTheCard() {
    boosterPackRepository.nextSessionId = "session"

    testEvent(CardDetailUiEvent.NewBoosterPack) {
      assertThat(boosterPackRepository.invocations).containsExactly(
        FakeBoosterPackRepository.Invocation.CreateSession,
        FakeBoosterPackRepository.Invocation.IncrementCard("session", "base1-4", amount = 1),
      )
      assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen("session"))
    }
  }

  @Test
  fun addToDeckAddsTheCardAndShowsAMessage() = listOf("Deck", "", null).forEach { name ->
    deckBuilderRepository.invocations.clear()
    testMessage(CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", name))) {
      assertThat(deckBuilderRepository.invocations).containsExactly(
        FakeDeckBuilderRepository.Invocation.IncrementCard("deck", "base1-4", amount = 1),
      )
    }
  }

  @Test
  fun addToBoosterPackAddsTheCardAndShowsAMessage() = testMessage(
    CardDetailUiEvent.AddToBoosterPack(BoosterPackPickerScreen.Response.Pack("pack", "Pack")),
  ) {
    assertThat(boosterPackRepository.invocations).containsExactly(
      FakeBoosterPackRepository.Invocation.IncrementCard("pack", "base1-4", amount = 1),
    )
  }

  // endregion

  /**
   * Passes [assertions] the state that [presenter] settles on once [card] loaded.
   */
  private fun testSettled(
    card: Card?,
    presenter: CardDetailPresenter = presenter(),
    assertions: (CardDetailUiState) -> Unit,
  ) = runTest {
    repository.card.value = Result.success(card)

    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    event: CardDetailUiEvent,
    presenter: CardDetailPresenter = presenter(),
    assertions: suspend () -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testMessage(event: CardDetailUiEvent, assertions: () -> Unit) = runTest {
    presenter().test {
      awaitItem().eventSink(event)
      val state = awaitSettledItem(this@runTest)
      assertions()
      navigator.expectNoGoToEvents()
      assertThat(state.uiMessage).isNotNull()

      state.eventSink(CardDetailUiEvent.ClearUiMessage(state.uiMessage!!.id))

      assertThat(awaitSettledItem(this@runTest).uiMessage).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }
}
