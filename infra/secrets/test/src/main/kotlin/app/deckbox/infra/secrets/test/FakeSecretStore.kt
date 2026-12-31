package app.deckbox.infra.secrets.test

import app.deckbox.infra.secrets.SecretStore
import app.deckbox.network.direct.SecretStorageKind

/** In-memory [SecretStore] that can say it is any [kind]. */
class FakeSecretStore(
  override var kind: SecretStorageKind = SecretStorageKind.ThisRunOnly,
) : SecretStore {

  private val secrets = mutableMapOf<String, String>()

  /** The names of the secrets it holds. */
  val names: Set<String> get() = secrets.keys.toSet()

  override suspend fun get(name: String): String? = secrets[name]

  override suspend fun put(name: String, value: String) {
    secrets[name] = value
  }

  override suspend fun remove(name: String) {
    secrets.remove(name)
  }
}
