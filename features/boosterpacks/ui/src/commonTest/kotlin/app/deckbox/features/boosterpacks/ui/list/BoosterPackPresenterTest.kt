package app.deckbox.features.boosterpacks.ui.list

import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository.Invocation
import app.deckbox.features.boosterpacks.ui.boosterPack
import app.deckbox.features.boosterpacks.ui.summary
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation as DeckWrite
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BoosterPackPresenterTest {

  private val screen = BoosterPackScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val repository = FakeUserBoosterPackRepository()
  private val deckRepository = FakeUserDeckRepository()
  private val settings = FakeDisplaySettings()

  // Alphabetical, creation and update orders all differ
  private val alpha = boosterPack("1", "Alpha", createdAt = day(2), updatedAt = day(4)).summary()
  private val bravo = boosterPack("2", "Bravo", createdAt = day(3), updatedAt = day(6)).summary()
  private val charlie = boosterPack("3", "Charlie", createdAt = day(1), updatedAt = day(5)).summary()
  private val packs = listOf(alpha, bravo, charlie)

  @Test
  fun showsLoadingUntilBoosterPacksArrive() = testSettled { state ->
    assertThat(state.game).isEqualTo(Game.Pokemon)
    assertThat(state.packs).isEqualTo(LoadState.Loading)
    assertThat(state.sortOption).isEqualTo(SortOption.UpdatedAt)
  }

  @Test
  fun showsOnlyThePacksOfItsGame() {
    repository.boosterPacks.value = listOf(alpha, boosterPack("4", game = Game.Lorcana).summary())
    testSettled { assertThat(it.packs.dataOrNull).isEqualTo(listOf(alpha)) }
  }

  @Test
  fun showsAnEmptyListWhenThereAreNoBoosterPacks() {
    repository.boosterPacks.value = emptyList()
    testSettled { assertThat(it.packs.dataOrNull).isEqualTo(emptyList()) }
  }

  @Test
  fun aLoadFailureIsShown() {
    val failing = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> = flow { error("failed to load") }
    }
    testSettled(failing) { assertThat(it.packs).isEqualTo(LoadState.Error) }
  }

  @Test
  fun retryLoadsThePacksAgain() = runTest {
    repository.boosterPacks.value = packs
    var isBroken = true
    val flaky = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> =
        if (isBroken) flow { error("broken") } else repository.observeBoosterPacks()
    }

    presenter(flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.packs).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(BoosterPackUiEvent.Retry)

      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(listOf(bravo, charlie, alpha))
    }
  }

  @Test
  fun followsTheRepositoryAndTheSortOption() = runTest {
    repository.boosterPacks.value = packs

    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.packs.dataOrNull).isEqualTo(listOf(bravo, charlie, alpha))

      state.eventSink(BoosterPackUiEvent.ChangeSortOption(SortOption.Alphabetically))
      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(listOf(alpha, bravo, charlie))
      assertThat(settings.boosterPackSortOrder).isEqualTo(SortOption.Alphabetically)

      state.eventSink(BoosterPackUiEvent.ChangeSortOption(SortOption.CreatedAt))
      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(listOf(charlie, alpha, bravo))

      repository.boosterPacks.value = listOf(bravo)
      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(listOf(bravo))
    }
  }

  @Test
  fun aSavedLegalityOrderIsShownAsTheDefaultOne() {
    settings.boosterPackSortOrder = SortOption.Legality
    repository.boosterPacks.value = packs
    testSettled { state ->
      assertThat(state.sortOption).isEqualTo(SortOption.UpdatedAt)
      assertThat(state.packs.dataOrNull).isEqualTo(listOf(bravo, charlie, alpha))
    }
  }

  @Test
  fun openAppSettingsNavigatesToSettings() = testEvent(BoosterPackUiEvent.OpenAppSettings) {
    assertThat(navigator.awaitNextScreen()).isInstanceOf<SettingsScreen>()
  }

  @Test
  fun createNewOpensADraft() = testEvent(BoosterPackUiEvent.CreateNew) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen(repository.draftId))
    assertThat(repository.invocations).containsExactly(Invocation.CreateDraft(Game.Pokemon))
  }

  @Test
  fun newDeckOpensADraftWithThePacksCards() = testEvent(BoosterPackUiEvent.NewDeck("1")) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen(deckRepository.draftId))
    assertThat(deckRepository.invocations).containsExactly(
      DeckWrite.CreateDraft(Game.Pokemon),
      DeckWrite.AddBoosterPack(deckRepository.draftId, "1", MAIN_BOARD),
    )
  }

  @Test
  fun clickingABoosterPackOpensIt() = testEvent(BoosterPackUiEvent.BoosterPackClick("1")) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen("1"))
  }

  @Test
  fun deleteRemovesTheBoosterPack() = testEvent(BoosterPackUiEvent.Delete("1")) {
    assertThat(repository.invocations).containsExactly(Invocation.Delete("1"))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun duplicateCopiesTheBoosterPackWithoutOpeningIt() = testEvent(BoosterPackUiEvent.Duplicate("1")) {
    assertThat(repository.invocations).containsExactly(Invocation.Duplicate("1"))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun addToDeckAddsTheBoosterPackToTheDeck() = testEvent(
    BoosterPackUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck"), packId = "1"),
  ) {
    assertThat(deckRepository.invocations).containsExactly(DeckWrite.AddBoosterPack("deck", "1", MAIN_BOARD))
    navigator.expectNoGoToEvents()
  }

  private fun presenter(repository: UserBoosterPackRepository = this.repository) =
    BoosterPackPresenter(navigator, screen, repository, deckRepository, settings)

  private fun testSettled(
    repository: UserBoosterPackRepository = this.repository,
    assertions: (BoosterPackUiState) -> Unit,
  ) = runTest {
    presenter(repository).test { assertions(awaitSettledItem(this@runTest)) }
  }

  private fun testEvent(
    event: BoosterPackUiEvent,
    assertions: suspend () -> Unit,
  ) = runTest {
    presenter().test {
      awaitItem().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun day(dayOfMonth: Int) = Instant.parse("2024-01-0${dayOfMonth}T00:00:00Z")
}
