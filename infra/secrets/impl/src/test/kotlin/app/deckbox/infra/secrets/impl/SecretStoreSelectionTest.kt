package app.deckbox.infra.secrets.impl

import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test
import kotlin.test.assertFailsWith

class SecretStoreSelectionTest {

  private val keychain = FakeSecretStore(SecretStorageKind.MacKeychain)
  private val stores = mapOf(SecretStorageKind.MacKeychain to { keychain })

  @Test
  fun aSystemStoreIsUsedOnlyWhenTheBuildSwitchesItOn() {
    assertThat(secretStoreFor(EnabledSecretStore.named("MacKeychain"), stores)).isSameInstanceAs(keychain)
  }

  @Test
  fun withoutTheSettingSecretsAreKeptForThisRunOnly() {
    assertThat(secretStoreFor(EnabledSecretStore.named(null), stores)).isInstanceOf<InMemorySecretStore>()
  }

  @Test
  fun aStoreThatDoesNotExistIsRefused() {
    for (name in listOf("", "true", "macKeychain", "WindowsProtectedFile", "ThisRunOnly")) {
      assertFailsWith<IllegalArgumentException>(name) { secretStoreFor(EnabledSecretStore.named(name), stores) }
    }
  }
}
