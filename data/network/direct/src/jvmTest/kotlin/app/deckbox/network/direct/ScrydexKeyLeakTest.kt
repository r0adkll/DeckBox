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
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.http.HttpStatusCode
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.PrintStream
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * The key and the team id are in no log line, output, state, failure or preference. The requests are those of a key
 * check. #431 adds the catalog's.
 */
class ScrydexKeyLeakTest {

  private val texts = CopyOnWriteArrayList<String>()
  private val preferences = mutableMapOf<String, Any>()
  private val secretStore = FakeSecretStore(SecretStorageKind.MacKeychain)
  private val credentials = ScrydexCredentials(teamId = "fake-team-id-LEAK", apiKey = "fake-api-key-LEAK-4f2a")

  private val output = ByteArrayOutputStream()
  private val systemOut = System.out
  private val systemErr = System.err

  @BeforeTest
  fun record() {
    // Heartwood has no way to remove one
    Heartwood.grow(Log { texts += it })
    PrintStream(output, true).let {
      System.setOut(it)
      System.setErr(it)
    }
  }

  @AfterTest
  fun stopRecording() {
    System.setOut(systemOut)
    System.setErr(systemErr)
  }

  @Test
  fun theKeyIsNowhere() = runTest {
    var answer: () -> Pair<HttpStatusCode, String> = { HttpStatusCode.OK to usage() }
    val engine = MockEngine { answer().let { (status, body) -> respond(body, status) } }
    // More than the app logs, so that the headers would be there
    val store = startApp { scrydexHttpClient(engine, LogLevel.ALL) }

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
    texts += store.toString()
    texts += store.credentials().toString()
    for (reason in SecretStoreException.Reason.entries) {
      secretStore.putFailure = reason
      secretStore.removeFailure = reason
      texts += store.save(credentials).toString()
      texts += runCatching { store.remove() }.exceptionOrNull()?.stackTraceToString().orEmpty()
    }

    val text = everything()
    assertThat(text).doesNotContain("LEAK")
    // What is logged of a request, so the log was recorded
    assertThat(text).contains("-> X-Api-Key: ***")
    assertThat(text).contains("-> X-Team-ID: ***")
    assertThat(text).contains("connection reset")
  }

  /** The exception of the JSON parser quotes the value. */
  @Test
  fun aDamagedValueIsNowhere() = runTest {
    val unused = { error("Nothing is sent") }
    for (value in listOf("fake-api-key-LEAK", """{"teamId":"fake-team-id-LEAK","apiKey":"fake-api-key-LEAK""")) {
      ScrydexKeyRecords(MapSettings(preferences), flush = {}).keyIsStored(hint = "4f2a")
      secretStore.put(SECRET_NAME, value)
      val store = startApp(unused)

      texts += store.credentials().toString()
      texts += store.retryRead().toString()
      texts += store.check().toString()
    }

    assertThat(everything()).contains("Unreadable(storage=MacKeychain, canRetry=false)")
    assertThat(everything()).doesNotContain("LEAK")
  }

  /** OkHttp's own exception quotes the header. This is the real engine, which can find no host. */
  @Test
  fun aKeyThatNoHeaderCanHoldIsNowhere() = runTest {
    val engine = OkHttp.create { config { dns { host -> throw UnknownHostException(host) } } }
    val store = startApp { scrydexHttpClient(engine) }

    texts += store.save(credentials).toString()
    for (unsendable in listOf("fake-këy-LEAK-9b1c", "fake\nkey-LEAK-9b1c", "fake\u0000key-LEAK-9b1c")) {
      texts += store.save(ScrydexCredentials(credentials.teamId, unsendable)).toString()
      texts += store.save(ScrydexCredentials(unsendable, credentials.apiKey)).toString()
    }

    // The first one got as far as looking for the host
    assertThat(everything()).contains("UnknownHostException")
    assertThat(everything()).doesNotContain("LEAK")
  }

  private fun TestScope.startApp(createClient: () -> HttpClient) = DesktopScrydexCredentialStore(
    secretStore = secretStore,
    checker = UsageKeyChecker(FakeFatherTime(), createClient),
    records = ScrydexKeyRecords(MapSettings(preferences), flush = {}),
    scope = backgroundScope,
    dispatchers = asTestDispatcherProvider(),
  )

  private fun everything(): String = (texts + preferences.toString() + output.toString()).joinToString("\n")

  private class Log(private val onLine: (String) -> Unit) : Heartwood.Bark {
    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: String) =
      onLine("$tag $extras $message")
  }
}
