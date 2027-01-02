package app.deckbox.network.direct

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.logging.Extras
import app.deckbox.core.logging.Heartwood
import app.deckbox.core.logging.LogPriority
import app.deckbox.infra.secrets.SecretStoreException
import app.deckbox.infra.secrets.test.FakeSecretStore
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.http.HttpStatusCode
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

/**
 * The key and the team id are in no log line, state, failure or preference. The requests are those of a key check.
 * #431 adds the catalog's.
 */
class ScrydexKeyLeakTest {

  private val texts = CopyOnWriteArrayList<String>()
  private val preferences = mutableMapOf<String, Any>()
  private val secretStore = FakeSecretStore(SecretStorageKind.MacKeychain)

  @Test
  fun theKeyIsNowhere() = runTest {
    // Heartwood has no way to remove one
    Heartwood.grow(Log { texts += it })
    val credentials = ScrydexCredentials(teamId = "fake-team-id-LEAK", apiKey = "fake-api-key-LEAK-4f2a")
    var answer: () -> Pair<HttpStatusCode, String> = { HttpStatusCode.OK to usage() }
    val engine = MockEngine { answer().let { (status, body) -> respond(body, status) } }
    val store = DesktopScrydexCredentialStore(
      secretStore = secretStore,
      // More than the app logs, so that the headers would be there
      checker = UsageKeyChecker(FakeFatherTime()) { scrydexHttpClient(engine, LogLevel.ALL) },
      records = ScrydexKeyRecords(MapSettings(preferences), flush = {}),
      scope = backgroundScope,
      dispatchers = asTestDispatcherProvider(),
    )

    texts += store.save(credentials).toString()
    val answers = listOf<() -> Pair<HttpStatusCode, String>>(
      { HttpStatusCode.Unauthorized to """{"error": "INVALID"}""" },
      { HttpStatusCode.InternalServerError to "" },
      { throw IOException("connection reset") },
    )
    for (next in answers) {
      answer = next
      texts += store.check().toString()
    }
    texts += store.save(ScrydexCredentials("fake-team-id-LEAK", "fake-këy-LEAK-9b1c")).toString()
    texts += store.toString()
    texts += store.credentials().toString()
    for (reason in SecretStoreException.Reason.entries) {
      secretStore.putFailure = reason
      secretStore.removeFailure = reason
      texts += store.save(credentials).toString()
      texts += runCatching { store.remove() }.exceptionOrNull()?.stackTraceToString().orEmpty()
    }
    texts += preferences.toMap().toString()

    val text = texts.joinToString("\n")
    assertThat(text).doesNotContain("LEAK")
    // What is logged of a request, so the log was recorded
    assertThat(text).contains("-> X-Api-Key: ***")
    assertThat(text).contains("-> X-Team-ID: ***")
    assertThat(text).contains("connection reset")
  }

  private class Log(private val onLine: (String) -> Unit) : Heartwood.Bark {
    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: String) =
      onLine("$tag $extras $message")
  }
}
