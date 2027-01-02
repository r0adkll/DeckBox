package app.deckbox.infra.secrets.impl

import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.isInstanceOf
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test

class SecretStoreSelectionTest {

  private val keychain = FakeSecretStore(SecretStorageKind.MacKeychain)
  private val stores = mapOf(SecretStorageKind.MacKeychain to { keychain })

  @Test
  fun aSystemStoreIsUsedOnlyWhenTheBuildSwitchesItOn() {
    assertThat(secretStoreFor(EnabledSecretStore.named("MacKeychain"), stores)).isSameInstanceAs(keychain)
  }

  @Test
  fun everyOtherSettingKeepsSecretsForThisRunOnly() {
    for (name in listOf(null, "", "true", "WindowsProtectedFile", "ThisRunOnly")) {
      assertThat(secretStoreFor(EnabledSecretStore.named(name), stores), name).isInstanceOf<InMemorySecretStore>()
    }
  }
}
