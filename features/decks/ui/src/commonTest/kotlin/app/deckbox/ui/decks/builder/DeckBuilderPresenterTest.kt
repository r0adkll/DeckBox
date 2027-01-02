package app.deckbox.ui.decks.builder

import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.builder.BuilderMark
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.Deck
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.validate
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.decks.GameWithLegalities
import app.deckbox.ui.decks.deckSummary
import app.deckbox.ui.pricing.ValuePresenter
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
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class DeckBuilderPresenterTest {

  private val screen = DeckBuilderScreen("deck")
  private val navigator = FakeNavigator(screen)
  private val repository = FakeUserDeckRepository().apply {
    deck.value = deckSummary("deck", name = null).deck
    contents.value = contentsOf()
    validations.value = mapOf(null to Validation.Valid)
  }
  private val boosterPackRepository = FakeUserBoosterPackRepository()
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()

  //region The deck

  @Test
  fun showsLoadingFirst() = runTest {
    presenter().test {
      val state = awaitItem()

      assertThat(state.session).isEqualTo(DeckSession.Loading)
      assertThat(state.sections).isEqualTo(LoadState.Loading)
      assertThat(state.check).isEqualTo(LoadState.Loading)
      assertThat(state.mark).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aDeckThatIsNotThereClosesTheBuilder() {
    repository.deck.value = null
    repository.contents.value = null
    repository.validations.value = emptyMap()
    testState { state ->
      assertThat(state.session).isEqualTo(DeckSession.Missing)
      assertThat(state.sections).isEqualTo(LoadState.Loading)
      navigator.awaitPop()

      state.eventSink(DeckBuilderUiEvent.IncrementCard(abra))
      state.eventSink(DeckBuilderUiEvent.AddCards())
      testScheduler.advanceUntilIdle()

      assertThat(repository.invocations).isEmpty()
      navigator.expectNoGoToEvents()
      navigator.expectNoPopEvents()
    }
  }

  @Test
  fun aDeckThatCannotBeReadIsAnError() {
    val broken = object : UserDeckRepository by repository {
      override fun observeDeck(deckId: String): Flow<Deck?> = flow { error("broken") }
      override fun observeValidation(deckId: String): Flow<Validation?> = flow { error("broken") }
    }
    testState(decks = broken) { state ->
      assertThat(state.session).isEqualTo(DeckSession.Error)
      assertThat(state.mark).isEqualTo(BuilderMark.Unchecked)
      navigator.expectNoPopEvents()
    }
  }

  @Test
  fun retryReadsTheDeckAgain() = runTest {
    var isBroken = true
    val flaky = object : UserDeckRepository by repository {
      override fun observeDeck(deckId: String): Flow<Deck?> =
        if (isBroken) flow { error("broken") } else repository.observeDeck(deckId)
    }

    presenter(decks = flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.session).isEqualTo(DeckSession.Error)
      // Its cards can be read, but there is no deck to show them for
      assertThat(failed.sections).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(DeckBuilderUiEvent.RetryDeck)

      val loaded = awaitSettledItem(this@runTest)
      assertThat(loaded.session.deckOrNull()).isEqualTo(repository.deck.value)
      assertThat(loaded.sections.dataOrNull).isNotNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun retryArrangesTheCardsAgain() = runTest {
    var isBroken = true
    val flaky = object : UserDeckRepository by repository {
      override fun observeContents(deckId: String): Flow<DeckContents?> =
        if (isBroken) flow { error("broken") } else repository.observeContents(deckId)
    }

    presenter(decks = flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.sections).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(DeckBuilderUiEvent.RetryDeck)

      assertThat(awaitSettledItem(this@runTest).sections.dataOrNull).isNotNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun opensWithoutARequest() = testCards(charmander.stack(4)) {
    assertThat(catalog.observedCards).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
    assertThat(catalog.priceRefreshes).isEmpty()
    assertThat(catalog.pagedListings).isEmpty()
    assertThat(repository.priceRefreshes).isEmpty()
  }

  //endregion
  //region Sections, counters and tips

  @Test
  fun arrangesAMixedDeckAsItsGameDoes() {
    val cards = arrayOf(potion.stack(4), fireEnergy.stack(8), abra.stack(3), charmeleon.stack(2), charmander.stack(4))
    testCards(*cards) { state ->
      val board = PokemonGameDefinition.boards.single()

      assertThat(state.sections.dataOrNull)
        .isEqualTo(PokemonGameDefinition.sections(board, cards.toList()))
      assertThat(state.counters).isEqualTo(PokemonGameDefinition.counters(contentsOf(*cards)))
      assertThat(state.sections.dataOrNull!!.first().items).containsExactly(
        DeckItem.Group(listOf(listOf(charmander.stack(4)), listOf(charmeleon.stack(2)))),
        DeckItem.Single(abra.stack(3)),
      )
      assertThat(state.counters.map { it.count }).containsExactly(9, 4, 8)
    }
  }

  @Test
  fun anEmptyDeckHasTheTipsOfItsGame() = testCards { state ->
    assertThat(state.sections.dataOrNull!!.mapNotNull { it.tip?.pickerId })
      .containsExactly("pokemon", "trainer", "energy")
    assertThat(state.suggestedCards).isEmpty()
  }

  @Test
  fun aSuggestedCardComesFromTheCatalog() {
    catalog.storedCards.value = listOf(grassEnergy, fireEnergy).map { it.stored() }
    testCards(charmander.stack(4)) { state ->
      assertThat(state.suggestion?.count).isEqualTo(14)
      assertThat(state.suggestedCards).isEqualTo(mapOf(fireEnergy.key to fireEnergy))
    }
  }

  @Test
  fun aSuggestedCardTheCatalogDoesNotHaveComesFromTheUsersCards() {
    userCards.cards.value = listOf(fireEnergy)
    testCards(charmander.stack(4)) { state ->
      assertThat(state.suggestedCards).isEqualTo(mapOf(fireEnergy.key to fireEnergy))
    }
  }

  @Test
  fun aBrokenCatalogDoesNotHideTheUsersCard() {
    userCards.cards.value = listOf(fireEnergy)
    repository.contents.value = contentsOf(charmander.stack(4))
    val broken = object : CatalogCardRepository by catalog {
      override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> = flow { error("broken") }
    }
    testState(cards = broken) { state ->
      assertThat(state.suggestedCards).isEqualTo(mapOf(fireEnergy.key to fireEnergy))
    }
  }

  @Test
  fun aSuggestedCardThatIsNotStoredIsNotFetched() = testCards(charmander.stack(4)) { state ->
    assertThat(state.suggestion).isNotNull()
    assertThat(state.suggestedCards).isEmpty()
    assertThat(catalog.observedCards).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
  }

  @Test
  fun aSuggestedCardThatCannotBeReadIsNotOffered() {
    catalog.storedCards.value = listOf(fireEnergy.copy(attributes = CardAttributes.Unreadable).stored())
    testCards(charmander.stack(4)) { state -> assertThat(state.suggestedCards).isEmpty() }
  }

  @Test
  fun theSuggestionFollowsTheLeadingType() = runTest {
    catalog.storedCards.value = listOf(fireEnergy, psychicEnergy).map { it.stored() }
    repository.contents.value = contentsOf(charmander.stack(2), abra.stack(1))
    presenter().test {
      val before = awaitSettledItem(this@runTest)
      assertThat(before.suggestion?.card).isEqualTo(fireEnergy.key)
      assertThat(before.suggestedCards[fireEnergy.key]).isNotNull()

      repository.contents.value = contentsOf(charmander.stack(2), abra.stack(4))

      val after = awaitSettledItem(this@runTest)
      assertThat(after.suggestion?.card).isEqualTo(psychicEnergy.key)
      assertThat(after.suggestedCards[psychicEnergy.key]).isNotNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  //endregion
  //region The check and the format

  @Test
  fun aValidDeckIsNotMarkedAndOnlyItsConstructionWasChecked() = testCards(abra.stack(60)) { state ->
    assertThat(state.mark).isNull()
    assertThat(state.check.dataOrNull).isEqualTo(
      DeckCheck(
        problems = persistentListOf(),
        unchecked = persistentListOf(),
        cardCount = 60,
        deckSize = 60,
        isConstructionOnly = true,
      ),
    )
  }

  @Test
  fun aBrokenRuleIsAProblem() {
    val size = ValidationIssue.DeckSize(actual = 2, min = 60, max = 60)
    repository.validations.value = mapOf(null to Validation(listOf(size)))
    testCards(abra.stack(2)) { state ->
      assertThat(state.check.dataOrNull!!.problems).containsExactly(size)
      assertThat(state.mark).isEqualTo(BuilderMark.Problems)
    }
  }

  @Test
  fun aCardThatCouldNotBeCheckedKeepsTheDeckFromBeingValid() {
    val cards = arrayOf(abra.stack(56), unnamed.stack(4))
    repository.validations.value = mapOf(null to PokemonGameDefinition.validate(contentsOf(*cards)))
    testCards(*cards) { state ->
      val check = state.check.dataOrNull!!

      assertThat(check.problems.map { it::class }).containsExactly(ValidationIssue.CopyLimit::class)
      assertThat(check.unchecked).containsExactly(
        UncheckedGroup(UncheckedReason.NoEnglishName, persistentListOf(unnamed.key), persistentListOf(unnamed)),
      )
      assertThat(check.copy(problems = persistentListOf()).isValid).isFalse()
      assertThat(state.mark).isEqualTo(BuilderMark.Problems)
      assertThat(state.copy(check = LoadState.Loaded(check.copy(problems = persistentListOf()))).mark)
        .isEqualTo(BuilderMark.Unchecked)
    }
  }

  @Test
  fun aDeckWithAFormatIsCheckedForLegalityToo() {
    repository.deck.value = repository.deck.value?.copy(format = "standard")
    repository.validations.value = mapOf("standard" to Validation.Valid)
    repository.contents.value = contentsOf(format = "standard")
    testState(definition = GameWithLegalities) { state ->
      assertThat(state.check.dataOrNull!!.isConstructionOnly).isFalse()
    }
    testState(definition = PokemonGameDefinition) { state ->
      assertThat(state.check.dataOrNull!!.isConstructionOnly).isTrue()
    }
  }

  @Test
  fun aDeckOfAGameWithoutRulesIsNeverValidEvenWithoutCards() {
    // What the repository reports without a definition
    repository.validations.value =
      mapOf(null to Validation(listOf(ValidationIssue.Unchecked(UncheckedReason.Incomplete, cards = emptyList()))))
    testState(definition = null) { state ->
      val check = state.check.dataOrNull!!

      assertThat(check.isValid).isFalse()
      assertThat(check.isConstructionOnly).isFalse()
      assertThat(check.uncheckedCards).isEmpty()
      assertThat(state.mark).isEqualTo(BuilderMark.Unchecked)
      assertThat(state.formatTag).isNull()
    }
  }

  @Test
  fun theFormatIsTheFirstWithoutAnIssueOfItsOwn() {
    val size = ValidationIssue.DeckSize(actual = 1, min = 60, max = 60)
    val illegal = ValidationIssue.GameSpecific("not-legal", args = emptyList(), cards = listOf(abra.key))
    repository.validations.value = mapOf(
      null to Validation(listOf(size)),
      "standard" to Validation(listOf(size, illegal)),
      "expanded" to Validation(listOf(size)),
      "unlimited" to Validation(listOf(size)),
    )
    testState(definition = GameWithLegalities) { state ->
      assertThat(state.formatTag?.id).isEqualTo("expanded")
    }
  }

  @Test
  fun aPokemonDeckHasNoFormatToday() {
    repository.validations.value =
      (PokemonGameDefinition.formats.map { it.id } + null).associateWith { Validation.Valid }
    testState { state -> assertThat(state.formatTag).isNull() }
  }

  //endregion
  //region Events

  @Test
  fun navigateBackPops() = testEvent(DeckBuilderUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun addCardsOpensBrowseWithThePickerOfTheTip() =
    testEvent(DeckBuilderUiEvent.AddCards(board = "main", pickerId = "basic-energy")) {
      assertThat(navigator.awaitNextScreen())
        .isEqualTo(BrowseScreen(Game.Pokemon, deckId = "deck", board = "main", pickerId = "basic-energy"))
    }

  @Test
  fun addCardsWithoutAPickerOffersEveryCard() = testEvent(DeckBuilderUiEvent.AddCards()) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BrowseScreen(Game.Pokemon, deckId = "deck", board = "main"))
  }

  @Test
  fun clickingACardOpensItInTheDeckPager() = testEvent(DeckBuilderUiEvent.CardClick(abra)) {
    assertThat(navigator.awaitNextScreen())
      .isEqualTo(CardDetailPagerScreen(PagedCards.AsDeck(CardDetailScreen(abra, deckId = "deck"), "deck")))
  }

  @Test
  fun addingAndRemovingCopiesChangesTheDeck() = testState { state ->
    state.eventSink(DeckBuilderUiEvent.IncrementCard(fireEnergy, amount = 14))
    state.eventSink(DeckBuilderUiEvent.DecrementCard(abra.key))
    testScheduler.advanceUntilIdle()

    assertThat(repository.invocations).containsExactly(
      Invocation.AddCards("deck", listOf(fireEnergy.stack(14)), "main"),
      Invocation.RemoveCopies("deck", abra.key, count = 1, board = "main"),
    )
  }

  @Test
  fun aBoosterPackIsAddedById() = testEvent(DeckBuilderUiEvent.AddBoosterPack("pack")) {
    assertThat(repository.invocations).containsExactly(Invocation.AddBoosterPack("deck", "pack", "main"))
  }

  @Test
  fun aNewBoosterPackIsADraftOfTheDecksGame() = testEvent(DeckBuilderUiEvent.NewBoosterPack) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen("draft-pack"))
    assertThat(boosterPackRepository.invocations)
      .containsExactly(FakeUserBoosterPackRepository.Invocation.CreateDraft(Game.Pokemon))
  }

  @Test
  fun editsTheNameAndDescription() = testState { state ->
    state.eventSink(DeckBuilderUiEvent.EditName("Charizard"))
    state.eventSink(DeckBuilderUiEvent.EditDescription("Burns"))
    testScheduler.advanceUntilIdle()

    assertThat(repository.deck.value?.name).isEqualTo("Charizard")
    assertThat(repository.deck.value?.description).isEqualTo("Burns")
  }

  @Test
  fun anEmptyTextIsNoneSoThatANewDeckStaysUnchanged() {
    val draft = repository.deck.value
    testState { state ->
      state.eventSink(DeckBuilderUiEvent.EditName(""))
      state.eventSink(DeckBuilderUiEvent.EditDescription(""))
      testScheduler.advanceUntilIdle()

      assertThat(repository.deck.value).isEqualTo(draft)
    }
  }

  @Test
  fun aRefusedWriteDoesNotEndTheApp() {
    val refusing = object : UserDeckRepository by repository {
      override suspend fun addCards(deckId: String, cards: List<Stacked<Card>>, board: String): Boolean =
        error("refused")
    }
    testState(decks = refusing) { state ->
      state.eventSink(DeckBuilderUiEvent.IncrementCard(abra))
      testScheduler.advanceUntilIdle()
    }
  }

  //endregion
  //region Value

  /** When it refreshes is tested in `ValuePresenterTest`. */
  @Test
  fun theValueIsThatOfThisDeckAndItsButtonsRefreshIt() {
    repository.priceRefresh.value = PriceRefresh.Automatic
    repository.onRefreshPrices = { Result.failure(Exception("offline")) }
    testState { state ->
      assertThat(repository.priceRefreshes).containsExactly("deck")

      state.eventSink(DeckBuilderUiEvent.RetryValue)
      testScheduler.advanceUntilIdle()
      state.eventSink(DeckBuilderUiEvent.RefreshValue)
      testScheduler.advanceUntilIdle()
      assertThat(repository.priceRefreshes).containsExactly("deck", "deck", "deck")
    }
  }

  @Test
  fun theCreditLimitOpensTheScrydexSettings() = testEvent(DeckBuilderUiEvent.OpenDirectModeSettings) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
  }

  //endregion

  private fun TestScope.presenter(
    decks: UserDeckRepository = repository,
    cards: CatalogCardRepository = catalog,
    definition: GameDefinition? = PokemonGameDefinition,
  ) = DeckBuilderPresenter(
    navigator = navigator,
    screen = screen,
    deckRepository = decks,
    boosterPackRepository = boosterPackRepository,
    catalogCardRepository = cards,
    userCardRepository = userCards,
    games = GameDefinitions(definition?.let { mapOf(Game.Pokemon to it) }.orEmpty()),
    dispatcherProvider = asTestDispatcherProvider(),
    valuePresenter = ValuePresenter(
      CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Backend, FakeFatherTime(), NoChargedFailures),
    ),
  )

  private fun testCards(vararg cards: Stacked<Card>, assertions: suspend TestScope.(DeckBuilderUiState) -> Unit) {
    repository.contents.value = contentsOf(*cards)
    testState(assertions = assertions)
  }

  private fun testState(
    decks: UserDeckRepository = repository,
    cards: CatalogCardRepository = catalog,
    definition: GameDefinition? = PokemonGameDefinition,
    assertions: suspend TestScope.(DeckBuilderUiState) -> Unit,
  ) = runTest {
    presenter(decks, cards, definition).test {
      val state = awaitSettledItem(this@runTest)
      this@runTest.assertions(state)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(event: DeckBuilderUiEvent, assertions: suspend TestScope.() -> Unit) = testState { state ->
    state.eventSink(event)
    testScheduler.advanceUntilIdle()
    assertions()
  }

  private fun Card.stored() = StoredCard(this, details = Fresh, prices = null)

  private val DeckBuilderUiState.suggestion
    get() = sections.dataOrNull?.firstNotNullOfOrNull { it.tip?.suggestion }

  private companion object {
    val Fresh = Freshness(fetchedAt = Instant.fromEpochSeconds(0), staleAt = Instant.DISTANT_FUTURE)
  }
}
