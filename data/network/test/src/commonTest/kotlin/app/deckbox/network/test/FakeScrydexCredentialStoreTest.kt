package app.deckbox.network.test

import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyNotDeletedException
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class FakeScrydexCredentialStoreTest {

  private val store = FakeScrydexCredentialStore()
  private val credentials = ScrydexCredentials(teamId = "fake-team-id", apiKey = "fake-api-key-4f2a")

  @Test
  fun startsWithoutAKey() = runTest {
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
    assertThat(store.check()).isEqualTo(ScrydexKeyState.NoKey)
  }

  @Test
  fun saveStoresThenChecks() = runTest {
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }

    val save = launch { store.save(credentials) }
    runCurrent()
    assertThat(store.observe().value).isEqualTo(saved(KeyCheck.Checking))

    answer.complete(KeyCheck.CreditCapReached)
    save.join()
    assertThat(store.observe().value).isEqualTo(saved(KeyCheck.CreditCapReached))
    assertThat(store.credentials()).isSameInstanceAs(credentials)
    assertThat(store.saveCount).isEqualTo(1)
    assertThat(store.saves.value).isEqualTo(1)
  }

  @Test
  fun failedCheckKeepsTheKey() = runTest {
    store.save(credentials)
    store.onCheck = { KeyCheck.Failed(KeyCheck.FailureReason.Network) }

    assertThat(store.check()).isEqualTo(saved(KeyCheck.Failed(KeyCheck.FailureReason.Network)))
    assertThat(store.credentials()).isSameInstanceAs(credentials)
    assertThat(store.checkCount).isEqualTo(1)
  }

  @Test
  fun removeForgetsTheKey() = runTest {
    store.save(credentials)

    store.remove()

    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
    assertThat(store.removeCount).isEqualTo(1)
  }

  @Test
  fun anUnreadableKeyIsNeitherGivenNorChecked() = runTest {
    store.save(credentials)
    store.setState(unreadable)

    assertThat(store.credentials()).isNull()
    assertThat(store.check()).isEqualTo(unreadable)
    assertThat(store.observe().value).isEqualTo(unreadable)
  }

  @Test
  fun readingAgainRestoresTheKeyWithItsLastCheck() = runTest {
    store.onCheck = { KeyCheck.CreditCapReached }
    store.save(credentials)
    store.setState(unreadable)
    store.onCheck = { error("Reading again asks Scrydex nothing") }

    assertThat(store.retryRead()).isEqualTo(saved(KeyCheck.CreditCapReached))
    assertThat(store.credentials()).isSameInstanceAs(credentials)
    assertThat(store.retryReadCount).isEqualTo(1)
  }

  @Test
  fun readingAgainCanFindNothingOrFailAgain() = runTest {
    store.setState(unreadable)
    store.onRetryRead = { unreadable }
    assertThat(store.retryRead()).isEqualTo(unreadable)

    store.onRetryRead = { ScrydexKeyState.NoKey }
    assertThat(store.retryRead()).isEqualTo(ScrydexKeyState.NoKey)
  }

  @Test
  fun aKeySavedOverAnUnreadableOneIsUsed() = runTest {
    store.setState(unreadable)

    store.save(credentials)

    assertThat(store.credentials()).isSameInstanceAs(credentials)
  }

  @Test
  fun aRefusedDeletionThrowsAndStillForgetsTheKey() = runTest {
    val store = FakeScrydexCredentialStore(SecretStorageKind.MacKeychain)
    store.save(credentials)
    store.refusesToDelete = true

    val failure = assertFailsWith<ScrydexKeyNotDeletedException> { store.remove() }

    assertThat(failure.storage).isEqualTo(SecretStorageKind.MacKeychain)
    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
    assertThat(store.credentials()).isNull()
  }

  @Test
  fun callsWaitForTheOneBefore() = runTest {
    val answer = CompletableDeferred<KeyCheck>()
    store.onCheck = { answer.await() }

    val save = launch { store.save(credentials) }
    val read = async { store.credentials() }
    runCurrent()
    assertThat(read.isCompleted).isFalse()

    answer.complete(KeyCheck.NotAccepted)
    save.join()
    assertThat(read.await()).isSameInstanceAs(credentials)
  }

  @Test
  fun removingDoesNotWaitForACheck() = runTest {
    store.onCheck = { awaitCancellation() }

    val save = launch { store.save(credentials) }
    runCurrent()
    store.remove()
    save.join()

    assertThat(store.observe().value).isEqualTo(ScrydexKeyState.NoKey)
  }

  @Test
  fun noTextFormHoldsTheKey() = runTest {
    val state = store.save(credentials)

    val text = "$state ${store.observe().value} ${store.credentials()} $store"

    assertThat(text).doesNotContain(credentials.apiKey)
    assertThat(text).doesNotContain(credentials.teamId)
  }

  private val unreadable = ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry = true)

  private fun saved(check: KeyCheck) =
    ScrydexKeyState.Saved(keyHint = "4f2a", check = check, storage = SecretStorageKind.ThisRunOnly)
}
