package app.deckbox.network.direct

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.core.logging.Extras
import app.deckbox.core.logging.Heartwood
import app.deckbox.core.logging.LogPriority
import app.deckbox.infra.secrets.SecretStoreException
import app.deckbox.infra.secrets.test.FakeSecretStore
import app.deckbox.network.direct.ScrydexServer.Answer
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.doesNotContain
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.russhwolf.settings.MapSettings
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/**
 * The key and the team id are in no log line, output, state, failure or preference. The client logs more
 * here than in the app, so that the headers would be there.
 */
class ScrydexKeyLeakTest {

  private val texts = CopyOnWriteArrayList<String>()
  private val preferences = mutableMapOf<String, Any>()
  private val secretStore = FakeSecretStore(SecretStorageKind.MacKeychain)
  private val credentials = ScrydexCredentials(teamId = "fake-team-id-LEAK", apiKey = "fake-api-key-LEAK-4f2a")

  private val server = ScrydexServer().apply { answer = { Answer(usage()) } }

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
  fun stop() {
    server.close()
    System.setOut(systemOut)
    System.setErr(systemErr)
  }

  @Test
  fun theKeyIsNowhere() = runTest {
    val store = startApp()

    texts += store.save(credentials).toString()
    val answers = listOf(
      Answer("""{"error": "INVALID"}""", status = 401),
      Answer("", status = 500),
      // The connection breaks off
      null,
    )
    for (next in answers) {
      server.answer = { next }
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
    assertThat(server.requests.map { it.apiKey }.distinct()).containsExactly(credentials.apiKey)
  }

  @Test
  fun theKeyIsNowhereInTheCatalog() = runTest {
    val store = startApp()
    store.save(credentials)
    server.requests.clear()
    val catalog = DirectCatalogApi(server.api(store), FakeCreditLedger(), FakeFatherTime(), asTestDispatcherProvider())
    val answers = listOf(
      Answer(PAGE, cost = 1),
      Answer("""{"error": "INVALID"}""", status = 401),
      Answer("""{"error": {"message": "Key ${credentials.apiKey}", "code": "${credentials.teamId}"}}""", status = 400),
      Answer("", status = 404),
      Answer("", status = 500),
      Answer("not JSON"),
      null,
    )

    for ((index, next) in answers.withIndex()) {
      server.answer = { next }
      // Each its own, because some failures are not sent again
      val results = listOf(
        catalog.getExpansionCards(Game.Pokemon, "en", "zz$index", page = 1),
        catalog.getCard(Game.Pokemon, "en", "zz1-$index"),
        catalog.searchCards(Game.Pokemon, "en", CardQuery(page = index + 1)),
      )
      texts += results.map { "$it ${it.exceptionOrNull()?.stackTraceToString()}" }
    }

    assertThat(server.requests.size).isEqualTo(3 * answers.size)
    assertThat(server.requests.map { it.apiKey to it.teamId }.distinct())
      .containsExactly(credentials.apiKey to credentials.teamId)
    // An answer that repeats the key is the one thing that the log cannot hide, and the app does not log answers
    val text = everything().replace(checkNotNull(answers[2]).body, "")
    assertThat(text).contains("-> X-Api-Key: ***")
    assertThat(text).contains("Scrydex answered 500")
    assertThat(text).doesNotContain("LEAK")
  }

  /** The exception of the JSON parser quotes the value. */
  @Test
  fun aDamagedValueIsNowhere() = runTest {
    for (value in listOf("fake-api-key-LEAK", """{"teamId":"fake-team-id-LEAK","apiKey":"fake-api-key-LEAK""")) {
      ScrydexKeyRecords(MapSettings(preferences), flush = {}).keyIsStored(hint = "4f2a")
      secretStore.put(SECRET_NAME, value)
      val store = startApp()

      texts += store.credentials().toString()
      texts += store.retryRead().toString()
      texts += store.check().toString()
    }

    assertThat(server.requests).isEmpty()
    assertThat(everything()).contains("Unreadable(storage=MacKeychain, canRetry=false)")
    assertThat(everything()).doesNotContain("LEAK")
  }

  /** OkHttp's own exception quotes the header. */
  @Test
  fun aKeyThatNoHeaderCanHoldIsNowhere() = runTest {
    val store = startApp()

    for (unsendable in listOf("fake-këy-LEAK-9b1c", "fake\nkey-LEAK-9b1c", "fake\u0000key-LEAK-9b1c")) {
      texts += store.save(ScrydexCredentials(credentials.teamId, unsendable)).toString()
      texts += store.save(ScrydexCredentials(unsendable, credentials.apiKey)).toString()
    }

    assertThat(server.requests).isEmpty()
    assertThat(everything()).contains("NotAccepted")
    assertThat(everything()).doesNotContain("LEAK")
  }

  private fun TestScope.startApp() = DesktopScrydexCredentialStore(
    secretStore = secretStore,
    checker = UsageKeyChecker(FakeFatherTime(), server.api()),
    records = ScrydexKeyRecords(MapSettings(preferences), flush = {}),
    scope = backgroundScope,
    dispatchers = asTestDispatcherProvider(),
  )

  private fun everything(): String = (texts + preferences.toString() + output.toString()).joinToString("\n")

  private fun usage() = """{"data": {"total_credits_consumed": 92, "allocated_credits": 5000}}"""

  private companion object {
    const val PAGE = """{"data": [], "page": 1, "page_size": 100, "count": 0, "total_count": 0}"""
  }

  private class Log(private val onLine: (String) -> Unit) : Heartwood.Bark {
    override fun log(priority: LogPriority, tag: String?, extras: Extras?, message: String) =
      onLine("$tag $extras $message")
  }
}
