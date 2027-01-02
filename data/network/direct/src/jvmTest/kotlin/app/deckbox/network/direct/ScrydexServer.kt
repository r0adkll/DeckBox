package app.deckbox.network.direct

import app.deckbox.backend.scrydex.KtorScrydexApi
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** Stands in for Scrydex on this machine, so that tests can use the real HTTP client. Nothing here reaches Scrydex. */
internal class ScrydexServer : AutoCloseable {

  /** @property path with the query, as sent */
  class Request(val path: String, val apiKey: String?, val teamId: String?)

  /** @property cost null to leave the header out, as Scrydex does for a `401` and for the usage endpoint */
  class Answer(val body: String, val status: Int = 200, val cost: Int? = null)

  val requests = CopyOnWriteArrayList<Request>()

  /** Null breaks the connection off. */
  @Volatile
  var answer: (path: String) -> Answer? = { null }

  private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
    createContext("/") { exchange ->
      val path = exchange.requestURI.toString()
      requests += with(exchange.requestHeaders) { Request(path, getFirst("X-Api-Key"), getFirst("X-Team-ID")) }
      val answer = answer(path)
      if (answer != null) {
        val body = answer.body.toByteArray()
        answer.cost?.let { exchange.responseHeaders.add("x-credits-cost", "$it") }
        exchange.sendResponseHeaders(answer.status, if (body.isEmpty()) -1 else body.size.toLong())
        exchange.responseBody.use { it.write(body) }
      }
      exchange.close()
    }
    start()
  }

  /** As the app's client, but it logs headers and bodies too. */
  fun api(credentialStore: ScrydexCredentialStore? = null) = KtorScrydexApi(
    keySource = { credentialStore?.credentials()?.toKey() },
    baseUrl = "http://127.0.0.1:${server.address.port}",
    logsEverything = true,
    log = ::logRequest,
  )

  override fun close() = server.stop(0)
}
