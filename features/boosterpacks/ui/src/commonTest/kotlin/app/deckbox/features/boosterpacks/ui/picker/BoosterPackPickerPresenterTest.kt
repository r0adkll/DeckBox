package app.deckbox.features.boosterpacks.ui.picker

import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BoosterPackPickerScreen.Response
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.test.turbine.awaitItemMatching
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.games.Game
import app.deckbox.core.model.BoosterPack
import app.deckbox.features.boosterpacks.test.FakeBoosterPackRepository
import app.deckbox.features.boosterpacks.test.testBoosterPack
import app.deckbox.features.boosterpacks.ui.list.BoosterPackLoadState
import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class BoosterPackPickerPresenterTest {

  private val screen = BoosterPackPickerScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val repository = FakeBoosterPackRepository()
  private val presenter = BoosterPackPickerPresenter(navigator, screen, repository)

  private val pack = testBoosterPack("1")
  private val otherPack = testBoosterPack("2")

  @Test
  fun showsLoadingUntilPacksArrive() = runTest {
    presenter.test {
      assertThat(awaitItem().packLoadState).isEqualTo(BoosterPackLoadState.Loading)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun showsPacksInRepositoryOrder() = testLoaded(listOf(otherPack, pack))

  @Test
  fun showsNoPacksWhenThereAreNone() = testLoaded(emptyList())

  // `.catch { BoosterPackLoadState.Error }` never emits the error
  @Test
  fun currentBehaviour_loadFailureStaysLoading() = runTest {
    presenter.test {
      assertThat(awaitItem().packLoadState).isEqualTo(BoosterPackLoadState.Loading)
      advanceUntilIdle()
      assertThat(repository.boosterPacks.subscriptionCount.value).isEqualTo(1)

      repository.boosterPacks.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun closePopsWithoutAResult() = runTest {
    presenter.test {
      awaitItem().eventSink(BoosterPackPickerUiEvent.Close)

      assertThat(navigator.awaitPop().result).isNull()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun newPackReturnsTheNewPackResponse() = testReturns(BoosterPackPickerUiEvent.NewPackClick, Response.NewPack)

  @Test
  fun pickingAPackReturnsItsIdAndName() =
    testReturns(BoosterPackPickerUiEvent.BoosterPackClick(pack), Response.Pack(pack.id, pack.name))

  private fun testLoaded(packs: List<BoosterPack>) = runTest {
    repository.boosterPacks.value = Result.success(packs)

    presenter.test {
      val state = awaitItemMatching(
        pending = { it.packLoadState == BoosterPackLoadState.Loading },
      ) { it.packLoadState != BoosterPackLoadState.Loading }

      assertThat(state.packLoadState).isEqualTo(BoosterPackLoadState.Loaded(packs))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testReturns(event: BoosterPackPickerUiEvent, response: Response) = runTest {
    presenter.test {
      awaitItem().eventSink(event)

      assertThat(navigator.awaitNextScreen()).isEqualTo(OverlayResultScreen(response))
      cancelAndIgnoreRemainingEvents()
    }
  }
}
