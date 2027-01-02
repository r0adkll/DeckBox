package app.deckbox.infra.secrets.impl

import app.deckbox.core.di.AppScope
import app.deckbox.infra.secrets.SecretStore
import app.deckbox.network.direct.SecretStorageKind
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * The build setting: the operating system's store that this build may use, or null for none.
 *
 * A store is switched on only once it has been checked by hand on its system. Design 0005, section 5.
 */
class EnabledSecretStore(val kind: SecretStorageKind?) {

  companion object {
    /** From the name of a [SecretStorageKind], or null for none. The desktop app's build file refuses other names. */
    fun named(name: String?) = EnabledSecretStore(name?.let(SecretStorageKind::valueOf))
  }
}

@ContributesTo(AppScope::class)
interface SecretStoreComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideSecretStore(enabled: EnabledSecretStore): SecretStore = secretStoreFor(enabled, SystemSecretStores)
}

/**
 * None yet: macOS is #497, Windows and Linux are #499. The names of those that are here are also in the desktop app's
 * build file, which refuses any other.
 */
private val SystemSecretStores: Map<SecretStorageKind, () -> SecretStore> = emptyMap()

/** The [enabled] one of [systemStores], or a store for this run only if none is enabled. */
internal fun secretStoreFor(
  enabled: EnabledSecretStore,
  systemStores: Map<SecretStorageKind, () -> SecretStore>,
): SecretStore {
  val kind = enabled.kind ?: return InMemorySecretStore()
  val create = requireNotNull(systemStores[kind]) { "This build has no $kind store" }
  return create()
}
