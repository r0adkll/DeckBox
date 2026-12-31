package app.deckbox.ui.decks.list

import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.games.Game
import app.deckbox.core.model.Deck
import app.deckbox.core.model.DeckShareAction
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.core.settings.DeckCardConfig
import app.deckbox.core.settings.DeckCardSlice
import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import app.deckbox.features.decks.api.ui.DeckExportOption
import app.deckbox.features.decks.api.ui.events.DeckCardEvent
import app.deckbox.features.decks.test.FakeDeckCardConfigurator
import app.deckbox.features.decks.test.FakeDeckRepository
import app.deckbox.features.decks.test.builder.FakeDeckBuilderRepository
import app.deckbox.features.decks.test.testDeck
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.sharing.test.FakeShareManager
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.prop
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DecksPresenterTest {

  private val screen = DecksScreen(Game.Lorcana)
  private val navigator = FakeNavigator(screen)
  private val deckRepository = FakeDeckRepository()
  private val deckBuilderRepository = FakeDeckBuilderRepository()
  private val deckCardConfigurator = FakeDeckCardConfigurator()
  private val shareManager = FakeShareManager()
  private val settings = FakeDisplaySettings()

  private val presenter = DecksPresenter(
    navigator = navigator,
    screen = screen,
    deckRepository = deckRepository,
    deckBuilderRepository = deckBuilderRepository,
    deckCardConfigurator = deckCardConfigurator,
    shareManager = shareManager,
    settings = settings,
  )

  // Alphabetical, creation and update orders all differ
  private val alpha = testDeck("1", name = "Alpha", createdAt = day(2), updatedAt = day(4))
  private val bravo = testDeck("2", name = "Bravo", createdAt = day(3), updatedAt = day(6))
  private val charlie = testDeck("3", name = "Charlie", createdAt = day(1), updatedAt = day(5))

  @Test
  fun showsLoadingUntilDecksArrive() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.isLoading).isTrue()
      assertThat(state.decks).isEmpty()
      assertThat(state.deckCardConfig).isEqualTo(DeckCardConfig.DEFAULT)
      assertThat(state.deckSortOrder).isEqualTo(SortOption.UpdatedAt)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsDecksMostRecentlyUpdatedFirstByDefault() = runTest {
    deckRepository.decks.value = Result.success(listOf(alpha, bravo, charlie))

    presenter.test {
      val state = awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks.isNotEmpty() }

      assertThat(state.isLoading).isFalse()
      assertThat(state.decks).containsExactly(bravo, charlie, alpha)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsNoDecksWhenThereAreNone() = runTest {
    deckRepository.decks.value = Result.success(emptyList())

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
      cancelAndConsumeSettledItems(this@runTest).forEach {
        assertThat(it.isLoading).isFalse()
        assertThat(it.decks).isEmpty()
      }
    }
  }

  @Test
  fun updatesWhenTheRepositoryEmitsAgain() = runTest {
    deckRepository.decks.value = Result.success(listOf(alpha))

    presenter.test {
      awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks == listOf(alpha) }

      deckRepository.decks.value = Result.success(listOf(bravo))

      awaitItemMatching(pending = { it.decks == listOf(alpha) }) { it.decks == listOf(bravo) }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_loadFailureLooksLikeAnEmptyList() = runTest {
    deckRepository.decks.value = Result.failure(IllegalStateException("failed to load"))

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changeSortOrderAlphabetically() = testSortOrder(
    SortOption.Alphabetically,
    decks = listOf(charlie, bravo, alpha),
    expected = listOf(alpha, bravo, charlie),
  )

  @Test
  fun currentBehaviour_changeSortOrderToCreatedAtListsOldestFirst() = testSortOrder(
    SortOption.CreatedAt,
    decks = listOf(alpha, bravo, charlie),
    expected = listOf(charlie, alpha, bravo),
  )

  @Test
  fun currentBehaviour_changeSortOrderToLegalityListsIllegalDecksFirst() {
    val standard = charlie.copy(legalities = Legalities(standard = Legality.LEGAL))
    val expanded = alpha.copy(legalities = Legalities(expanded = Legality.LEGAL))
    testSortOrder(
      SortOption.Legality,
      decks = listOf(standard, expanded, bravo),
      expected = listOf(bravo, expanded, standard),
    )
  }

  @Test
  fun showsTheSavedSortOrder() = runTest {
    settings.deckSortOrder = SortOption.Alphabetically

    presenter.test {
      awaitItemMatching(
        pending = { it.deckSortOrder == SortOption.UpdatedAt },
      ) { it.deckSortOrder == SortOption.Alphabetically }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsTheConfiguredDeckCard() = runTest {
    val config = DeckCardConfig(listOf(DeckCardSlice.Tags))
    deckCardConfigurator.update(config)

    presenter.test {
      awaitItemMatching(
        pending = { it.deckCardConfig == DeckCardConfig.DEFAULT },
      ) { it.deckCardConfig == config }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clickingADeckOpensIt() = testEvent(DecksUiEvent.CardEvent(alpha, DeckCardEvent.Clicked)) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen(alpha.id))
  }

  @Test
  fun createNewDeckOpensANewSession() {
    deckBuilderRepository.nextSessionId = "session"
    testEvent(DecksUiEvent.CreateNewDeck) {
      assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("session"))
      assertThat(deckBuilderRepository.invocations)
        .containsExactly(FakeDeckBuilderRepository.Invocation.CreateSession)
    }
  }

  @Test
  fun openAppSettingsNavigatesToSettings() = testEvent(DecksUiEvent.OpenAppSettings) {
    assertThat(navigator.awaitNextScreen()).isInstanceOf<SettingsScreen>()
  }

  @Test
  fun importDeckNavigatesToTheTextImporter() = testEvent(DecksUiEvent.ImportDeck) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckTextImporterScreen(Game.Lorcana))
  }

  @Test
  fun deleteRemovesTheDeck() = testEvent(DecksUiEvent.CardEvent(alpha, DeckCardEvent.Delete)) {
    assertThat(deckRepository.invocations).containsExactly(FakeDeckRepository.Invocation.Delete(alpha.id))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun duplicateCopiesTheDeckWithoutOpeningIt() = testEvent(
    DecksUiEvent.CardEvent(alpha, DeckCardEvent.Duplicate),
  ) {
    assertThat(deckRepository.invocations).containsExactly(FakeDeckRepository.Invocation.Duplicate(alpha.id))
    navigator.expectNoGoToEvents()
  }

  @Test
  fun exportAsTextSharesTheDeck() = testEvent(
    DecksUiEvent.CardEvent(alpha, DeckCardEvent.Export(DeckExportOption.Text)),
  ) {
    assertThat(shareManager.shared)
      .containsExactly(DeckShareAction(alpha, DeckShareAction.ExportType.Text))
  }

  @Test
  fun exportAsImageSharesTheDeck() = testEvent(
    DecksUiEvent.CardEvent(alpha, DeckCardEvent.Export(DeckExportOption.Image)),
  ) {
    assertThat(shareManager.shared)
      .containsExactly(DeckShareAction(alpha, DeckShareAction.ExportType.Image))
  }

  private fun testSortOrder(
    sortOrder: SortOption,
    decks: List<Deck>,
    expected: List<Deck>,
  ) = runTest {
    deckRepository.decks.value = Result.success(decks)

    presenter.test {
      val loaded = awaitItemMatching(pending = { it.decks.isEmpty() }) { it.decks.isNotEmpty() }
      loaded.eventSink(DecksUiEvent.ChangeSortOrder(sortOrder))

      val sorted = awaitItemMatching(
        pending = { it.decks == loaded.decks },
      ) { it.deckSortOrder == sortOrder && it.decks != loaded.decks }

      assertThat(sorted).prop(DecksUiState::decks).isEqualTo(expected)
      assertThat(settings.deckSortOrder).isEqualTo(sortOrder)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testEvent(
    event: DecksUiEvent,
    assertions: suspend TestScope.() -> Unit,
  ) = runTest {
    presenter.test {
      awaitItem().eventSink(event)
      advanceUntilIdle()
      assertions()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun day(dayOfMonth: Int) = LocalDateTime(2024, 1, dayOfMonth, 0, 0)
}
