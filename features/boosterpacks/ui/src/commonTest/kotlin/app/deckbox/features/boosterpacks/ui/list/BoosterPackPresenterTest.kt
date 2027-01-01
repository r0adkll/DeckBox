package app.deckbox.features.boosterpacks.ui.list

import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.games.Game
import app.deckbox.core.model.BoosterPack
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository.Invocation
import app.deckbox.features.boosterpacks.test.testBoosterPack
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class BoosterPackPresenterTest {

  private val screen = BoosterPackScreen(Game.Lorcana)
  private val navigator = FakeNavigator(screen)
  private val boosterPackRepository = FakeBoosterPackRepository()
  private val deckBuilderRepository = FakeDeckBuilderRepository()
  private val settings = FakeDisplaySettings()

  private val presenter = BoosterPackPresenter(
    navigator = navigator,
    screen = screen,
    boosterPackRepository = boosterPackRepository,
    deckBuilderRepository = deckBuilderRepository,
    settings = settings,
  )

  // Alphabetical, creation and update orders all differ
  private val alpha = testBoosterPack("1", name = "Alpha", createdAt = day(2), updatedAt = day(4))
  private val bravo = testBoosterPack("2", name = "Bravo", createdAt = day(3), updatedAt = day(6))
  private val charlie = testBoosterPack("3", name = "Charlie", createdAt = day(1), updatedAt = day(5))

  @Test
  fun showsLoadingUntilBoosterPacksArrive() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.game).isEqualTo(Game.Lorcana)
      assertThat(state.packState).isEqualTo(BoosterPackLoadState.Loading)
      assertThat(state.sortOption).isEqualTo(SortOption.UpdatedAt)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsBoosterPacksMostRecentlyUpdatedFirstByDefault() = runTest {
    boosterPackRepository.boosterPacks.value = Result.success(listOf(alpha, bravo, charlie))

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.packState).isEqualTo(BoosterPackLoadState.Loaded(listOf(bravo, charlie, alpha)))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsAnEmptyListWhenThereAreNoBoosterPacks() = runTest {
    boosterPackRepository.boosterPacks.value = Result.success(emptyList())

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.packState).isEqualTo(BoosterPackLoadState.Loaded(emptyList()))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun updatesWhenTheRepositoryEmitsAgain() = runTest {
    boosterPackRepository.boosterPacks.value = Result.success(listOf(alpha))

    presenter.test {
      val before = BoosterPackLoadState.Loaded(listOf(alpha))
      val after = BoosterPackLoadState.Loaded(listOf(bravo))
      awaitItemMatching(pending = { it.isLoading }) { it.packState == before }

      boosterPackRepository.boosterPacks.value = Result.success(listOf(bravo))

      awaitItemMatching(pending = { it.packState == before }) { it.packState == after }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_loadFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().packState).isEqualTo(BoosterPackLoadState.Loading)
      advanceUntilIdle()
      assertThat(boosterPackRepository.boosterPacks.subscriptionCount.value).isEqualTo(1)

      boosterPackRepository.boosterPacks.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun changeSortOptionAlphabetically() = testSortOption(
    SortOption.Alphabetically,
    packs = listOf(charlie, bravo, alpha),
    expected = listOf(alpha, bravo, charlie),
  )

  @Test
  fun currentBehaviour_changeSortOptionToCreatedAtListsOldestFirst() = testSortOption(
    SortOption.CreatedAt,
    packs = listOf(alpha, bravo, charlie),
    expected = listOf(charlie, alpha, bravo),
  )

  @Test
  fun currentBehaviour_changeSortOptionToLegalityListsIllegalPacksFirst() {
    val standard = charlie.copy(legalities = Legalities(standard = Legality.LEGAL))
    val expanded = alpha.copy(legalities = Legalities(expanded = Legality.LEGAL))
    testSortOption(
      SortOption.Legality,
      packs = listOf(standard, expanded, bravo),
      expected = listOf(bravo, expanded, standard),
    )
  }

  @Test
  fun showsTheSavedSortOption() = runTest {
    settings.boosterPackSortOrder = SortOption.Alphabetically

    presenter.test {
      awaitItemMatching(
        pending = { it.sortOption == SortOption.UpdatedAt },
      ) { it.sortOption == SortOption.Alphabetically }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun openAppSettingsNavigatesToSettings() = testEvent(BoosterPackUiEvent.OpenAppSettings) {
    assertThat(navigator.awaitNextScreen()).isInstanceOf<SettingsScreen>()
  }

  @Test
  fun createNewOpensANewSession() {
    boosterPackRepository.nextSessionId = "session"
    testEvent(BoosterPackUiEvent.CreateNew) {
      assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen("session"))
      assertThat(boosterPackRepository.invocations).containsExactly(Invocation.CreateSession)
    }
  }

  @Test
  fun newDeckOpensANewDeckSession() {
    deckBuilderRepository.nextSessionId = "session"
    testEvent(BoosterPackUiEvent.NewDeck) {
      assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("session"))
      assertThat(deckBuilderRepository.invocations)
        .containsExactly(FakeDeckBuilderRepository.Invocation.CreateSession)
    }
  }

  @Test
  fun clickingABoosterPackOpensIt() = testEvent(BoosterPackUiEvent.BoosterPackClick(alpha)) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen(alpha.id))
  }

  @Test
  fun deleteRemovesTheBoosterPack() = testEvent(BoosterPackUiEvent.Delete(alpha)) {
    assertThat(boosterPackRepository.invocations).containsExactly(Invocation.Delete(alpha.id))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun duplicateCopiesTheBoosterPackWithoutOpeningIt() = testEvent(BoosterPackUiEvent.Duplicate(alpha)) {
    assertThat(boosterPackRepository.invocations).containsExactly(Invocation.Duplicate(alpha.id))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun addToDeckAddsTheBoosterPackToTheDeck() = testEvent(
    BoosterPackUiEvent.AddToDeck(deck = DeckPickerScreen.Response.Deck("deck", "Deck"), pack = alpha),
  ) {
    assertThat(deckBuilderRepository.invocations).containsExactly(
      FakeDeckBuilderRepository.Invocation.AddBoosterPack(deckId = "deck", boosterPackId = alpha.id),
    )
    navigator.expectNoGoToEvents()
  }

  private fun testSortOption(
    sortOption: SortOption,
    packs: List<BoosterPack>,
    expected: List<BoosterPack>,
  ) = runTest {
    boosterPackRepository.boosterPacks.value = Result.success(packs)

    presenter.test {
      val loaded = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }
      loaded.eventSink(BoosterPackUiEvent.ChangeSortOption(sortOption))

      val sorted = awaitItemMatching(
        pending = { it.packState == loaded.packState },
      ) { it.sortOption == sortOption && it.packState != loaded.packState }

      assertThat(sorted.packState).isEqualTo(BoosterPackLoadState.Loaded(expected))
      assertThat(settings.boosterPackSortOrder).isEqualTo(sortOption)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    event: BoosterPackUiEvent,
    assertions: suspend () -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private val BoosterPackUiState.isLoading: Boolean
    get() = packState == BoosterPackLoadState.Loading

  private fun day(dayOfMonth: Int) = LocalDateTime(2024, 1, dayOfMonth, 0, 0)
}
