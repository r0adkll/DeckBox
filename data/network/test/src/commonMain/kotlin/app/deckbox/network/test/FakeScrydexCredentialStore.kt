package app.deckbox.network.test

import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyNotDeletedException
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory [ScrydexCredentialStore] that handles its calls one at a time, and ends a check for a [save] or a
 * [remove], as production does.
 *
 * @param storage the kind of store it says it is
 */
class FakeScrydexCredentialStore(
  private val storage: SecretStorageKind = SecretStorageKind.ThisRunOnly,
) : ScrydexCredentialStore {

  override val acceptsKeys: Boolean = true

  private val mutex = Mutex()
  private val waitingChanges = MutableStateFlow(0)
  private val state = MutableStateFlow<ScrydexKeyState>(ScrydexKeyState.NoKey)
  override val saves = MutableStateFlow(0)
  private var stored: ScrydexCredentials? = null
  private var lastCheck: KeyCheck = KeyCheck.NotChecked

  /** Answers each check. It can suspend to keep the key in [KeyCheck.Checking]. Accepts every key by default. */
  var onCheck: suspend (ScrydexCredentials) -> KeyCheck = { KeyCheck.Valid(usage = null, checkedAt = CheckedAt) }

  /**
   * Answers each [retryRead] of an unreadable key. It can suspend, as a system prompt does. By default the read works
   * and finds the last key that was saved.
   */
  var onRetryRead: suspend () -> ScrydexKeyState = {
    stored?.let { ScrydexKeyState.Saved(it.keyHint, lastCheck, storage) } ?: ScrydexKeyState.NoKey
  }

  /** Whether the system refuses to delete the key, which makes [remove] throw after it has forgotten it. */
  var refusesToDelete: Boolean = false

  /** The calls to [save], including one that is still checking. */
  var saveCount: Int = 0
    private set

  /** The calls to [check]. The check that is part of [save] is not counted. */
  var checkCount: Int = 0
    private set

  var retryReadCount: Int = 0
    private set

  var removeCount: Int = 0
    private set

  /**
   * Shows [value] without a call, for a state that is hard to reach, or one from an earlier run. While it is
   * [ScrydexKeyState.Unreadable] the key cannot be read here either.
   */
  fun setState(value: ScrydexKeyState) {
    state.value = value
  }

  override fun observe(): StateFlow<ScrydexKeyState> = state.asStateFlow()

  override suspend fun credentials(): ScrydexCredentials? = mutex.withLock { readable() }

  override suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState {
    saveCount++
    return change {
      stored = credentials
      saves.update { it + 1 }
      lastCheck = KeyCheck.NotChecked
      runCheck(credentials)
    }
  }

  override suspend fun check(): ScrydexKeyState {
    checkCount++
    return mutex.withLock { readable()?.let { runCheck(it) } ?: state.value }
  }

  override suspend fun retryRead(): ScrydexKeyState {
    retryReadCount++
    return mutex.withLock {
      if (state.value is ScrydexKeyState.Unreadable) state.value = onRetryRead()
      state.value
    }
  }

  override suspend fun remove() {
    removeCount++
    change {
      stored = null
      state.value = ScrydexKeyState.NoKey
      if (refusesToDelete) throw ScrydexKeyNotDeletedException(storage)
    }
  }

  private fun readable(): ScrydexCredentials? = stored.takeIf { state.value !is ScrydexKeyState.Unreadable }

  private suspend fun runCheck(credentials: ScrydexCredentials): ScrydexKeyState {
    val checking = ScrydexKeyState.Saved(credentials.keyHint, KeyCheck.Checking, storage)
    state.value = checking
    val answer = flow<KeyCheck?> { emit(onCheck(credentials)) }
    val change = waitingChanges.filter { it > 0 }.map { null }
    val result = merge(answer, change).first()
    if (result != null) lastCheck = result
    return checking.copy(check = lastCheck).also { state.value = it }
  }

  private suspend fun <T> change(call: suspend () -> T): T {
    waitingChanges.update { it + 1 }
    return mutex.withLock {
      waitingChanges.update { it - 1 }
      call()
    }
  }

  companion object {
    /** When the default [onCheck] says it checked. */
    val CheckedAt: Instant = Instant.parse("2027-01-01T12:00:00Z")
  }
}
