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
    /** From the name of a [SecretStorageKind]. Anything else switches no store on. */
    fun named(name: String?) = EnabledSecretStore(SecretStorageKind.entries.find { it.name == name })
  }
}

@ContributesTo(AppScope::class)
interface SecretStoreComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideSecretStore(enabled: EnabledSecretStore): SecretStore = secretStoreFor(enabled, SystemSecretStores)
}

/** None yet: macOS is #497, Windows and Linux are #499. */
private val SystemSecretStores: Map<SecretStorageKind, () -> SecretStore> = emptyMap()

/** The [enabled] one of [systemStores], or a store for this run only. */
internal fun secretStoreFor(
  enabled: EnabledSecretStore,
  systemStores: Map<SecretStorageKind, () -> SecretStore>,
): SecretStore = systemStores[enabled.kind]?.invoke() ?: InMemorySecretStore()
