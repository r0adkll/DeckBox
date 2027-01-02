package app.deckbox.network.direct

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.infra.secrets.SecretStoreException.Reason
import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.direct.KeyCheck.FailureReason
import app.deckbox.network.direct.SecretStorageKind.MacKeychain
import app.deckbox.network.direct.SecretStorageKind.ThisRunOnly
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopScrydexCredentialStoreTest {

  private val preferences = MapSettings()
  private val keychain = FakeSecretStore(MacKeychain)

  private val checked = mutableListOf<String>()
  private var onCheck: suspend () -> KeyCheck = { valid }

  private val valid = KeyCheck.Valid(CreditUsage(used = 92, total = 5_000), Instant.parse("2027-01-02T03:14:00Z"))
  private val first = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")
  private val second = ScrydexCredentials(teamId = "fake-team-id", apiKey = "other-fake-key-9b1c")

  // For this run only

  @Test
  fun aKeyIsKeptForThisRunAndChecked() = runTest {
    val store = startApp(FakeSecretStore())
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.acceptsKeys).isTrue()

    assertThat(store.save(first)).isEqualTo(saved(valid, ThisRunOnly))

    assertThat(store.observe().value).isEqualTo(saved(valid, ThisRunOnly))
    assertThat(store.credentials()?.apiKey).isEqualTo(first.apiKey)
    assertThat(store.credentials()?.teamId).isEqualTo(first.teamId)
  }

  @Test
  fun theNextRequestHasTheNewKeyAndNoneOnceItIsRemoved() = runTest {
    val store = startApp(FakeSecretStore())
    store.save(first)
    store.save(second)
    assertThat(store.credentials()?.apiKey).isEqualTo(second.apiKey)
    assertThat(checked).containsExactly(first.apiKey, second.apiKey)

    store.remove()

    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
    assertThat(store.check()).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(checked.size, "requests").isEqualTo(2)
  }

  /** `./gradlew run` shares its preferences with the release, whose key these are about. */
  @Test
  fun theRecordsOfAnotherBuildAreNeitherReadNorChanged() = runTest {
    startApp().save(first)
    preferences.putBoolean(KEY_LEFTOVER, true)
    val before = recorded()

    val store = startApp(FakeSecretStore())
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    store.save(second)
    store.check()
    store.remove()

    assertThat(recorded()).isEqualTo(before)
  }

  @Test
  fun nothingIsRecordedOfAKeyForThisRun() = runTest {
    startApp(FakeSecretStore()).save(first)

    assertThat(preferences.keys).isEmpty()
  }

  // Checks

  @Test
  fun aKeyIsStoredBeforeItIsChecked() = runTest {
    val answer = CompletableDeferred<KeyCheck>()
    onCheck = { answer.await() }
    val store = startApp()

    val save = async { store.save(first) }
    runCurrent()
    assertThat(store.observe().value).isEqualTo(saved(KeyCheck.Checking))
    assertThat(keychain.names).isEqualTo(setOf(SECRET_NAME))

    answer.complete(KeyCheck.CreditCapReached)
    assertThat(save.await()).isEqualTo(saved(KeyCheck.CreditCapReached))
  }

  /** Once requests have the new key, and not before. */
  @Test
  fun aSavedKeyCountsBeforeItIsChecked() = runTest {
    onCheck = { awaitCancellation() }
    val store = startApp()
    assertThat(store.saves.value).isEqualTo(0)

    val save = launch { store.save(first) }
    runCurrent()
    assertThat(store.saves.value).isEqualTo(1)

    onCheck = { valid }
    store.save(first)
    assertThat(store.saves.value, "the same key").isEqualTo(2)
    save.join()

    store.check()
    store.remove()
    assertThat(store.saves.value).isEqualTo(2)
  }

  @Test
  fun aKeyThatFailsItsCheckIsKept() = runTest {
    val store = startApp()
    store.save(first)

    for (check in listOf(KeyCheck.NotAccepted, KeyCheck.Failed(FailureReason.Network))) {
      onCheck = { check }
      assertThat(store.check()).isEqualTo(saved(check))
      assertThat(store.credentials()?.apiKey).isEqualTo(first.apiKey)
      assertThat(startApp().credentials()?.apiKey, "after a restart").isEqualTo(first.apiKey)
    }
  }

  // Restarts

  @Test
  fun aRestartShowsTheHintAndReadsTheKeyOnFirstUse() = runTest {
    startApp().save(first)

    val store = startApp()

    assertThat(store.observe().value).isEqualTo(saved(valid.copy(usage = null)))
    assertThat(keychain.calls).containsExactly("put")
    repeat(2) { assertThat(store.credentials()?.apiKey).isEqualTo(first.apiKey) }
    assertThat(keychain.calls).containsExactly("put", "get")
    assertThat(store.observe().value).isEqualTo(saved(valid.copy(usage = null)))
  }

  @Test
  fun aRestartKnowsTheLastAnswerAboutTheKey() = runTest {
    val store = startApp()
    store.save(first)
    val afterRestart = mapOf(
      KeyCheck.NotAccepted to KeyCheck.NotAccepted,
      KeyCheck.CreditCapReached to KeyCheck.CreditCapReached,
      KeyCheck.Failed(FailureReason.Server) to KeyCheck.NotChecked,
    )
    for ((check, expected) in afterRestart) {
      onCheck = { check }
      store.check()
      assertThat(startApp().observe().value).isEqualTo(saved(expected))
    }
  }

  @Test
  fun onlyTheHintAndTheLastCheckAreRecorded() = runTest {
    val store = startApp()
    store.save(first)

    assertThat(recorded()).isEqualTo(
      mapOf(
        KEY_HINT to "4f2a",
        KEY_CHECK_RESULT to "valid",
        KEY_CHECKED_AT to valid.checkedAt.toEpochMilliseconds().toString(),
      ),
    )

    store.remove()
    assertThat(preferences.keys).isEmpty()
    assertThat(keychain.names).isEmpty()
  }

  @Test
  fun withoutAHintTheStoreIsNotRead() = runTest {
    preferences.putBoolean(KEY_LEFTOVER, true)
    val store = startApp()

    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
    assertThat(store.check()).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(keychain.calls).isEmpty()
  }

  @Test
  fun aKeyThatIsGoneFromTheStoreIsForgotten() = runTest {
    startApp().save(first)
    keychain.remove(SECRET_NAME)

    val store = startApp()
    assertThat(store.credentials()).isNull()

    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(preferences.keys).isEmpty()
  }

  // A key that cannot be read

  @Test
  fun anUnreadableKeyIsReadOnceAndNothingIsSent() = runTest {
    startApp().save(first)
    checked.clear()
    val reasons = mapOf(Reason.Failed to true, Reason.Unavailable to true, Reason.Damaged to false)
    for ((reason, canRetry) in reasons) {
      keychain.getFailure = reason
      val store = startApp()
      val reads = keychain.calls.size

      assertThat(store.credentials()).isNull()
      assertThat(store.check()).isEqualTo(ScrydexKeyState.Unreadable(MacKeychain, canRetry))
      assertThat(store.credentials()).isNull()

      assertThat(keychain.calls.size - reads, "reads").isEqualTo(1)
      assertThat(keychain.names).isEqualTo(setOf(SECRET_NAME))
    }
    assertThat(checked).isEmpty()
  }

  @Test
  fun aValueThatDoesNotParseIsDamaged() = runTest {
    for (value in listOf("fake-secret", "[]", "{}", """{"teamId": "fake-team-id", "apiKey": ""}""")) {
      startApp().save(first)
      keychain.put(SECRET_NAME, value)

      val store = startApp()
      assertThat(store.credentials(), value).isNull()

      assertThat(store.observe().value).isEqualTo(ScrydexKeyState.Unreadable(MacKeychain, canRetry = false))
    }
  }

  @Test
  fun tryingAgainReadsTheKeyAndAsksScrydexNothing() = runTest {
    startApp().save(first)
    checked.clear()
    keychain.getFailure = Reason.Failed
    val store = startApp()
    store.credentials()

    assertThat(store.retryRead()).isEqualTo(ScrydexKeyState.Unreadable(MacKeychain, canRetry = true))

    keychain.getFailure = null
    assertThat(store.retryRead()).isEqualTo(saved(valid.copy(usage = null)))
    assertThat(store.credentials()?.apiKey).isEqualTo(first.apiKey)
    assertThat(keychain.calls).containsExactly("put", "get", "get", "get")

    store.retryRead()
    assertThat(keychain.calls.size, "calls once it is read").isEqualTo(4)
    assertThat(checked).isEmpty()
  }

  @Test
  fun anUnreadableKeyCanBeReplacedAndRemoved() = runTest {
    startApp().save(first)
    keychain.getFailure = Reason.Damaged
    startApp().apply {
      credentials()
      assertThat(save(second)).isEqualTo(saved(valid, hint = "9b1c"))
      assertThat(credentials()?.apiKey).isEqualTo(second.apiKey)
    }
    startApp().apply {
      credentials()
      remove()
      assertThat(observe().value).isEqualTo(ScrydexKeyState.NoKey)
    }
    assertThat(keychain.names).isEmpty()
    assertThat(preferences.keys).isEmpty()
  }

  // A store that refuses

  @Test
  fun aKeyTheStoreRefusesIsKeptForThisRun() = runTest {
    for (reason in listOf(Reason.Failed, Reason.Unavailable)) {
      startApp().save(first)
      keychain.putFailure = reason
      val store = startApp()

      assertThat(store.save(second)).isEqualTo(saved(valid, ThisRunOnly, hint = "9b1c"))

      assertThat(store.credentials()?.apiKey).isEqualTo(second.apiKey)
      // The old key is gone too, so the next start does not use it
      assertThat(keychain.names).isEmpty()
      assertThat(preferences.keys).isEmpty()
      assertThat(startApp().observe().value).isEqualTo(ScrydexKeyState.NoKey)
      keychain.putFailure = null
    }
  }

  @Test
  fun aKeyThatMayStillBeThereIsMarkedAndNotRead() = runTest {
    startApp().save(first)
    keychain.putFailure = Reason.Unavailable
    keychain.removeFailure = Reason.Unavailable

    startApp().save(second)
    assertThat(preferences.keys).isEqualTo(setOf(KEY_LEFTOVER))

    val store = startApp()
    assertThat(store.credentials()).isNull()
    keychain.removeFailure = null
    store.remove()
    assertThat(keychain.names).isEmpty()
    assertThat(preferences.keys).isEmpty()
  }

  @Test
  fun aStoreThatWasNeverThereLeavesNoMark() = runTest {
    keychain.putFailure = Reason.Unavailable
    keychain.removeFailure = Reason.Unavailable

    val store = startApp()
    store.save(first)
    assertThat(preferences.keys).isEmpty()

    // So "Delete my data" cannot fail
    store.remove()
    assertThat(keychain.calls).containsExactly("put", "remove")
  }

  @Test
  fun aWriteThatMayHaveHappenedLeavesTheMark() = runTest {
    keychain.putFailure = Reason.Failed
    keychain.removeFailure = Reason.Failed

    startApp().save(first)

    assertThat(preferences.keys).isEqualTo(setOf(KEY_LEFTOVER))
  }

  @Test
  fun aKeyIsNotStoredWhenItsRecordCannotBeSaved() = runTest {
    val store = startApp(flush = { error("The disk is full") })

    assertThat(store.save(first)).isEqualTo(saved(valid, ThisRunOnly))

    assertThat(keychain.calls).containsExactly("remove")
    assertThat(preferences.keys).isEmpty()
  }

  @Test
  fun aFailedRemovalIsReportedAndTriedAgain() = runTest {
    val store = startApp()
    store.save(first)
    keychain.removeFailure = Reason.Failed

    val failure = assertFailsWith<ScrydexKeyNotDeletedException> { store.remove() }

    assertThat(failure.storage).isEqualTo(MacKeychain)
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
    assertThat(startApp().credentials(), "after a restart").isNull()

    keychain.removeFailure = null
    store.remove()
    assertThat(keychain.names).isEmpty()
    assertThat(preferences.keys).isEmpty()
  }

  @Test
  fun removingWithoutARecordLeavesTheStoreAlone() = runTest {
    startApp().remove()

    assertThat(keychain.calls).isEmpty()
  }

  /** As if the app ended after any one step: what is saved then has to say that a key is there. */
  @Test
  fun noStepLeavesAKeyWithoutARecord() = runTest {
    val disk = mutableSetOf<String>()
    fun assertRecorded(step: String) {
      val isRecorded = { keys: Set<String> -> KEY_HINT in keys || KEY_LEFTOVER in keys }
      if (keychain.names.isNotEmpty()) {
        assertThat(isRecorded(preferences.keys), "recorded after $step").isTrue()
        assertThat(isRecorded(disk), "recorded on disk after $step").isTrue()
      }
    }
    keychain.onCall = { function ->
      assertRecorded("the step before $function")
      assertThat(KEY_LEFTOVER in disk, "mark on disk before $function").isTrue()
      assertThat(KEY_HINT in disk, "hint on disk before $function").isFalse()
    }
    val store = startApp(
      settings = object : Settings by preferences {
        override fun putString(key: String, value: String) {
          preferences.putString(key, value)
          assertRecorded("$key is set")
        }

        override fun putBoolean(key: String, value: Boolean) {
          preferences.putBoolean(key, value)
          assertRecorded("$key is set")
        }

        override fun remove(key: String) {
          preferences.remove(key)
          assertRecorded("$key is removed")
        }
      },
      flush = {
        disk.clear()
        disk += preferences.keys
      },
    )

    store.save(first)
    store.save(second)
    store.remove()

    assertThat(keychain.calls).containsExactly("put", "put", "remove")
  }

  @Test
  fun aShortKeyIsNotWrittenToThePreferences() = runTest {
    val store = startApp()

    store.save(ScrydexCredentials(teamId = "fake-team-id", apiKey = "4f2a"))

    assertThat(store.observe().value).isEqualTo(saved(valid, hint = ""))
    assertThat(recorded()[KEY_HINT]).isEqualTo("")
    assertThat(startApp().credentials()?.apiKey, "after a restart").isEqualTo("4f2a")
  }

  // Order and cancellation

  @Test
  fun removingEndsACheck() = runTest {
    val store = startApp()
    val checks = listOf<suspend () -> ScrydexKeyState>({ store.save(first) }, { store.check() })
    for (check in checks) {
      onCheck = { valid }
      store.save(first)
      onCheck = { awaitCancellation() }
      val running = async { check() }
      runCurrent()
      assertThat(store.observe().value).isEqualTo(saved(KeyCheck.Checking))

      launch { store.remove() }
      runCurrent()

      assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
      assertThat(running.isCompleted).isTrue()
      assertThat(store.credentials()).isNull()
      assertThat(keychain.names).isEmpty()
      assertThat(preferences.keys).isEmpty()
    }
  }

  @Test
  fun savingEndsTheCheckOfTheKeyBefore() = runTest {
    val store = startApp()
    onCheck = { awaitCancellation() }
    val before = async { store.save(first) }
    runCurrent()

    onCheck = { KeyCheck.CreditCapReached }
    val save = async { store.save(second) }
    runCurrent()

    assertThat(before.await()).isEqualTo(saved(KeyCheck.NotChecked))
    assertThat(save.await()).isEqualTo(saved(KeyCheck.CreditCapReached, hint = "9b1c"))
    assertThat(store.observe().value).isEqualTo(save.await())
    assertThat(startApp().credentials()?.apiKey).isEqualTo(second.apiKey)
  }

  @Test
  fun aKeyThatIsAboutToBeRemovedIsNotChecked() = runTest {
    val write = CompletableDeferred<Unit>()
    keychain.onCall = { if (it == "put") write.await() }
    val store = startApp()

    val save = launch { store.save(first) }
    runCurrent()
    val remove = launch { store.remove() }
    runCurrent()
    write.complete(Unit)
    save.join()
    remove.join()

    assertThat(checked).isEmpty()
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(keychain.names).isEmpty()
  }

  /** Only a change ends a check. */
  @Test
  fun everyOtherCallWaitsForACheck() = runTest {
    val store = startApp()
    val answer = CompletableDeferred<KeyCheck>()
    onCheck = { answer.await() }
    launch { store.save(first) }
    runCurrent()

    val others = listOf(async { store.credentials() }, async { store.check() }, async { store.retryRead() })
    runCurrent()
    assertThat(others.none { it.isCompleted }).isTrue()

    answer.complete(valid)
    others.awaitAll()
    assertThat(checked.size).isEqualTo(2)
  }

  @Test
  fun aCancelledCallerCancelsNeitherTheSaveNorTheCheck() = runTest {
    val store = startApp()
    val calls = listOf<suspend () -> ScrydexKeyState>({ store.save(first) }, { store.check() })
    for (call in calls) {
      val answer = CompletableDeferred<KeyCheck>()
      onCheck = { answer.await() }
      val caller = async { call() }
      runCurrent()
      caller.cancel()
      runCurrent()
      assertThat(store.observe().value).isEqualTo(saved(KeyCheck.Checking))

      answer.complete(KeyCheck.CreditCapReached)
      runCurrent()
      assertThat(store.observe().value).isEqualTo(saved(KeyCheck.CreditCapReached))
    }
    assertThat(startApp().credentials()?.apiKey).isEqualTo(first.apiKey)
  }

  @Test
  fun aCheckThatThrowsDoesNotStayRunning() = runTest {
    for (error in listOf(NoClassDefFoundError("okhttp"), CancellationException("not ours"))) {
      val store = startApp()
      onCheck = { throw error }
      assertThat(runCatching { store.save(first) }.exceptionOrNull()?.let { it::class }).isEqualTo(error::class)
      assertThat(store.observe().value).isEqualTo(saved(KeyCheck.NotChecked))

      onCheck = { valid }
      assertThat(store.check()).isEqualTo(saved(valid))

      onCheck = { throw error }
      assertThat(runCatching { store.check() }.exceptionOrNull()?.let { it::class }).isEqualTo(error::class)
      assertThat(store.observe().value).isEqualTo(saved(valid))
      assertThat(store.credentials()?.apiKey).isEqualTo(first.apiKey)
    }
  }

  @Test
  fun aCancelledCallerDoesNotCancelTheRead() = runTest {
    startApp().save(first)
    val prompt = CompletableDeferred<Unit>()
    keychain.onCall = { prompt.await() }
    val store = startApp()

    val caller = launch { store.credentials() }
    runCurrent()
    caller.cancel()
    val next = async { store.credentials() }
    runCurrent()
    prompt.complete(Unit)

    assertThat(next.await()?.apiKey).isEqualTo(first.apiKey)
    assertThat(keychain.calls).containsExactly("put", "get")
    assertThat(store.observe().value).isEqualTo(saved(valid.copy(usage = null)))
  }

  @Test
  fun aSlowRemovalDoesNotTakeTheKeySavedAfterIt() = runTest {
    val store = startApp()
    store.save(first)
    val removal = CompletableDeferred<Unit>()
    keychain.onCall = { if (it == "remove") removal.await() }

    val remove = launch { store.remove() }
    runCurrent()
    val save = launch { store.save(second) }
    runCurrent()
    removal.complete(Unit)
    remove.join()
    save.join()

    assertThat(store.observe().value).isEqualTo(saved(valid, hint = "9b1c"))
    assertThat(startApp().credentials()?.apiKey).isEqualTo(second.apiKey)
  }

  /** The app starts, with the preferences and the stores of the runs before. */
  private fun TestScope.startApp(
    secretStore: FakeSecretStore = keychain,
    settings: Settings = preferences,
    flush: () -> Unit = {},
  ) = DesktopScrydexCredentialStore(
    secretStore = secretStore,
    checker = {
      checked += it.apiKey
      onCheck()
    },
    records = ScrydexKeyRecords(settings, flush),
    scope = backgroundScope,
    dispatchers = asTestDispatcherProvider(),
  )

  private fun recorded(): Map<String, String> = preferences.keys.associateWith { key ->
    preferences.getStringOrNull(key)
      ?: preferences.getLongOrNull(key)?.toString()
      ?: preferences.getBoolean(key, false).toString()
  }

  private fun saved(check: KeyCheck, storage: SecretStorageKind = MacKeychain, hint: String = "4f2a") =
    ScrydexKeyState.Saved(keyHint = hint, check = check, storage = storage)
}
