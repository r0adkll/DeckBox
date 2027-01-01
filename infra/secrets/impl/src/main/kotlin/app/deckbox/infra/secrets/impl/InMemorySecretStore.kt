package app.deckbox.infra.secrets.impl

import app.deckbox.core.di.AppScope
import app.deckbox.infra.secrets.SecretStore
import app.deckbox.network.direct.SecretStorageKind
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps secrets in memory until the app quits, and never writes one to disk. Every operating system uses it until its
 * own store is switched on (#498, #499).
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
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
