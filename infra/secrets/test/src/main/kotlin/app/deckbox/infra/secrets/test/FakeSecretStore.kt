package app.deckbox.infra.secrets.test

import app.deckbox.infra.secrets.SecretStore
import app.deckbox.infra.secrets.SecretStoreException
import app.deckbox.network.direct.SecretStorageKind

/** In-memory [SecretStore] that can say it is any [kind], and can fail. */
class FakeSecretStore(
  override val kind: SecretStorageKind = SecretStorageKind.ThisRunOnly,
) : SecretStore {

  private val secrets = mutableMapOf<String, String>()

  /** The names of the secrets it holds. */
  val names: Set<String> get() = secrets.keys.toSet()

  /** Makes the calls of one function fail, with nothing read or changed. */
  var getFailure: SecretStoreException.Reason? = null
  var putFailure: SecretStoreException.Reason? = null
  var removeFailure: SecretStoreException.Reason? = null

  /** Runs at the start of each call with the function's name. It can suspend, as a system prompt does. */
  var onCall: suspend (function: String) -> Unit = {}

  /** The functions that were called, in order. */
  val calls: List<String> get() = recordedCalls.toList()
  private val recordedCalls = mutableListOf<String>()

  override suspend fun get(name: String): String? {
    begin("get", getFailure)
    return secrets[name]
  }

  override suspend fun put(name: String, value: String) {
    begin("put", putFailure)
    secrets[name] = value
  }

  override suspend fun remove(name: String) {
    begin("remove", removeFailure)
    secrets.remove(name)
  }

  private suspend fun begin(function: String, failure: SecretStoreException.Reason?) {
    recordedCalls += function
    onCall(function)
    if (failure != null) throw SecretStoreException(kind, failure)
  }
}
