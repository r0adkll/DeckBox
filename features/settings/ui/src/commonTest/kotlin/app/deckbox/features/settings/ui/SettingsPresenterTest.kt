package app.deckbox.features.settings.ui

import app.cash.burst.Burst
import app.deckbox.common.screens.RootScreen
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.presenterTestOf
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

@Burst
class SettingsPresenterTest {

  enum class Build(val capabilities: SettingsCapabilities, internal val panes: List<SettingsPane>) {
    MobileWithBackend(capabilities(DataSource.Backend("host"), keyEntry = false), listOf(LightPane)),
    DesktopDirect(capabilities(DataSource.Direct, keyEntry = true), listOf(LightPane, DarkPane)),
    AndroidDebugDirect(capabilities(DataSource.Direct, keyEntry = false), listOf(LightPane)),
  }

  private val root = RootScreen()
  private val navigator = FakeNavigator(root, SettingsScreen())

  @Test
  fun listsThePanesTheBuildSupportsInOrder(build: Build) = runTest {
    presenter(build.capabilities).test {
      val state = awaitItem()

      assertThat(state.panes).isEqualTo(build.panes)
      assertThat(state.applicationInfo).isEqualTo(testApplicationInfo)
    }
  }

  @Test
  fun theAppHasNoPanesYet(build: Build) {
    assertThat(SettingsPanes().availableIn(build.capabilities)).isEmpty()
  }

  @Test
  fun paneClickOpensItsPage() = runTest {
    presenter().test {
      awaitItem().eventSink(SettingsUiEvent.PaneClick(DarkPane))

      assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(Page.Scrydex))
    }
  }

  @Test
  fun backPopsOnePage() = runTest {
    navigator.goTo(SettingsScreen(Page.Games))

    presenter().test {
      awaitItem().eventSink(SettingsUiEvent.Back)

      assertThat(navigator.awaitPop().poppedScreen).isEqualTo(SettingsScreen(Page.Games))
      assertThat(navigator.peekBackStack()).containsExactly(SettingsScreen(), root)
    }
  }

  @Test
  fun closePopsEverySettingsPage() = runTest {
    navigator.goTo(SettingsScreen(Page.Games))

    presenter().test {
      awaitItem().eventSink(SettingsUiEvent.Close)

      assertThat(navigator.peekBackStack()).containsExactly(root)
    }
  }

  @Test
  fun aFlowIsCollectedOnlyWhileItsPageIsShown() = runTest {
    val shownPage = ShownPage(Page.Root)
    val sizes = MutableStateFlow(1)

    presenterTestOf({ SizesState(shownPage.collectWhileShown(Page.Data, initial = 0) { sizes }.value) }) {
      assertThat(awaitItem().size).isEqualTo(0)
      assertThat(sizes.subscriptionCount.value).isEqualTo(0)

      shownPage.page = Page.Data
      assertThat(awaitItem().size).isEqualTo(1)

      shownPage.page = Page.Games
      sizes.subscriptionCount.first { it == 0 }
      sizes.value = 2

      shownPage.page = Page.Data
      assertThat(awaitItem().size).isEqualTo(2)
    }
  }

  private data class SizesState(val size: Int) : CircuitUiState

  private fun presenter(capabilities: SettingsCapabilities = Build.DesktopDirect.capabilities) = SettingsPresenter(
    screen = SettingsScreen(),
    navigator = navigator,
    capabilities = capabilities,
    applicationInfo = testApplicationInfo,
    settingsPanes = testPanes,
  )
}

private fun capabilities(dataSource: DataSource, keyEntry: Boolean) = SettingsCapabilities(
  dynamicColor = false,
  dataSource = dataSource,
  keyEntry = keyEntry,
  shareExport = false,
)
