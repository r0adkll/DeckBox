package app.deckbox.features.boosterpacks.ui.picker

import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BoosterPackPickerScreen.Response
import app.deckbox.common.screens.OverlayResultScreen
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.boosterpacks.ui.boosterPack
import app.deckbox.features.boosterpacks.ui.summary
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest

class BoosterPackPickerPresenterTest {

  private val screen = BoosterPackPickerScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val repository = FakeUserBoosterPackRepository()

  private val pack = boosterPack("1")
  private val unnamed = boosterPack("2", name = null)

  @Test
  fun showsLoadingUntilPacksArrive() = runTest {
    presenter().test {
      assertThat(awaitSettledItem(this@runTest).packs).isEqualTo(LoadState.Loading)
    }
  }

  @Test
  fun showsThePacksOfItsGameInRepositoryOrder() = testLoaded(
    packs = listOf(unnamed.summary(), boosterPack("3", game = Game.Lorcana).summary(), pack.summary()),
    expected = listOf(unnamed.summary(), pack.summary()),
  )

  @Test
  fun showsNoPacksWhenThereAreNone() = testLoaded(emptyList(), emptyList())

  @Test
  fun aLoadFailureIsShown() = runTest {
    val failing = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> = flow { error("failed to load") }
    }
    presenter(failing).test {
      assertThat(awaitSettledItem(this@runTest).packs).isEqualTo(LoadState.Error)
    }
  }

  @Test
  fun retryLoadsThePacksAgain() = runTest {
    repository.boosterPacks.value = listOf(pack.summary())
    var isBroken = true
    val flaky = object : UserBoosterPackRepository by repository {
      override fun observeBoosterPacks(): Flow<List<BoosterPackSummary>> =
        if (isBroken) flow { error("broken") } else repository.observeBoosterPacks()
    }

    presenter(flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.packs).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(BoosterPackPickerUiEvent.Retry)

      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(listOf(pack.summary()))
    }
  }

  @Test
  fun closePopsWithoutAResult() = runTest {
    presenter().test {
      awaitItem().eventSink(BoosterPackPickerUiEvent.Close)

      assertThat(navigator.awaitPop().result).isNull()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun newPackReturnsTheNewPackResponse() = testReturns(BoosterPackPickerUiEvent.NewPackClick, Response.NewPack)

  @Test
  fun pickingAPackReturnsItsIdAndName() {
    testReturns(BoosterPackPickerUiEvent.BoosterPackClick(pack), Response.Pack("1", "Pack 1"))
    testReturns(BoosterPackPickerUiEvent.BoosterPackClick(unnamed), Response.Pack("2", null))
  }

  private fun presenter(repository: UserBoosterPackRepository = this.repository) =
    BoosterPackPickerPresenter(navigator, screen, repository)

  private fun testLoaded(packs: List<BoosterPackSummary>, expected: List<BoosterPackSummary>) = runTest {
    repository.boosterPacks.value = packs

    presenter().test {
      assertThat(awaitSettledItem(this@runTest).packs.dataOrNull).isEqualTo(expected)
    }
  }

  private fun testReturns(event: BoosterPackPickerUiEvent, response: Response) = runTest {
    presenter().test {
      awaitItem().eventSink(event)

      assertThat(navigator.awaitNextScreen()).isEqualTo(OverlayResultScreen(response))
      cancelAndIgnoreRemainingEvents()
    }
  }
}
