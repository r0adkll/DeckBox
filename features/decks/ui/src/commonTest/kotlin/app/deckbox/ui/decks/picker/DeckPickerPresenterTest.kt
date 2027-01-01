package app.deckbox.ui.decks.picker

import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen.Response
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.ui.decks.deckSummary
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest

class DeckPickerPresenterTest {

  private val screen = DeckPickerScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val repository = FakeUserDeckRepository()
  private val presenter = DeckPickerPresenter(navigator, screen, repository)

  private val deck = deckSummary("1")
  private val otherDeck = deckSummary("2")

  @Test
  fun showsLoadingUntilDecksArrive() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.isLoading).isTrue()
      assertThat(state.decks).isEmpty()
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsDecksInRepositoryOrder() = runTest {
    repository.decks.value = listOf(otherDeck, deck)

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).containsExactly(otherDeck, deck)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsNoDecksWhenThereAreNone() = runTest {
    repository.decks.value = emptyList()

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aLoadFailureIsShownAndRetryLoadsTheDecksAgain() = runTest {
    repository.decks.value = listOf(deck)
    var isBroken = true
    val flaky = object : UserDeckRepository by repository {
      override fun observeDecks(): Flow<List<DeckSummary>> =
        if (isBroken) flow { error("failed to load") } else repository.observeDecks()
    }

    DeckPickerPresenter(navigator, screen, flaky).test {
      val failed = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }
      assertThat(failed.isFailed).isTrue()
      assertThat(failed.decks).isEmpty()

      isBroken = false
      failed.eventSink(DeckPickerUiEvent.Retry)

      val loaded = awaitItemMatching(pending = { it.isFailed || it.isLoading }) { !it.isFailed && !it.isLoading }
      assertThat(loaded.decks).containsExactly(deck)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun closePopsWithoutAResult() = runTest {
    presenter.test {
      awaitItem().eventSink(DeckPickerUiEvent.Close)

      assertThat(navigator.awaitPop().result).isNull()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun newDeckReturnsTheNewDeckResponse() = runTest {
    presenter.test {
      awaitItem().eventSink(DeckPickerUiEvent.NewDeck)

      assertThat(navigator.awaitNextScreen()).isEqualTo(OverlayResultScreen(Response.NewDeck))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun listsOnlyTheDecksOfItsGame() = runTest {
    repository.decks.value = listOf(deckSummary("lorcana", game = Game.Lorcana), deck)

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).containsExactly(deck)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun pickingADeckReturnsItsIdAndName() = testPick(deck, Response.Deck("1", "Deck 1"))

  @Test
  fun pickingADeckWithoutANameReturnsNoName() = testPick(deckSummary("3", name = null), Response.Deck("3", null))

  private fun testPick(picked: DeckSummary, expected: Response) = runTest {
    presenter.test {
      awaitItem().eventSink(DeckPickerUiEvent.DeckPicked(picked))

      assertThat(navigator.awaitNextScreen()).isEqualTo(OverlayResultScreen(expected))
      cancelAndIgnoreRemainingEvents()
    }
  }
}
