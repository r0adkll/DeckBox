package app.deckbox.infra.secrets.impl

import app.deckbox.infra.secrets.SecretStore
import app.deckbox.network.direct.SecretStorageKind
import java.util.concurrent.ConcurrentHashMap

/** Keeps secrets in memory until the app quits, and never writes one to disk. */
class InMemorySecretStore : SecretStore {

  private val secrets = ConcurrentHashMap<String, String>()

  override val kind: SecretStorageKind = SecretStorageKind.ThisRunOnly

  override suspend fun get(name: String): String? = secrets[name]

  override suspend fun put(name: String, value: String) {
    secrets[name] = value
  }

  override suspend fun remove(name: String) {
    secrets.remove(name)
  }
}
