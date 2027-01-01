package app.deckbox.ui.decks.picker

import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen.Response
import app.deckbox.features.decks.test.FakeDeckRepository
import app.deckbox.features.decks.test.testDeck
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class DeckPickerPresenterTest {

  private val navigator = FakeNavigator(DeckPickerScreen(Game.Pokemon))
  private val repository = FakeDeckRepository()
  private val presenter = DeckPickerPresenter(navigator, repository)

  private val deck = testDeck("1")
  private val otherDeck = testDeck("2")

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
    repository.decks.value = Result.success(listOf(otherDeck, deck))

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).containsExactly(otherDeck, deck)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsNoDecksWhenThereAreNone() = runTest {
    repository.decks.value = Result.success(emptyList())

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun currentBehaviour_loadFailureLooksLikeAnEmptyList() = runTest {
    repository.decks.value = Result.failure(IllegalStateException("failed to load"))

    presenter.test {
      val state = awaitItemMatching(pending = { it.isLoading }) { !it.isLoading }

      assertThat(state.decks).isEmpty()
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
  fun pickingADeckReturnsItsIdAndName() = runTest {
    presenter.test {
      awaitItem().eventSink(DeckPickerUiEvent.DeckPicked(deck))

      assertThat(navigator.awaitNextScreen()).isEqualTo(OverlayResultScreen(Response.Deck(deck.id, deck.name)))
      cancelAndIgnoreRemainingEvents()
    }
  }
}
