package app.deckbox.infra.secrets.impl

import app.deckbox.infra.secrets.SecretStore
import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

/** What every [SecretStore] does. Each one has a subclass. */
abstract class SecretStoreContract {

  abstract val store: SecretStore

  @Test
  fun absentSecretIsNull() = runTest {
    assertThat(store.get("scrydex")).isNull()
  }

  @Test
  fun secretIsReadBack() = runTest {
    store.put("scrydex", "fake-secret")
    store.put("other", "another-secret")

    assertThat(store.get("scrydex")).isEqualTo("fake-secret")
    assertThat(store.get("other")).isEqualTo("another-secret")
  }

  @Test
  fun laterValueReplacesTheEarlier() = runTest {
    store.put("scrydex", "fake-secret")
    store.put("scrydex", "newer-secret")

    assertThat(store.get("scrydex")).isEqualTo("newer-secret")
  }

  @Test
  fun removedSecretIsGoneAndOthersStay() = runTest {
    store.put("scrydex", "fake-secret")
    store.put("other", "another-secret")

    store.remove("scrydex")

    assertThat(store.get("scrydex")).isNull()
    assertThat(store.get("other")).isEqualTo("another-secret")
  }

  @Test
  fun removingAnAbsentSecretDoesNothing() = runTest {
    store.remove("scrydex")

    assertThat(store.get("scrydex")).isNull()
  }

  @Test
  fun textFormHidesTheSecret() = runTest {
    store.put("scrydex", "fake-secret")

    assertThat(store.toString()).doesNotContain("fake-secret")
  }
}

class InMemorySecretStoreTest : SecretStoreContract() {
  override val store = InMemorySecretStore()

  @Test
  fun saysItKeepsSecretsForThisRunOnly() {
    assertThat(store.kind).isEqualTo(SecretStorageKind.ThisRunOnly)
  }

  @Test
  fun anotherInstanceDoesNotSeeItsSecrets() = runTest {
    store.put("scrydex", "fake-secret")

    assertThat(InMemorySecretStore().get("scrydex")).isNull()
  }
}

class FakeSecretStoreTest : SecretStoreContract() {
  override val store = FakeSecretStore()
}
