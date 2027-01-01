package app.deckbox.features.settings.ui

import app.deckbox.common.screens.UrlScreen
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.api.screen.SettingsScreen.Page
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.features.settings.test.FakeThemeSettings
import app.deckbox.features.settings.ui.SettingsUiEvent.ScrydexEvent
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.containsOnly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ScrydexPresenterTest {

  private val store = FakeScrydexCredentialStore(SecretStorageKind.MacKeychain)
  private val usage = FakeDirectModeUsage()
  private val navigator = FakeNavigator(SettingsScreen(Page.Scrydex))
  private val credentials = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")
  private val valid = ScrydexKeyState.Saved(
    keyHint = "4f2a",
    check = KeyCheck.Valid(usage = null, checkedAt = FakeScrydexCredentialStore.CheckedAt),
    storage = SecretStorageKind.MacKeychain,
  )
  private val unreadable = ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry = true)

  @Test
  fun startsFromTheStores() = runTest {
    store.setState(valid)
    usage.spentToday = 37

    var state: SettingsUiState? = null
    testScrydex(onState = { state = it }) {}

    assertThat(state?.scrydex)
      .isEqualTo(ScrydexSettingsInfo(key = valid, usage = DirectUsage(spentToday = 37, limit = 150)))
  }

  @Test
  fun aKeyIsSavedAndChecked() = runTest {
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }

    testScrydex { sink ->
      sink(ScrydexEvent.Save(credentials))

      assertThat(awaitInfo { it.key is ScrydexKeyState.Saved }.saving).isTrue()
      answer.complete(valid.check)
      assertThat(awaitInfo { !it.saving && it.key == valid }.missingFields).isEmpty()
      assertThat(store.credentials()).isSameInstanceAs(credentials)
      assertThat(store.saveCount).isEqualTo(1)
    }
  }

  @Test
  fun blankFieldsAreMarkedAndNothingIsSaved() = runTest {
    testScrydex { sink ->
      sink(ScrydexEvent.Save(ScrydexCredentials(teamId = " ", apiKey = "")))
      assertThat(awaitInfo { it.missingFields.size == 2 }.saving).isFalse()

      sink(ScrydexEvent.Save(ScrydexCredentials(teamId = "fake-team-id", apiKey = " ")))
      assertThat(awaitInfo { it.missingFields.size == 1 }.missingFields).containsOnly(CredentialField.ApiKey)

      sink(ScrydexEvent.Save(ScrydexCredentials(teamId = "", apiKey = "fake-api-key")))
      assertThat(awaitInfo { CredentialField.TeamId in it.missingFields }.missingFields)
        .containsOnly(CredentialField.TeamId)
      assertThat(store.saveCount).isEqualTo(0)
    }
  }

  @Test
  fun aSecondCheckDoesNotStartWhileOneRuns() = runTest {
    store.save(credentials)
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }

    testScrydex { sink ->
      repeat(2) { sink(ScrydexEvent.CheckAgain) }
      runCurrent()
      assertThat(store.checkCount).isEqualTo(1)

      answer.complete(KeyCheck.CreditCapReached)
      awaitInfo { (it.key as ScrydexKeyState.Saved).check == KeyCheck.CreditCapReached }

      sink(ScrydexEvent.CheckAgain)
      runCurrent()
      assertThat(store.checkCount).isEqualTo(2)
    }
  }

  @Test
  fun tryAgainReadsTheKeyOnceAndChecksNothing() = runTest {
    store.save(credentials)
    store.setState(unreadable)
    val read = CompletableDeferred<ScrydexKeyState>()
    store.onRetryRead = { read.await() }

    testScrydex { sink ->
      repeat(2) { sink(ScrydexEvent.TryAgain) }
      runCurrent()
      read.complete(valid)

      awaitInfo { it.key == valid }
      assertThat(store.retryReadCount).isEqualTo(1)
      assertThat(store.checkCount).isEqualTo(0)
    }
  }

  @Test
  fun aKeyIsRemoved() = runTest {
    store.save(credentials)

    testScrydex { sink ->
      sink(ScrydexEvent.RemoveKey)

      assertThat(awaitInfo { it.key == ScrydexKeyState.NoKey }.notDeletedFrom).isNull()
      assertThat(store.removeCount).isEqualTo(1)
    }
  }

  @Test
  fun aKeyThatCouldNotBeDeletedIsReportedUntilTheNextSave() = runTest {
    store.save(credentials)
    store.refusesToDelete = true

    testScrydex { sink ->
      sink(ScrydexEvent.RemoveKey)
      assertThat(awaitInfo { it.notDeletedFrom != null && it.key == ScrydexKeyState.NoKey }.notDeletedFrom)
        .isEqualTo(SecretStorageKind.MacKeychain)

      sink(ScrydexEvent.Save(credentials))
      awaitInfo { it.notDeletedFrom == null && it.key == valid }
    }
  }

  @Test
  fun theDailyLimitIsChangedAndRemoved() = runTest {
    testScrydex { sink ->
      sink(ScrydexEvent.DailyLimit(200))
      awaitInfo { it.usage.limit == 200 }
      sink(ScrydexEvent.DailyLimit(null))
      awaitInfo { it.usage.limit == null }

      assertThat(usage.dailyCreditLimit).isNull()
    }
  }

  @Test
  fun pricingOpensScrydexsPage() = runTest {
    testScrydex { sink ->
      sink(ScrydexEvent.OpenPricing)

      assertThat(navigator.awaitNextScreen()).isEqualTo(UrlScreen("https://scrydex.com/pricing"))
    }
  }

  @Test
  fun theKeyAndItsUsageAreCollectedOnlyWhileThePaneIsShown() = runTest {
    val keys = MutableStateFlow<ScrydexKeyState>(valid)
    val credits = MutableStateFlow(DirectUsage(spentToday = 0, limit = 150))
    val store = object : ScrydexCredentialStore by store {
      override fun observe(): StateFlow<ScrydexKeyState> = keys
    }
    val usage = object : DirectModeUsage by usage {
      override fun observe(): StateFlow<DirectUsage> = credits
    }

    testScrydex(SettingsScreen(), store, usage) { sink ->
      runCurrent()
      assertThat(listOf(keys, credits).map { it.subscriptionCount.value }).containsExactly(0, 0)

      sink(SettingsUiEvent.PageShown(Page.Scrydex))
      for (flow in listOf(keys, credits)) flow.subscriptionCount.first { it == 1 }

      sink(SettingsUiEvent.PageShown(Page.Games))
      for (flow in listOf(keys, credits)) flow.subscriptionCount.first { it == 0 }
    }
  }

  @Test
  fun aFailedReadIsReportedUntilTheStateChanges() = runTest {
    store.setState(unreadable)
    store.onRetryRead = { unreadable }

    testScrydex { sink ->
      sink(ScrydexEvent.TryAgain)
      assertThat(awaitInfo { it.retryFailed }.key).isEqualTo(unreadable)

      store.setState(valid)
      awaitInfo { it.key == valid && !it.retryFailed }
      store.setState(unreadable)
      assertThat(awaitInfo { it.key == unreadable }.retryFailed).isFalse()
    }
  }

  @Test
  fun aReadThatFindsADamagedKeyIsNotAFailedRetry() = runTest {
    val damaged = unreadable.copy(canRetry = false)
    store.setState(unreadable)
    store.onRetryRead = { damaged }

    testScrydex { sink ->
      sink(ScrydexEvent.TryAgain)
      assertThat(awaitInfo { it.key == damaged }.retryFailed).isFalse()
      runCurrent()
      expectNoEvents()
    }
  }

  /** Part of the no-leak test of #496, which adds the real store, its requests and its log. */
  @Test
  fun noStateAndNoEventHoldsTheKeyInItsTextForm() = runTest {
    store.refusesToDelete = true
    val events = listOf(
      ScrydexEvent.Save(ScrydexCredentials(credentials.teamId, apiKey = "")),
      ScrydexEvent.Save(ScrydexCredentials(teamId = "", credentials.apiKey)),
      ScrydexEvent.Save(credentials),
      ScrydexEvent.CheckAgain,
      ScrydexEvent.RemoveKey,
    )
    val texts = events.map { it.toString() }.toMutableSet()

    testScrydex(onState = { texts += it.toString() }) { sink ->
      for (event in events) {
        sink(event)
        awaitItem()
        runCurrent()
      }
    }

    val text = texts.joinToString("\n")
    assertThat(text).doesNotContain(credentials.apiKey)
    assertThat(text).doesNotContain(credentials.teamId)
    // What the states do hold, so they were recorded
    assertThat(text).contains("keyHint=4f2a")
    assertThat(text).contains("notDeletedFrom=MacKeychain")
  }

  private suspend fun testScrydex(
    screen: SettingsScreen = SettingsScreen(Page.Scrydex),
    store: ScrydexCredentialStore = this.store,
    usage: DirectModeUsage = this.usage,
    onState: (SettingsUiState) -> Unit = {},
    block: suspend CircuitReceiveTurbine<SettingsUiState>.(sink: (SettingsUiEvent) -> Unit) -> Unit,
  ) {
    val presenter = SettingsPresenter(
      screen = screen,
      navigator = navigator,
      capabilities = ScrydexCapabilities,
      applicationInfo = testApplicationInfo,
      settingsPanes = SettingsPanes(),
      themeSettings = FakeThemeSettings(),
      gameSettings = FakeGameSettings(),
      scrydexCredentialStore = store,
      directModeUsage = usage,
      gameDefinitions = testGameDefinitions,
    )
    presenterTestOf({ presenter.present().also(onState) }) {
      block(awaitItem().eventSink)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private suspend fun CircuitReceiveTurbine<SettingsUiState>.awaitInfo(
    predicate: (ScrydexSettingsInfo) -> Boolean,
  ): ScrydexSettingsInfo {
    while (true) {
      val info = checkNotNull(awaitItem().scrydex)
      if (predicate(info)) return info
    }
  }
}
