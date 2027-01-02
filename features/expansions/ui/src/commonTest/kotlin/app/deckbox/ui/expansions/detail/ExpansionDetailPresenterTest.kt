package app.deckbox.ui.expansions.detail

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.Sort
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.StoredListing
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.collection.api.user.CollectedCount
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.network.direct.CreditCosts
import app.deckbox.network.direct.DailyCreditLimitReachedException
import app.deckbox.ui.expansions.blockedNotices
import app.deckbox.ui.expansions.catalogExpansion
import app.deckbox.ui.expansions.expansionKey
import app.deckbox.ui.expansions.japaneseExpansion
import app.deckbox.ui.expansions.stored
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.FilterPresenter
import app.deckbox.ui.filter.sheet.FilterUiEvent
import app.deckbox.ui.filter.sheet.FilterUiState
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ExpansionDetailPresenterTest {

  private val key = expansionKey("base1")
  private val navigator = FakeNavigator(ExpansionDetailScreen(key))
  private val expansionRepository = FakeCatalogExpansionRepository()
  private val cardRepository = FakeCatalogCardRepository()
  private val collectionRepository = FakeUserCollectionRepository()
  private val settings = FakeDisplaySettings()

  private val connection = FakeCatalogConnection()

  private fun presenter(
    key: ExpansionKey = this.key,
    mode: CatalogMode = CatalogMode.Backend,
  ) = ExpansionDetailPresenter(
    navigator = navigator,
    screen = ExpansionDetailScreen(key),
    expansionRepository = expansionRepository,
    cardRepository = cardRepository,
    collectionRepository = collectionRepository,
    filterPresenter = FilterPresenter(mode),
    settings = settings,
    catalogStatusPresenter = CatalogStatusPresenter(connection, mode, FakeFatherTime(), NoChargedFailures),
    games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
  )

  private val expansion = catalogExpansion("base1")
  private val card = testPokemonCard("base1-4")
  private val everyCard = CardListing.OfExpansion(key)
  private val inExpansion = Clause.AnyOf(PokemonFieldIds.EXPANSION, listOf("base1"))
  private val common = Clause.AnyOf(PokemonFieldIds.RARITY, listOf("Common"))
  private val selectCommon = FilterUiEvent.Select(PokemonFieldIds.RARITY, FieldSelection.Values(setOf("Common")))

  // region Filter

  @Test
  fun inDirectModeTheExpansionHasNoAttackDamageFilter() = attackDamageIsOffered(CatalogMode.Direct, false)

  @Test
  fun inBackendModeTheExpansionHasAnAttackDamageFilter() = attackDamageIsOffered(CatalogMode.Backend, true)

  private fun attackDamageIsOffered(mode: CatalogMode, isOffered: Boolean) = runTest {
    presenter(mode = mode).test {
      val fields = awaitSettledItem(this@runTest).filterUiState().groups.flatMap { it.fields }.map { it.id }
      assertThat(PokemonFieldIds.ATTACK_DAMAGE in fields).isEqualTo(isOffered)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region The expansion

  @Test
  fun showsLoadingUntilTheExpansionArrives() = runTest {
    presenter().test {
      val loading = awaitSettledItem(this@runTest)
      assertThat(loading.game).isEqualTo(Game.Pokemon)
      assertThat(loading.expansion).isEqualTo(LoadState.Loading)

      expansionRepository.expansion.value = stored(expansion)

      val loaded = awaitSettledItem(this@runTest)
      assertThat(loaded.expansion.dataOrNull).isEqualTo(expansion)
      assertThat(loaded.cardGridStyle).isEqualTo(CardGridStyle.Small)
      assertThat(expansionRepository.observedKeys).containsExactly(key)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun anExpansionThatFailsToLoadCanBeRetried() = runTest {
    expansionRepository.expansion.value = Result.failure(IllegalStateException("offline"))

    presenter().test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.expansion).isEqualTo(LoadState.Error)
      assertThat(expansionRepository.observedKeys).containsExactly(key)

      expansionRepository.expansion.value = null
      failed.eventSink(ExpansionDetailUiEvent.Retry)
      assertThat(awaitSettledItem(this@runTest).expansion).isEqualTo(LoadState.Loading)

      expansionRepository.expansion.value = stored(expansion)
      assertThat(awaitSettledItem(this@runTest).expansion.dataOrNull).isEqualTo(expansion)
      assertThat(expansionRepository.observedKeys).containsExactly(key, key)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun saysWhyTheCatalogCannotBeAskedAndLoadsWhenItCan() {
    for ((access, notice) in blockedNotices) runTest {
      connection.access = access
      expansionRepository.expansion.value = Result.failure(IllegalStateException("$access"))

      presenter().test {
        val blocked = awaitSettledItem(this@runTest)
        assertThat(blocked.expansion).isEqualTo(LoadState.Error)
        assertThat(blocked.catalog.blocked).isEqualTo(notice)

        expansionRepository.expansion.value = stored(expansion)
        connection.access = CatalogAccess.Allowed
        assertThat(awaitSettledItem(this@runTest).expansion.dataOrNull).isEqualTo(expansion)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun inDirectModeTryingAgainCostsTheExpansionList() {
    val offline = IllegalStateException("offline")
    val stored = List(230) { catalogExpansion("base$it") }
    val about = RetryOption.Costs(3, RetryOption.Precision.About)
    val atLeast = RetryOption.Costs(1, RetryOption.Precision.AtLeast)

    assertThat(retryAfter(offline, CatalogMode.Direct, stored)).isEqualTo(about)
    assertThat(retryAfter(offline, CatalogMode.Direct, stored = null)).isEqualTo(atLeast)
    assertThat(retryAfter(offline, CatalogMode.Backend, stored)).isEqualTo(RetryOption.Free)
    assertThat(retryAfter(RequestRejectedException(), CatalogMode.Direct, stored)).isEqualTo(RetryOption.None)
  }

  private fun retryAfter(failure: Throwable, mode: CatalogMode, stored: List<Expansion>?): RetryOption {
    lateinit var retry: RetryOption
    expansionRepository.expansion.value = Result.failure(failure)
    expansionRepository.expansions.value = stored?.let { stored(it) }
    runTest {
      presenter(mode = mode).test {
        retry = awaitSettledItem(this@runTest).retry
        cancelAndIgnoreRemainingEvents()
      }
    }
    // Knowing the cost is not worth a request
    assertThat(expansionRepository.observedLists).isEmpty()
    return retry
  }

  /** Only a request that the block itself stopped cost nothing. */
  @Test
  fun inDirectModeAFailureThatWasChargedIsNotRepeatedAfterABlock() {
    for ((failure, attempts) in mapOf(
      IllegalStateException("500") to 1,
      DailyCreditLimitReachedException() to 2,
    )) runTest {
      expansionRepository.observedKeys.clear()
      connection.access = CatalogAccess.LimitReached
      expansionRepository.expansion.value = Result.failure(failure)

      presenter(mode = CatalogMode.Direct).test {
        awaitSettledItem(this@runTest)
        connection.access = CatalogAccess.Allowed
        awaitSettledItem(this@runTest)
        assertThat(expansionRepository.observedKeys.size).isEqualTo(attempts)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun inDirectModeOldCardsCanBeRefreshedForWhatTheirPagesCost() = runTest {
    expansionRepository.expansion.value = stored(expansion)
    cardRepository.listing.value =
      StoredListing(totalCount = 230, Freshness(Instant.DISTANT_PAST, staleAt = Instant.DISTANT_PAST), storedPages = 2)

    presenter(mode = CatalogMode.Direct).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.catalog.offer)
        .isEqualTo(CatalogNotice.RefreshOffered(Instant.DISTANT_PAST, CreditCosts.expansionCards(230)))

      checkNotNull(state.filterUiState).eventSink(selectCommon)
      assertThat(awaitSettledItem(this@runTest).catalog.offer?.credits).isEqualTo(2)

      state.eventSink(ExpansionDetailUiEvent.OpenDirectModeSettings)
      assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region The collection

  @Test
  fun showsTheCollectionAndFollowsIt() = runTest {
    collectionRepository.counts.value = mapOf(card.key to 3)
    collectionRepository.expansionCounts.value = mapOf(
      key to CollectedCount(cards = 1, copies = 3),
      expansionKey("base2") to CollectedCount(cards = 9, copies = 9),
    )

    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.collected).isEqualTo(mapOf(card.key to 3))
      assertThat(state.collectedCards).isEqualTo(1)

      val other = testPokemonCard("base1-5")
      collectionRepository.counts.value = mapOf(card.key to 3, other.key to 1)
      collectionRepository.expansionCounts.value = mapOf(key to CollectedCount(cards = 2, copies = 4))

      val changed = awaitSettledItem(this@runTest)
      assertThat(changed.collected).isEqualTo(mapOf(card.key to 3, other.key to 1))
      assertThat(changed.collectedCards).isEqualTo(2)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region The filter

  @Test
  fun listsTheExpansionWithoutASearch() = testState {
    assertThat(cardRepository.pagedListings).containsExactly(everyCard)
  }

  @Test
  fun aFilterSearchesTheExpansionOnlyOnceTheSheetCloses() = runTest {
    presenter().test {
      filter(FilterUiEvent.Open)
      filter(selectCommon)
      assertThat(cardRepository.pagedListings).containsExactly(everyCard)

      filter(FilterUiEvent.Close)

      assertThat(cardRepository.pagedListings).containsExactly(everyCard, search(common))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun openingAndClosingTheSheetKeepsTheCards() = runTest {
    presenter().test {
      val before = filter(FilterUiEvent.Open)
      val after = filter(FilterUiEvent.Close)

      assertThat(after.cards).isSameInstanceAs(before.cards)
      assertThat(cardRepository.pagedListings).containsExactly(everyCard)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clearingTheFilterListsTheExpansionAgain() = runTest {
    presenter().test {
      filter(selectCommon)
      filter(FilterUiEvent.Clear)

      assertThat(cardRepository.pagedListings).containsExactly(everyCard, search(common), everyCard)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun theFilterDoesNotOfferTheExpansion() = testState { state ->
    val fields = state.filterUiState().groups.flatMap { it.fields }.map { it.id }

    assertThat(fields).doesNotContain(PokemonFieldIds.EXPANSION)
    assertThat(PokemonFieldIds.RARITY in fields).isEqualTo(true)
    assertThat(state.filterUiState().isOpen).isFalse()
  }

  /** The screen reads no language setting, so it opens with Japanese switched off too. */
  @Test
  fun aJapaneseExpansionOpensByItsKey() = runTest {
    presenter(japaneseExpansion.key).test {
      awaitSettledItem(this@runTest)

      assertThat(expansionRepository.observedKeys).containsExactly(japaneseExpansion.key)
      assertThat(cardRepository.pagedListings).containsExactly(CardListing.OfExpansion(japaneseExpansion.key))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aFilterSearchesInTheLanguageOfTheExpansion() = runTest {
    val japanese = expansionKey("sv3_ja", language = "ja")

    presenter(japanese).test {
      filter(selectCommon)

      val search = cardRepository.pagedListings.last() as CardListing.Search
      assertThat(search.language).isEqualTo("ja")
      assertThat(search.query.clauses)
        .containsExactly(Clause.AnyOf(PokemonFieldIds.EXPANSION, listOf("sv3_ja")), common)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aGameWithoutASearchHasNoFilter() = runTest {
    val lorcana = ExpansionKey.of(Game.Lorcana, "en", "1")

    presenter(lorcana).test {
      assertThat(awaitSettledItem(this@runTest).filterUiState).isNull()
      assertThat(cardRepository.pagedListings).containsExactly(CardListing.OfExpansion(lorcana))
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Events

  @Test
  fun navigateBackPops() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(ExpansionDetailUiEvent.NavigateBack)

      navigator.awaitPop()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aCardOpensInThePagerOfTheExpansion() = runTest {
    presenter().test {
      awaitSettledItem(this@runTest).eventSink(ExpansionDetailUiEvent.CardSelected(card))

      assertThat(navigator.awaitNextScreen())
        .isEqualTo(CardDetailPagerScreen(PagedCards.AsExpansion(CardDetailScreen(card), key)))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aFilteredCardOpensInThePagerOfTheSearch() = runTest {
    presenter().test {
      filter(selectCommon).eventSink(ExpansionDetailUiEvent.CardSelected(card))

      val search = search(common)
      assertThat(navigator.awaitNextScreen()).isEqualTo(
        CardDetailPagerScreen(PagedCards.AsSearch(CardDetailScreen(card), Game.Pokemon, "en", search.query)),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheGridStyleSavesItAndKeepsTheCards() = runTest {
    presenter().test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(ExpansionDetailUiEvent.ChangeGridStyle(CardGridStyle.Large))

      val changed = awaitSettledItem(this@runTest)
      assertThat(changed.cardGridStyle).isEqualTo(CardGridStyle.Large)
      assertThat(changed.cards).isSameInstanceAs(state.cards)
      assertThat(settings.expansionCardGridStyle).isEqualTo(CardGridStyle.Large)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  private fun search(vararg clauses: Clause) = CardListing.Search(
    game = Game.Pokemon,
    language = "en",
    query = CardQuery(clauses = listOf(inExpansion) + clauses, sort = Sort.Number),
  )

  private fun testState(assertions: (ExpansionDetailUiState) -> Unit) = runTest {
    presenter().test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private var latest: ExpansionDetailUiState? = null

  /** Sends [event] to the newest state, and returns the one after it. */
  private suspend fun CircuitReceiveTurbine<ExpansionDetailUiState>.filter(
    event: FilterUiEvent,
  ): ExpansionDetailUiState {
    val state = latest ?: awaitItem()
    state.filterUiState().eventSink(event)
    return awaitItem().also { latest = it }
  }

  private fun ExpansionDetailUiState.filterUiState(): FilterUiState {
    assertThat(filterUiState).isNotNull()
    return checkNotNull(filterUiState)
  }
}
