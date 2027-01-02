package app.deckbox.network.direct

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.time.FatherTime
import app.deckbox.infra.secrets.SecretStore
import app.deckbox.infra.secrets.SecretStoreException
import com.russhwolf.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Keeps the user's key in [secretStore], or in memory when that store refuses it. Design 0005, section 5 and
 * Appendix C.
 *
 * The secret is read on first use and then held in memory. Calls run one at a time in [scope], in the order they were
 * made, so they finish even if the caller goes away. While a check runs, the other calls wait for it.
 *
 * With a store that is for this run only, what [records] says is about the key of another build, so it is neither
 * read nor changed.
 *
 * @param scope lives as long as the app
 */
internal class DesktopScrydexCredentialStore(
  private val secretStore: SecretStore,
  private val checker: ScrydexKeyChecker,
  private val records: ScrydexKeyRecords,
  private val scope: CoroutineScope,
  private val dispatchers: DispatcherProvider,
) : ScrydexCredentialStore {

  override val acceptsKeys: Boolean = true

  private val isSystemStore = secretStore.kind != SecretStorageKind.ThisRunOnly

  private val mutex = Mutex()
  private val state = MutableStateFlow(firstState())

  // Both are used only while the mutex is held
  private var isRead = state.value == ScrydexKeyState.NoKey
  private var held: ScrydexCredentials? = null

  override fun observe(): StateFlow<ScrydexKeyState> = state.asStateFlow()

  override suspend fun credentials(): ScrydexCredentials? = inOrder { readOnce() }

  override suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState = inOrder {
    val storage = store(credentials)
    held = credentials
    isRead = true
    check(credentials, storage)
  }

  override suspend fun check(): ScrydexKeyState = inOrder {
    val credentials = readOnce()
    val saved = state.value as? ScrydexKeyState.Saved
    if (credentials != null && saved != null) check(credentials, saved.storage) else state.value
  }

  override suspend fun retryRead(): ScrydexKeyState = inOrder {
    if (state.value is ScrydexKeyState.Unreadable) read()
    state.value
  }

  override suspend fun remove() = inOrder {
    held = null
    isRead = true
    state.value = ScrydexKeyState.NoKey
    when {
      !isSystemStore -> secretStore.remove(SECRET_NAME)
      records.mayHaveKey -> {
        // Also if this cannot be saved: the next start then finds that there is no key
        records.beginChange()
        if (!removeFromStore()) throw ScrydexKeyNotDeletedException(secretStore.kind)
        records.noKeyIsStored()
      }
    }
  }

  private fun firstState(): ScrydexKeyState {
    val hint = if (isSystemStore) records.hint else null
    return if (hint == null) {
      ScrydexKeyState.NoKey
    } else {
      ScrydexKeyState.Saved(hint, records.lastCheck, secretStore.kind)
    }
  }

  /** A failed read counts too: only [retryRead] repeats it, so that the system does not prompt for each request. */
  private suspend fun readOnce(): ScrydexCredentials? {
    if (!isRead) read()
    return held
  }

  private suspend fun read() {
    isRead = true
    val secret = try {
      secretStore.get(SECRET_NAME)
    } catch (e: SecretStoreException) {
      state.value = ScrydexKeyState.Unreadable(
        storage = secretStore.kind,
        canRetry = e.reason != SecretStoreException.Reason.Damaged,
      )
      return
    }
    if (secret == null) {
      records.noKeyIsStored()
      state.value = ScrydexKeyState.NoKey
      return
    }
    val credentials = decode(secret)
    held = credentials
    state.value = if (credentials == null) {
      ScrydexKeyState.Unreadable(secretStore.kind, canRetry = false)
    } else {
      ScrydexKeyState.Saved(credentials.hint, records.lastCheck, secretStore.kind)
    }
  }

  /** @return where the key is kept now. If the system's store does not take it, that is only in memory */
  private suspend fun store(credentials: ScrydexCredentials): SecretStorageKind {
    if (!isSystemStore) {
      secretStore.put(SECRET_NAME, encode(credentials))
      return SecretStorageKind.ThisRunOnly
    }

    val mayHaveHadKey = records.mayHaveKey
    // Without a saved mark, a crash could leave a key that nothing knows about
    val isMarked = records.beginChange()
    val isUntouched = if (isMarked) {
      try {
        secretStore.put(SECRET_NAME, encode(credentials))
        records.keyIsStored(credentials.hint)
        return secretStore.kind
      } catch (e: SecretStoreException) {
        e.reason == SecretStoreException.Reason.Unavailable
      }
    } else {
      true
    }
    // What is there now is an old key, or half of a write
    if (removeFromStore() || (isUntouched && !mayHaveHadKey)) records.noKeyIsStored()
    return SecretStorageKind.ThisRunOnly
  }

  private suspend fun removeFromStore(): Boolean = try {
    secretStore.remove(SECRET_NAME)
    true
  } catch (_: SecretStoreException) {
    false
  }

  private suspend fun check(credentials: ScrydexCredentials, storage: SecretStorageKind): ScrydexKeyState {
    val checking = ScrydexKeyState.Saved(credentials.hint, KeyCheck.Checking, storage)
    state.value = checking
    val result = checker.check(credentials)
    if (storage != SecretStorageKind.ThisRunOnly) records.lastCheck = result
    return checking.copy(check = result).also { state.value = it }
  }

  /**
   * Undispatched, so that the calls wait for the mutex in the order they were made. The result travels as a value,
   * because a failed `async` would cancel a [scope] that has no supervisor.
   */
  private suspend fun <T> inOrder(call: suspend () -> T): T = scope.async(start = CoroutineStart.UNDISPATCHED) {
    runCatching { mutex.withLock { withContext(dispatchers.io) { call() } } }
  }.await().getOrThrow()
}

/** The desktop app's store, which checks a key with a request to Scrydex. */
fun desktopScrydexCredentialStore(
  secretStore: SecretStore,
  settings: Settings,
  flushSettings: () -> Unit,
  fatherTime: FatherTime,
  scope: CoroutineScope,
  dispatchers: DispatcherProvider,
): ScrydexCredentialStore = DesktopScrydexCredentialStore(
  secretStore = secretStore,
  checker = UsageKeyChecker(fatherTime),
  records = ScrydexKeyRecords(settings, flushSettings),
  scope = scope,
  dispatchers = dispatchers,
)

internal const val SECRET_NAME = "scrydex"

private const val TEAM_ID = "teamId"
private const val API_KEY = "apiKey"

private val ScrydexCredentials.hint: String get() = apiKey.takeLast(4)

private fun encode(credentials: ScrydexCredentials): String = buildJsonObject {
  put(TEAM_ID, credentials.teamId)
  put(API_KEY, credentials.apiKey)
}.toString()

/** Null for a damaged value. Its exception is dropped, because the message quotes the value. */
private fun decode(secret: String): ScrydexCredentials? {
  val json = try {
    Json.parseToJsonElement(secret) as? JsonObject
  } catch (_: SerializationException) {
    null
  }
  val teamId = (json?.get(TEAM_ID) as? JsonPrimitive)?.contentOrNull
  val apiKey = (json?.get(API_KEY) as? JsonPrimitive)?.contentOrNull
  return if (teamId.isNullOrBlank() || apiKey.isNullOrBlank()) null else ScrydexCredentials(teamId, apiKey)
}
