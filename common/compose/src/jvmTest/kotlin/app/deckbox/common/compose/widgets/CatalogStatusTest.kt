package app.deckbox.common.compose.widgets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.widgets.CatalogNotice.RefreshOffered
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.time.nowInstant
import app.deckbox.network.catalog.NoChargedFailures
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalTestApi::class)
class CatalogStatusTest {

  private val connection = FakeCatalogConnection()
  private val time = FakeFatherTime()
  private val stale = Freshness(time.nowInstant() - 3.days, 1.days)
  private val fresh = Freshness(time.nowInstant(), 1.days)

  @Test
  fun eachReasonHasItsNotice() {
    val notices = CatalogAccess.entries.map { access ->
      connection.access = access
      status().blocked
    }

    assertThat(notices)
      .isEqualTo(listOf(null, CatalogNotice.NotInBuild, CatalogNotice.NoKey, CatalogNotice.LimitReached))
  }

  @Test
  fun aRefreshIsOfferedOnlyOfStaleDataInDirectMode() {
    assertThat(status(stale).offer).isEqualTo(RefreshOffered(stale.fetchedAt, credits = 2))
    assertThat(status(fresh).offer).isNull()
    assertThat(status(null).offer).isNull()
    assertThat(status(stale, CatalogMode.Backend).offer).isNull()
  }

  @Test
  fun aRefreshIsDisabledAtTheLimitAndNotOfferedWithoutAKey() {
    connection.access = CatalogAccess.LimitReached
    assertThat(status(stale).offer).isEqualTo(RefreshOffered(stale.fetchedAt, credits = 2, isLimitReached = true))

    for (access in listOf(CatalogAccess.NoKey, CatalogAccess.NotInBuild)) {
      connection.access = access
      assertThat(status(stale).offer).isNull()
    }
  }

  @Test
  fun settingsThatAreHiddenCannotBeOpened() {
    connection.isInSettings = false

    assertThat(status().canOpenSettings).isFalse()
  }

  @Test
  fun itIsTriedAgainOnceWhenItIsNoLongerBlocked() = runComposeUiTest {
    var status by mutableStateOf(CatalogStatus())
    var tries = 0
    setContent { OnCatalogUnblocked(status) { tries++ } }
    waitForIdle()
    assertThat(tries).isEqualTo(0)

    status = CatalogStatus(CatalogNotice.NoKey)
    waitForIdle()
    status = CatalogStatus(CatalogNotice.LimitReached)
    waitForIdle()
    assertThat(tries).isEqualTo(0)

    status = CatalogStatus()
    waitForIdle()
    assertThat(tries).isEqualTo(1)
  }

  @Test
  fun aBlockThatEndsInAPauseIsNoticedAfterIt() = runComposeUiTest {
    var status by mutableStateOf(CatalogStatus(CatalogNotice.NoKey))
    var isPaused by mutableStateOf(true)
    var tries = 0
    setContent { OnCatalogUnblocked(status, isPaused) { tries++ } }
    waitForIdle()
    status = CatalogStatus()
    waitForIdle()
    assertThat(tries).isEqualTo(0)

    isPaused = false
    waitForIdle()
    assertThat(tries).isEqualTo(1)
  }

  @Test
  fun inDirectModeOnlyAUserWhoEndsTheBlockMakesItTryAgain() {
    for (mode in CatalogMode.entries) {
      connection.access = CatalogAccess.LimitReached
      val presenter = CatalogStatusPresenter(connection, mode, time, NoChargedFailures)
      var tries = 0
      runComposeUiTest {
        setContent { OnCatalogUnblocked(presenter.present()) { tries++ } }
        waitForIdle()

        connection.startNewDay()
        waitForIdle()
        assertThat(tries).isEqualTo(if (mode == CatalogMode.Direct) 0 else 1)

        connection.access = CatalogAccess.LimitReached
        waitForIdle()
        connection.access = CatalogAccess.Allowed
        waitForIdle()
        assertThat(tries).isEqualTo(if (mode == CatalogMode.Direct) 1 else 2)
      }
    }
  }

  /** As when the key is saved in settings, with the screen on the back stack. */
  @Test
  fun itIsTriedAgainWhenThatHappenedWhileTheScreenWasAway() = runComposeUiTest {
    var status = CatalogStatus(CatalogNotice.NoKey)
    var isShown by mutableStateOf(true)
    var tries = 0
    setContent {
      val backStack = rememberSaveableStateHolder()
      if (isShown) backStack.SaveableStateProvider("screen") { OnCatalogUnblocked(status) { tries++ } }
    }
    fun leaveAndComeBack() {
      isShown = false
      waitForIdle()
      isShown = true
      waitForIdle()
    }

    leaveAndComeBack()
    assertThat(tries).isEqualTo(0)

    status = CatalogStatus()
    leaveAndComeBack()
    assertThat(tries).isEqualTo(1)

    // Coming back once more is no reason
    leaveAndComeBack()
    assertThat(tries).isEqualTo(1)
  }

  private fun status(freshness: Freshness? = null, mode: CatalogMode = CatalogMode.Direct): CatalogStatus {
    lateinit var status: CatalogStatus
    runComposeUiTest {
      setContent {
        status = CatalogStatusPresenter(connection, mode, time, NoChargedFailures).present(freshness, credits = 2)
      }
      waitForIdle()
    }
    return status
  }
}
