package app.deckbox.ui.browse

import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.waitUntilExactlyOneExists
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.UnsupportedSearchException
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi.Call
import app.deckbox.ui.filter.sheet.FilterUiEvent
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.datetime.LocalDateTime

/** How many searches Browse makes, counted at the API under the real repository and database. */
@OptIn(ExperimentalTestApi::class)
class BrowseRequestsTest : BrowseScreenTest() {

  @Test
  fun inDirectModeABlockedSearchIsNotMadeBecauseTheDailyCountStartedAgain() = requestsTest(CatalogMode.Direct) {
    connection.access = CatalogAccess.LimitReached
    setBrowse()
    waitUntilExactlyOneExists(hasText("Today's credit limit is reached."))

    connection.startNewDay()
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    onNodeWithText("Retry · 1 credit").performClick()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun aBlockedSearchIsMadeOnceTheUserEndsTheBlock() {
    for (mode in CatalogMode.entries) {
      for (reason in CatalogAccess.entries - CatalogAccess.Allowed) {
        api.calls.clear()
        requestsTest(mode) {
          connection.access = reason
          setBrowse()
          settle()
          assertThat(api.calls.size).isEqualTo(0)

          connection.access = CatalogAccess.Allowed
          waitUntilExactlyOneExists(hasContentDescription("Charizard"))
          assertThat(api.calls.size).isEqualTo(1)
        }
      }
    }
  }

  /** It was paid for, and the block that ended is not why it failed. */
  @Test
  fun inDirectModeAFailureThatWasChargedIsRepeatedOnlyByATap() {
    for (mode in CatalogMode.entries) {
      api.calls.clear()
      requestsTest(mode) {
        api.onSearchCards = { Result.failure(IllegalStateException("500")) }
        setBrowse()
        waitUntilExactlyOneExists(hasText("Retry", substring = true))
        api.onSearchCards = { Result.success(CatalogFixtures.CardsPage.value) }

        connection.access = CatalogAccess.LimitReached
        waitUntilExactlyOneExists(hasText("Today's credit limit is reached."))
        connection.access = CatalogAccess.Allowed
        settle()

        if (mode == CatalogMode.Direct) {
          assertThat(api.calls.size).isEqualTo(1)
          onNodeWithText("Retry · 1 credit").performClick()
        }
        waitUntilExactlyOneExists(hasContentDescription("Charizard"))
        assertThat(api.calls.size).isEqualTo(2)
      }
    }
  }

  /** In Browse and in the picker of a deck. */
  @Test
  fun inDirectModeAFailureThatWasPaidForIsSentAgainOnlyByATap() {
    for (screen in listOf(BrowseScreen(Game.Pokemon), BrowseScreen(Game.Pokemon, deckId = "deck"))) {
      api.calls.clear()
      api.forgotten.clear()
      requestsTest(CatalogMode.Direct, screen) {
        api.remembersFailures = true
        api.onSearchCards = { Result.failure(IllegalStateException("500")) }
        setBrowse()
        waitUntilExactlyOneExists(hasText("Retry · 1 credit"), TIMEOUT)
        api.onSearchCards = { Result.success(CatalogFixtures.CardsPage.value) }

        reopen()
        waitUntilExactlyOneExists(hasText("Retry · 1 credit"), TIMEOUT)
        settle()
        assertThat(api.calls.size).isEqualTo(1)
        assertThat(api.forgotten).isEmpty()

        onNodeWithText("Retry · 1 credit").performClick()
        waitUntilExactlyOneExists(hasContentDescription("Charizard"), TIMEOUT)
        settle()
        assertThat(api.calls.size).isEqualTo(2)
        assertThat(api.forgotten.size).isEqualTo(1)
      }
    }
  }

  @Test
  fun inDirectModeALaterPageThatFailedIsSentAgainOnlyByATap() {
    pageCount = 2
    requestsTest(CatalogMode.Direct) {
      api.remembersFailures = true
      api.onSearchCards = { if (it.query.page == 2) Result.failure(IllegalStateException("500")) else answer(it) }
      setBrowse()
      scrollToRetry()
      api.onSearchCards = { answer(it) }

      reopen()
      scrollToRetry()
      settle()
      assertThat(pages()).containsExactly(1, 2)

      onNodeWithText("Retry · 1 credit").performScrollTo().performClick()
      waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 3 }
      settle()
      assertThat(pages()).containsExactly(1, 2, 2)
      assertThat(api.forgotten.size).isEqualTo(1)
    }
  }

  @Test
  fun inDirectModeARefreshThatFailedIsSentAgainByATap() = requestsTest(CatalogMode.Direct) {
    api.remembersFailures = true
    setBrowse()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"), TIMEOUT)
    time.now = LocalDateTime(2040, 1, 1, 0, 0)
    api.onSearchCards = { Result.failure(IllegalStateException("500")) }
    reopen()
    waitUntilExactlyOneExists(hasText("Refresh · 1 credit"), TIMEOUT)

    onNodeWithText("Refresh · 1 credit").performClick()
    waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 2 }
    settle()
    onNode(hasText("1 credit", substring = true)).performClick()
    waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 3 }
    assertThat(api.forgotten.size).isEqualTo(1)

    // The failure is gone from the screen, and the offer is not
    reopen()
    waitUntilExactlyOneExists(hasText("Refresh · 1 credit"), TIMEOUT)
    settle()
    assertThat(api.calls.size).isEqualTo(3)
    onNodeWithText("Refresh · 1 credit").performClick()
    waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 4 }
  }

  @Test
  fun aSearchThatCannotSucceedIsNeverRepeated() = requestsTest(CatalogMode.Direct) {
    api.onSearchCards = { Result.failure(UnsupportedSearchException()) }
    setBrowse()
    val message = "DeckBox cannot make this search. Change the text or the filters."
    waitUntilExactlyOneExists(hasText(message))

    // A key or a higher limit would not help
    connection.access = CatalogAccess.LimitReached
    settle()
    onNodeWithText(message).assertExists()
    connection.access = CatalogAccess.Allowed
    settle()

    onNodeWithText(message).assertExists()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun inDirectModeARefreshThatTheLimitStoppedIsNotRepeated() = requestsTest(CatalogMode.Direct) {
    setBrowse()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    time.now = LocalDateTime(2040, 1, 1, 0, 0)
    connection.access = CatalogAccess.NoKey
    connection.access = CatalogAccess.Allowed
    waitUntilExactlyOneExists(hasText("Refresh · 1 credit"))
    api.onSearchCards = {
      connection.access = CatalogAccess.LimitReached
      Result.failure(IllegalStateException("limit"))
    }
    onNodeWithText("Refresh · 1 credit").performClick()
    waitUntil { api.calls.size == 2 }
    settle()

    connection.access = CatalogAccess.Allowed
    settle()

    assertThat(api.calls.size).isEqualTo(2)
  }

  // region Removing filters, in direct mode

  @Test
  fun chipsRemovedQuicklyAreOneSearch() = filteredTest(common, rare, holo) {
    for (rarity in listOf("Common", "Rare", "Rare Holo")) {
      remove("Rarity: $rarity")
      pass(400)
    }
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    pass(PAUSE)
    awaitResults("all")
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun chipsRemovedSlowlyAreASearchEach() = filteredTest(common, rare) {
    remove("Rarity: Common")
    pass(PAUSE)
    awaitResults("Rare")
    assertThat(api.calls.size).isEqualTo(1)

    remove("Rarity: Rare")
    pass(PAUSE)
    awaitResults("all")
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun textTypedJustBeforeIsInTheSameSearch() = filteredTest(common) {
    type("char")
    pass(400)
    remove("Rarity: Common")
    pass(400)
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    pass(PAUSE)
    awaitResults("char")
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun clearingTheTextEndsThePause() = filteredTest(common, rare) {
    type("char")
    pass(PAUSE)
    awaitResults("char Common Rare")
    api.calls.clear()
    remove("Rarity: Common")
    pass(100)

    state.eventSink(BrowseUiEvent.SearchCleared)
    pass(50)
    awaitCall()
    awaitResults("Rare")
    pass(PAUSE)
    settle()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun aChangeOfLanguageEndsThePauseWithoutTheOldExpansions() {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    filteredTest(common, rare, PokemonFieldIds.EXPANSION to "sv3") {
      remove("Rarity: Common")
      pass(100)

      state.eventSink(BrowseUiEvent.LanguageChanged("ja"))
      pass(50)
      awaitCall()
      awaitResults("Rare")
      pass(PAUSE)
      settle()
      assertThat(api.calls.size).isEqualTo(1)
      assertThat((api.calls.single() as Call.SearchCards).language).isEqualTo("ja")
    }
  }

  @Test
  fun theOpenSheetHoldsThePauseAndClosingItIsOneSearch() = filteredTest(common, rare) {
    remove("Rarity: Common")
    pass(100)
    state.filterUiState.eventSink(FilterUiEvent.Open)
    pass(PAUSE * 3)
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    select(rare, holo)
    state.filterUiState.eventSink(FilterUiEvent.Close)
    pass(50)
    awaitCall()
    awaitResults("Rare Rare Holo")
    pass(PAUSE)
    settle()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun closingAnUnchangedSheetIsNoSearch() = filteredTest(common) {
    state.filterUiState.eventSink(FilterUiEvent.Open)
    pass(PAUSE)
    state.filterUiState.eventSink(FilterUiEvent.Close)
    pass(PAUSE)
    settle()
    assertThat(api.calls.size).isEqualTo(0)
  }

  @Test
  fun aStoredSearchIsFree() = filteredTest(common, rare) {
    remove("Rarity: Common")
    pass(PAUSE)
    awaitResults("Rare")
    assertThat(api.calls.size).isEqualTo(1)

    filterInSheet(common, rare)
    awaitResults("Common Rare")
    remove("Rarity: Common")
    pass(PAUSE)
    awaitResults("Rare")
    settle()
    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun undoWithinThePauseIsFree() = filteredTest(common, rare) {
    onNodeWithText("Clear all").performClick()
    pass(200)
    onNodeWithText("Undo").performClick()
    pass(PAUSE * 2)
    settle()

    onNodeWithContentDescription("Remove filter: Rarity: Common").assertExists()
    onNodeWithContentDescription("Common Rare 1").assertExists()
    assertThat(api.calls.size).isEqualTo(0)
  }

  @Test
  fun nothingIsSentWithoutAKeyOrAtTheLimit() {
    for ((access, notice) in mapOf(
      CatalogAccess.NoKey to "Connect Scrydex to browse cards.",
      CatalogAccess.LimitReached to "Today's credit limit is reached.",
    )) {
      filteredTest(common) {
        connection.access = access
        remove("Rarity: Common")
        pass(PAUSE)
        mainClock.autoAdvance = true
        waitUntilExactlyOneExists(hasText(notice), TIMEOUT)
        assertThat(api.calls.size).isEqualTo(0)
      }
    }
  }

  @Test
  fun aRestoredExpansionFilterIsNotLookedUp() {
    val before = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
    var saved = emptyMap<String, List<Any?>>()
    filteredTest(PokemonFieldIds.EXPANSION to "sv3", registry = before) {
      saved = before.performSave()
      // The sheet was opened to choose it
      expansions.observedLists.clear()
      // The same database, and another screen over it
      isShown = false
      pass(50)
      registry = SaveableStateRegistry(restoredValues = saved, canBeSaved = { true })
      isShown = true
      pass(50)

      awaitResults("sv3")
      pass(PAUSE)
      settle()
      onNodeWithContentDescription("Remove filter: Expansion: sv3").assertExists()
      assertThat(api.calls.size).isEqualTo(0)
      assertThat(expansions.observedLists).isEmpty()
      assertThat(expansions.refreshes).isEmpty()
    }
  }

  /** The search that was left paid for nothing, because its answer was never stored. */
  @Test
  fun aFilterPutBackWhileItsSearchWasLoadingIsOneMore() = filteredTest(common) {
    val gate = CompletableDeferred<Unit>()
    api.onSearchCards = { call ->
      if (nameOf(call) == "Rare") gate.await()
      answer(call)
    }
    filterInSheet(rare)
    waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 1 }

    remove("Rarity: Rare")
    pass(PAUSE)
    awaitResults("all")
    assertThat(api.calls.size).isEqualTo(2)

    gate.complete(Unit)
    filterInSheet(rare)
    awaitResults("Rare")
    assertThat(api.calls.size).isEqualTo(3)
  }

  // endregion

  // region The old results in the pause, in direct mode

  /** Each begins a pause and ends it with the same search as before. */
  private val pauses: List<Pair<ComposeUiTest.() -> Unit, ComposeUiTest.() -> Unit>> = listOf(
    Pair({ onNodeWithText("Clear all").performClick() }, { onNodeWithText("Undo").performClick() }),
    Pair({ type("char") }, { type("") }),
  )

  @Test
  fun scrollingInThePauseLoadsNoFurtherPage() {
    for ((begin, end) in pauses) {
      pageCount = 2
      filteredTest(common, rare) {
        begin()
        pass(50)
        onNode(hasScrollToIndexAction()).performScrollToIndex(99)
        pass(100)
        settle()
        onNodeWithContentDescription("Common Rare 100").assertExists()
        assertThat(api.calls.size).isEqualTo(0)

        // The same search goes on where the user is
        end()
        pass(50)
        waitUntil(timeoutMillis = TIMEOUT) { api.calls.size > 0 }
        pass(PAUSE)
        settle()
        assertThat(api.calls.map { (it as Call.SearchCards).query.page }).containsExactly(2)
      }
    }
  }

  @Test
  fun refreshDoesNothingInThePause() {
    for ((begin, end) in pauses) {
      time.now = LocalDateTime(2023, 1, 1, 0, 0)
      filteredTest(common, rare) {
        filterInSheet(rare)
        awaitResults("Rare")
        time.now = LocalDateTime(2040, 1, 1, 0, 0)
        filterInSheet(common, rare)
        awaitText("Refresh · 1 credit")
        api.calls.clear()
        begin()
        pass(50)
        onNodeWithText("Refresh · 1 credit").performClick()
        pass(100)
        settle()
        assertThat(api.calls.size).isEqualTo(0)

        end()
        pass(PAUSE)
        onNodeWithText("Refresh · 1 credit").performClick()
        pass(50)
        waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 1 }
      }
    }
  }

  @Test
  fun retryDoesNothingInThePause() {
    for ((begin, end) in pauses) {
      filteredTest(common) {
        api.onSearchCards = { Result.failure(IllegalStateException("offline")) }
        filterInSheet(common, rare)
        awaitText("Retry · 1 credit")
        assertThat(api.calls.size).isEqualTo(1)
        begin()
        pass(50)
        onNodeWithText("Retry · 1 credit").performClick()
        pass(100)
        settle()
        assertThat(api.calls.size).isEqualTo(1)

        end()
        pass(PAUSE)
        onNodeWithText("Retry · 1 credit").performClick()
        pass(50)
        waitUntil(timeoutMillis = TIMEOUT) { api.calls.size == 2 }
      }
    }
  }

  /** A block that the user ends would make the failed search again, which is the one they have left. */
  @Test
  fun aBlockThatEndsInThePauseIsOneSearch() = filteredTest(common, rare) {
    connection.access = CatalogAccess.NoKey
    remove("Rarity: Rare")
    pass(PAUSE)
    awaitText("Connect Scrydex to browse cards.")

    remove("Rarity: Common")
    pass(50)
    connection.access = CatalogAccess.Allowed
    pass(100)
    settle()
    assertThat(api.calls.size).isEqualTo(0)

    pass(PAUSE)
    awaitResults("all")
    settle()
    assertThat(api.calls.size).isEqualTo(1)
  }

  // endregion

  private fun pages() = api.calls.map { (it as Call.SearchCards).query.page }

  private fun ComposeUiTest.scrollToRetry() {
    waitUntilExactlyOneExists(hasContentDescription("all 1"), TIMEOUT)
    onNode(hasScrollToIndexAction()).performScrollToIndex(99)
    waitUntilExactlyOneExists(hasText("Retry · 1 credit"), TIMEOUT)
  }

  /** Opens the screen anew, without anything that it had kept. */
  private fun ComposeUiTest.reopen() {
    isShown = false
    waitForIdle()
    isShown = true
    waitForIdle()
  }

  /** A request that is made without any more time on the clock. */
  private fun ComposeUiTest.awaitCall() = waitUntil(timeoutMillis = TIMEOUT) { api.calls.isNotEmpty() }
}
