package app.deckbox.ui.browse

import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.withCompositionLocal
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.catalog.Stored
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.StoredListing
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Label
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.filter.sheet.AppliedFilter
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.FilterControl
import app.deckbox.ui.filter.sheet.FilterPresenter
import app.deckbox.ui.filter.sheet.FilterUiEvent
import app.deckbox.ui.filter.sheet.FilterUiState
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.presenterTestOf
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BrowsePresenterTest {

  private val navigator = FakeNavigator(BrowseScreen(Game.Pokemon))
  private val cardRepository = FakeCatalogCardRepository()
  private val expansionRepository = FakeCatalogExpansionRepository()
  private val deckRepository = FakeUserDeckRepository()
  private val boosterPackRepository = FakeUserBoosterPackRepository()
  private val displaySettings = FakeDisplaySettings()
  private val gameSettings = FakeGameSettings()
  private val connection = FakeCatalogConnection()

  private fun presenter(
    screen: BrowseScreen = BrowseScreen(Game.Pokemon),
    mode: CatalogMode = CatalogMode.Backend,
  ) = BrowsePresenter(
    navigator = navigator,
    screen = screen,
    cardRepository = cardRepository,
    expansionRepository = expansionRepository,
    deckRepository = deckRepository,
    boosterPackRepository = boosterPackRepository,
    filterPresenter = FilterPresenter(mode),
    displaySettings = displaySettings,
    gameSettings = gameSettings,
    catalogStatusPresenter = CatalogStatusPresenter(connection, mode, FakeFatherTime(), NoChargedFailures),
    games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
  )

  private val card = testPokemonCard("base1-4")
  private val trainersOnly = Clause.Equals(PokemonFieldIds.SUPERTYPE, "Trainer")
  private val common = Clause.AnyOf(PokemonFieldIds.RARITY, listOf("Common"))

  // region State

  @Test
  fun browsesTheNewestCardsByDefault() = testState(BrowseScreen(Game.Pokemon)) { state ->
    assertThat(state.game).isEqualTo(Game.Pokemon)
    assertThat(state.isEditing).isFalse()
    assertThat(state.query).isNull()
    assertThat(state.picker).isNull()
    assertThat(state.counts).isEmpty()
    assertThat(state.cardGridStyle).isEqualTo(CardGridStyle.Small)
    assertThat(cardRepository.pagedListings).containsExactly(search())
  }

  @Test
  fun searchesInTheLanguageLastUsed() {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    gameSettings.setSearchLanguage(Game.Pokemon, "ja")

    testState(BrowseScreen(Game.Pokemon)) {
      assertThat(cardRepository.pagedListings).containsExactly(search(language = "ja"))
    }
  }

  @Test
  fun showsTheCountsOfTheDeckWhenEditingIt() {
    deckRepository.contents.value = DeckContents(
      game = Game.Pokemon,
      format = null,
      cards = mapOf("main" to listOf(card.stack(2)), "side" to listOf(card.stack(1))),
    )

    testState(BrowseScreen(Game.Pokemon, deckId = "deck")) { state ->
      assertThat(state.isEditing).isTrue()
      assertThat(state.counts).isEqualTo(mapOf(card.key to 2))
    }
    testState(BrowseScreen(Game.Pokemon, deckId = "deck", board = "side")) { state ->
      assertThat(state.counts).isEqualTo(mapOf(card.key to 1))
    }
  }

  @Test
  fun showsTheCountsOfTheBoosterPackWhenEditingIt() {
    boosterPackRepository.cards.value = listOf(card.stack(3))

    testState(BrowseScreen(Game.Pokemon, packId = "pack")) { state ->
      assertThat(state.isEditing).isTrue()
      assertThat(state.counts).isEqualTo(mapOf(card.key to 3))
    }
  }

  // endregion

  // region The catalog

  @Test
  fun saysWhyTheCatalogCannotBeAskedAlsoWhenPickingCards() {
    for (screen in listOf(BrowseScreen(Game.Pokemon), BrowseScreen(Game.Pokemon, deckId = "deck"))) {
      for ((access, notice) in Blocked) {
        connection.access = access
        testState(screen) { state -> assertThat(state.catalog.blocked).isEqualTo(notice) }
      }
    }
    assertThat(cardRepository.refreshes).isEmpty()
    assertThat(cardRepository.nextPages).isEmpty()
  }

  @Test
  fun theNoticeLeadsToTheKey() = testEvent(BrowseScreen(Game.Pokemon), BrowseUiEvent.OpenDirectModeSettings) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
  }

  @Test
  fun inDirectModeAnOldSearchCanBeRefreshedForOneCreditAPage() = runTest {
    val freshness = Freshness(fetchedAt = Instant.DISTANT_PAST, staleAt = Instant.DISTANT_PAST)
    cardRepository.listing.value = StoredListing(totalCount = 250, freshness, storedPages = 3)

    presenter(mode = CatalogMode.Direct).test {
      assertThat(awaitSettledItem(this@runTest).catalog.offer)
        .isEqualTo(CatalogNotice.RefreshOffered(Instant.DISTANT_PAST, credits = 3))
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(cardRepository.refreshes).isEmpty()
  }

  // endregion

  // region Filter

  @Test
  fun inDirectModeThereIsNoAttackDamageFilterAlsoWhenPickingCards() = attackDamageIsOffered(CatalogMode.Direct, false)

  @Test
  fun inBackendModeThereIsAnAttackDamageFilterAlsoWhenPickingCards() = attackDamageIsOffered(CatalogMode.Backend, true)

  private fun attackDamageIsOffered(mode: CatalogMode, isOffered: Boolean) = runTest {
    for (screen in listOf(BrowseScreen(Game.Pokemon), BrowseScreen(Game.Pokemon, deckId = "deck"))) {
      presenter(screen, mode).test {
        val fields = awaitSettledItem(this@runTest).filterUiState.groups.flatMap { it.fields }.map { it.id }
        assertThat(PokemonFieldIds.ATTACK_DAMAGE in fields).isEqualTo(isOffered)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  // endregion

  // region Search

  @Test
  fun searchWaitsUntilTypingPauses() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(BrowseUiEvent.SearchUpdated("char"))
      advanceTimeBy(499)
      state.eventSink(BrowseUiEvent.SearchUpdated(" charizard "))
      advanceTimeBy(499)
      val waiting = expectMostRecentItem()
      assertThat(waiting.isSearchPending).isTrue()
      assertThat(waiting.typedQuery).isEqualTo("charizard")
      assertThat(waiting.query).isNull()
      assertThat(waiting.cards).isSameInstanceAs(state.cards)
      assertThat(cardRepository.pagedListings).containsExactly(search())

      val searched = awaitSettledItem(this@runTest)

      assertThat(searched.query).isEqualTo("charizard")
      assertThat(searched.isSearchPending).isFalse()
      assertThat(searched.cards).isNotSameInstanceAs(state.cards)
      assertThat(cardRepository.pagedListings).containsExactly(search(), search("charizard"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clearingTheSearchBrowsesEverythingAtOnce() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated("charizard"))
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchCleared)
      runCurrent()

      assertThat(expectMostRecentItem().query).isNull()
      assertThat(cardRepository.pagedListings.last()).isEqualTo(search())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aBlankSearchIsNone() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated("  "))
      advanceUntilIdle()

      assertThat(cardRepository.pagedListings).containsExactly(search())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun keepsThePagesWhileTheSearchIsTheSame() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(BrowseUiEvent.GridStyleChanged(CardGridStyle.Large))

      assertThat(awaitSettledItem(this@runTest).cards).isSameInstanceAs(state.cards)
      assertThat(cardRepository.pagedListings).containsExactly(search())
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Language

  @Test
  fun oneLanguageIsNoScope() = testState(BrowseScreen(Game.Pokemon)) { state ->
    assertThat(state.languageScope).isNull()
  }

  @Test
  fun changingTheLanguageSearchesInItAndIsRemembered() = testWithJapanese { screen ->
    presenter(screen).test {
      val state = awaitSettledItem(this@testWithJapanese)
      assertThat(state.languageScope).isEqualTo(scope("en"))

      state.eventSink(BrowseUiEvent.LanguageChanged("ja"))

      val changed = awaitSettledItem(this@testWithJapanese)
      assertThat(changed.languageScope).isEqualTo(scope("ja"))
      assertThat(changed.cards).isNotSameInstanceAs(state.cards)
      assertThat(cardRepository.pagedListings).containsExactly(search(), search(language = "ja"))
      assertThat(gameSettings.searchLanguage(Game.Pokemon)).isEqualTo("ja")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun followsALanguageChangedElsewhere() = testWithJapanese { screen ->
    presenter(screen).test {
      awaitSettledItem(this@testWithJapanese)

      gameSettings.setSearchLanguage(Game.Pokemon, "ja")

      assertThat(awaitSettledItem(this@testWithJapanese).languageScope).isEqualTo(scope("ja"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun switchingJapaneseOffReturnsToEnglishWithoutAScope() = testWithJapanese { screen ->
    gameSettings.setSearchLanguage(Game.Pokemon, "ja")

    presenter(screen).test {
      assertThat(awaitSettledItem(this@testWithJapanese).languageScope).isEqualTo(scope("ja"))

      gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)

      assertThat(awaitSettledItem(this@testWithJapanese).languageScope).isNull()
      assertThat(cardRepository.pagedListings).containsExactly(search(language = "ja"), search())
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** Each search that is not stored costs a credit in direct mode. */
  @Test
  fun changingTheLanguageMakesOneSearchThatKeepsAllButTheExpansion() = testWithJapanese { screen ->
    presenter(screen).test {
      awaitSettledItem(this@testWithJapanese).filterUiState.select("Common")
      awaitSettledItem(this@testWithJapanese).filterUiState.eventSink(
        FilterUiEvent.Select(PokemonFieldIds.EXPANSION, FieldSelection.Values(setOf("base1"))),
      )
      awaitSettledItem(this@testWithJapanese).eventSink(BrowseUiEvent.SearchUpdated("oak"))
      val searched = awaitSettledItem(this@testWithJapanese)
      assertThat(searched.filterUiState.applied.selections.keys)
        .containsOnly(PokemonFieldIds.RARITY, PokemonFieldIds.EXPANSION)
      cardRepository.pagedListings.clear()

      searched.eventSink(BrowseUiEvent.LanguageChanged("ja"))

      val changed = awaitSettledItem(this@testWithJapanese)
      assertThat(changed.query).isEqualTo("oak")
      assertThat(changed.filterUiState.expansionCleared).isTrue()
      assertThat(cardRepository.pagedListings)
        .containsExactly(search("oak", clauses = listOf(common), language = "ja"))
      assertThat(expansionRepository.observedLists).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheLanguageWhileTypingMakesOneSearch() = testWithJapanese { screen ->
    presenter(screen).test {
      val state = awaitSettledItem(this@testWithJapanese)
      state.eventSink(BrowseUiEvent.SearchUpdated("char"))
      advanceTimeBy(100)
      state.eventSink(BrowseUiEvent.LanguageChanged("ja"))

      assertThat(awaitSettledItem(this@testWithJapanese).query).isEqualTo("char")
      assertThat(cardRepository.pagedListings).containsExactly(search(), search("char", language = "ja"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Tip about Japanese cards

  @Test
  fun theTipIsShownUntilItIsDismissed() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.showJapaneseTip).isTrue()

      state.eventSink(BrowseUiEvent.JapaneseTipDismissed)

      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()
      cancelAndIgnoreRemainingEvents()
    }
    // A presenter made after a restart reads the same settings
    testState(BrowseScreen(Game.Pokemon)) { assertThat(it.showJapaneseTip).isFalse() }
  }

  @Test
  fun theTipWaitsWhileNothingCanBeBrowsed() = Blocked.keys.forEach { access ->
    runTest {
      connection.access = access
      presenter().test {
        assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()
        assertThat(gameSettings.japaneseTipDone).isFalse()

        connection.access = CatalogAccess.Allowed
        assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isTrue()
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun aDismissedTipStaysAwayWhenBrowsingIsPossibleAgain() = runTest {
    gameSettings.japaneseTipDone = true
    connection.access = CatalogAccess.NoKey
    presenter().test {
      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()

      connection.access = CatalogAccess.Allowed
      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun theTipDoesNotComeBackAfterJapaneseWasOn() = runTest {
    presenter().test {
      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isTrue()

      gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()

      gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)
      assertThat(awaitSettledItem(this@runTest).showJapaneseTip).isFalse()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun thereIsNoTipWhilePickingCardsOrForAGameWithoutJapanese() {
    testState(BrowseScreen(Game.Pokemon, deckId = "deck")) { assertThat(it.showJapaneseTip).isFalse() }
    testState(BrowseScreen(Game.Pokemon, packId = "pack")) { assertThat(it.showJapaneseTip).isFalse() }
    testState(BrowseScreen(Game.Lorcana)) { assertThat(it.showJapaneseTip).isFalse() }
  }

  @Test
  fun theTipOpensTheGamesPageAndStays() = testEvent(
    BrowseScreen(Game.Pokemon),
    BrowseUiEvent.OpenLanguageSettings,
  ) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Games))
    assertThat(gameSettings.japaneseTipDone).isFalse()
  }

  // endregion

  // region Filter

  @Test
  fun aSelectionAppliesWhenTheSheetCloses() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).filterUiState.eventSink(FilterUiEvent.Open)
      awaitSettledItem(this@runTest).filterUiState.select("Common")
      val open = awaitSettledItem(this@runTest)
      assertThat(cardRepository.pagedListings).containsExactly(search())

      open.filterUiState.eventSink(FilterUiEvent.Close)
      awaitSettledItem(this@runTest)

      assertThat(cardRepository.pagedListings).containsExactly(search(), search(clauses = listOf(common)))
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** A list that is not stored costs a credit in direct mode, and most visits never open the sheet. */
  @Test
  fun expansionsLoadOnlyForTheOpenSheet() = runTest {
    expansionRepository.expansions.value = Result.success(expansions("base1"))

    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(expansionRepository.observedLists).isEmpty()

      state.filterUiState.eventSink(FilterUiEvent.Open)

      assertThat(awaitSettledItem(this@runTest).filterUiState.expansionIds()).containsExactly("base1")
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun openingTheSheetAgainRetriesExpansionsThatFailed() = runTest {
    expansionRepository.expansions.value = Result.failure(IllegalStateException("offline"))

    presenter().test {
      awaitSettledItem(this@runTest).filterUiState.eventSink(FilterUiEvent.Open)
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.filterUiState.expansionIds()).isEmpty()

      failed.filterUiState.eventSink(FilterUiEvent.Close)
      expansionRepository.expansions.value = Result.success(expansions("base1"))
      awaitSettledItem(this@runTest).filterUiState.eventSink(FilterUiEvent.Open)

      assertThat(awaitSettledItem(this@runTest).filterUiState.expansionIds()).containsExactly("base1")
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** The chips change at once, and everything about the results only with them. */
  @Test
  fun inThePauseTheOldResultsStay() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).filterUiState.select("Common")
      val state = awaitSettledItem(this@runTest)
      assertThat(state.isFiltered).isTrue()

      state.filterUiState.eventSink(FilterUiEvent.Remove(state.filterUiState.appliedFilters.single()))
      advanceTimeBy(499)
      val waiting = expectMostRecentItem()
      assertThat(waiting.filterUiState.appliedFilters).isEmpty()
      assertThat(waiting.isSearchPending).isTrue()
      assertThat(waiting.isFiltered).isTrue()
      assertThat(waiting.cards).isSameInstanceAs(state.cards)

      waiting.eventSink(BrowseUiEvent.CardClicked(card))
      assertThat(navigator.awaitNextScreen()).isEqualTo(
        CardDetailPagerScreen(
          PagedCards.AsSearch(CardDetailScreen(card), Game.Pokemon, "en", CardQuery(clauses = listOf(common))),
        ),
      )

      val searched = awaitSettledItem(this@runTest)
      assertThat(searched.isSearchPending).isFalse()
      assertThat(searched.isFiltered).isFalse()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aScreenRestoredInThePauseSearchesAfterOne() = runTest {
    val before = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
    var saved = emptyMap<String, List<Any?>>()
    testSaved(before, BrowseScreen(Game.Pokemon)) {
      awaitSettledItem(this@runTest).filterUiState.select("Common")
      val state = awaitSettledItem(this@runTest)
      state.eventSink(BrowseUiEvent.SearchUpdated("oak"))
      state.filterUiState.eventSink(FilterUiEvent.Remove(state.filterUiState.appliedFilters.single()))
      advanceTimeBy(100)
      saved = before.performSave()
      cancelAndIgnoreRemainingEvents()
    }
    cardRepository.pagedListings.clear()

    val after = SaveableStateRegistry(restoredValues = saved, canBeSaved = { true })
    testSaved(after, BrowseScreen(Game.Pokemon)) {
      val restored = awaitItem()
      assertThat(restored.typedQuery).isEqualTo("oak")
      assertThat(restored.query).isNull()
      assertThat(restored.isSearchPending).isTrue()

      awaitSettledItem(this@runTest)
      assertThat(cardRepository.pagedListings)
        .containsExactly(search(clauses = listOf(common)), search("oak"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** The screen can be restored with a filter whose list of expansions was never fetched, or is gone. */
  @Test
  fun anExpansionIsNamedByTheStoredListAlone() {
    for (stored in listOf(null, Result.failure(IllegalStateException("gone")), Result.success(expansions("base1")))) {
      expansionRepository.expansions.value = stored
      runTest {
        presenter().test {
          awaitSettledItem(this@runTest).filterUiState.eventSink(
            FilterUiEvent.Select(PokemonFieldIds.EXPANSION, FieldSelection.Values(setOf("base1"))),
          )

          val expected = stored?.getOrNull()?.value?.single()
          assertThat(awaitSettledItem(this@runTest).filterUiState.appliedFilters.single().value)
            .isEqualTo(AppliedFilter.Value.OfExpansion("base1", expected))
          assertThat(expansionRepository.observedLists).isEmpty()
          cancelAndIgnoreRemainingEvents()
        }
      }
    }
  }

  // endregion

  // region Picker

  /** The ids that the old builders pass, until they move. */
  @Test
  fun thePickersOfTheBuildersListTheirCards() {
    mapOf("pokemon" to "Pokémon", "trainer" to "Trainer", "energy" to "Energy").forEach { (id, supertype) ->
      cardRepository.pagedListings.clear()
      testState(BrowseScreen(Game.Pokemon, deckId = "deck", pickerId = id)) { state ->
        assertThat(state.picker).isEqualTo(Label("picker_$id"))
        assertThat(cardRepository.pagedListings)
          .containsExactly(search(clauses = listOf(Clause.Equals(PokemonFieldIds.SUPERTYPE, supertype))))
      }
    }
  }

  @Test
  fun aPickerAboutACardNamesIt() =
    testState(BrowseScreen(Game.Pokemon, deckId = "deck", pickerId = "evolves-from:Mr. Mime")) { state ->
      assertThat(state.picker).isEqualTo(Label("picker_evolves_from", listOf("Mr. Mime")))
      assertThat(cardRepository.pagedListings)
        .containsExactly(search(clauses = listOf(Clause.Equals(PokemonFieldIds.EVOLVES_FROM, "Mr. Mime"))))
    }

  @Test
  fun anUnknownPickerIsNone() = testState(BrowseScreen(Game.Pokemon, deckId = "deck", pickerId = "gone")) { state ->
    assertThat(state.picker).isNull()
    assertThat(cardRepository.pagedListings).containsExactly(search())
  }

  @Test
  fun thePickerStaysWithAndWithoutTheUsersFilters() = runTest {
    presenter(BrowseScreen(Game.Pokemon, deckId = "deck", pickerId = "trainer")).test {
      awaitSettledItem(this@runTest).filterUiState.select("Common")
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated("oak"))
      awaitSettledItem(this@runTest).filterUiState.eventSink(FilterUiEvent.Clear)
      val cleared = awaitSettledItem(this@runTest)

      assertThat(cleared.picker).isEqualTo(Label("picker_trainer"))
      assertThat(cardRepository.pagedListings).containsExactly(
        search(clauses = listOf(trainersOnly)),
        search(clauses = listOf(trainersOnly, common)),
        search("oak", clauses = listOf(trainersOnly, common)),
        search("oak", clauses = listOf(trainersOnly)),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aRestoredScreenKeepsItsPickerFiltersAndSearch() = runTest {
    val screen = BrowseScreen(Game.Pokemon, deckId = "deck", pickerId = "trainer")
    val before = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
    var saved = emptyMap<String, List<Any?>>()
    testSaved(before, screen) {
      awaitSettledItem(this@runTest).filterUiState.select("Common")
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.SearchUpdated("oak"))
      awaitSettledItem(this@runTest)
      saved = before.performSave()
      cancelAndIgnoreRemainingEvents()
    }
    cardRepository.pagedListings.clear()

    val after = SaveableStateRegistry(restoredValues = saved, canBeSaved = { true })
    testSaved(after, screen) {
      val restored = awaitSettledItem(this@runTest)

      assertThat(restored.query).isEqualTo("oak")
      assertThat(restored.picker).isEqualTo(Label("picker_trainer"))
      assertThat(cardRepository.pagedListings)
        .containsExactly(search("oak", clauses = listOf(trainersOnly, common)))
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
    assertThat(navigator.awaitNextScreen()).isEqualTo(pager(CardDetailScreen(card)))
  }

  @Test
  fun clickingACardWhileEditingADeckAddsIt() = testEvent(
    BrowseScreen(Game.Pokemon, deckId = "deck"),
    BrowseUiEvent.CardClicked(card),
  ) {
    assertThat(deckRepository.invocations)
      .containsExactly(FakeUserDeckRepository.Invocation.AddCards("deck", listOf(card.stack()), "main"))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun cardsAreAddedToTheBoardOfTheScreen() = testEvent(
    BrowseScreen(Game.Pokemon, deckId = "deck", board = "side"),
    BrowseUiEvent.CardClicked(card),
  ) {
    assertThat(deckRepository.invocations)
      .containsExactly(FakeUserDeckRepository.Invocation.AddCards("deck", listOf(card.stack()), "side"))
  }

  @Test
  fun clickingACardWhileEditingABoosterPackAddsIt() = testEvent(
    BrowseScreen(Game.Pokemon, packId = "pack"),
    BrowseUiEvent.CardClicked(card),
  ) {
    assertThat(boosterPackRepository.invocations)
      .containsExactly(FakeUserBoosterPackRepository.Invocation.AddCards("pack", listOf(card.stack())))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun longClickingACardWhileEditingADeckOpensIt() = testEvent(
    BrowseScreen(Game.Pokemon, deckId = "deck"),
    BrowseUiEvent.CardLongClicked(card),
  ) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(pager(CardDetailScreen(card, deckId = "deck")))
    assertThat(deckRepository.invocations).isEmpty()
  }

  @Test
  fun longClickingACardWhileEditingABoosterPackOpensIt() = testEvent(
    BrowseScreen(Game.Pokemon, packId = "pack"),
    BrowseUiEvent.CardLongClicked(card),
  ) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(pager(CardDetailScreen(card, packId = "pack")))
    assertThat(boosterPackRepository.invocations).isEmpty()
  }

  @Test
  fun changingTheGridStyleSavesAndShowsIt() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(BrowseUiEvent.GridStyleChanged(CardGridStyle.Compact))

      assertThat(awaitSettledItem(this@runTest).cardGridStyle).isEqualTo(CardGridStyle.Compact)
      assertThat(displaySettings.browseCardGridStyle).isEqualTo(CardGridStyle.Compact)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  private fun scope(selected: String) = LanguageScope(persistentListOf("en", "ja"), selected)

  /** Runs [block] for Browse and for the card picker, with Japanese on. */
  private fun testWithJapanese(block: suspend TestScope.(BrowseScreen) -> Unit) =
    listOf(BrowseScreen(Game.Pokemon), BrowseScreen(Game.Pokemon, deckId = "deck")).forEach { screen ->
      gameSettings.reset()
      gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
      cardRepository.pagedListings.clear()
      runTest { block(screen) }
    }

  private fun search(
    text: String? = null,
    clauses: List<Clause> = emptyList(),
    language: String = "en",
  ) = CardListing.Search(
    game = Game.Pokemon,
    language = language,
    query = CardQuery(text = text?.let { TextMatch(it, TextMatch.Mode.Contains) }, clauses = clauses),
  )

  private fun FilterUiState.select(rarity: String) =
    eventSink(FilterUiEvent.Select(PokemonFieldIds.RARITY, FieldSelection.Values(setOf(rarity))))

  private fun FilterUiState.expansionIds(): List<String> = groups.flatMap { it.fields }
    .firstNotNullOf { it.control as? FilterControl.Expansions }
    .expansions.map { it.key.id }

  private fun expansions(vararg ids: String): Stored<List<Expansion>> = Stored(
    value = ids.map { id ->
      Expansion(
        key = ExpansionKey.of(Game.Pokemon, "en", id),
        name = id,
        nameEn = id,
        code = null,
        series = null,
        type = null,
        total = null,
        printedTotal = null,
        releaseDate = null,
        logo = null,
        symbol = null,
      )
    },
    freshness = Freshness(fetchedAt = Instant.DISTANT_PAST, staleAt = Instant.DISTANT_FUTURE),
  )

  /** One call site, because saved state is found by its place in the composition. */
  private suspend fun testSaved(
    registry: SaveableStateRegistry,
    screen: BrowseScreen,
    block: suspend CircuitReceiveTurbine<BrowseUiState>.() -> Unit,
  ) = presenterTestOf(
    presentFunction = {
      withCompositionLocal(LocalSaveableStateRegistry provides registry) {
        remember { presenter(screen) }.present()
      }
    },
    block = block,
  )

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

  /** The pager over the search that lists every card. */
  private fun pager(initialCard: CardDetailScreen) =
    CardDetailPagerScreen(PagedCards.AsSearch(initialCard, Game.Pokemon, "en", CardQuery()))

  private companion object {
    val Blocked = mapOf(
      CatalogAccess.NotInBuild to CatalogNotice.NotInBuild,
      CatalogAccess.NoKey to CatalogNotice.NoKey,
      CatalogAccess.LimitReached to CatalogNotice.LimitReached,
    )
  }
}
