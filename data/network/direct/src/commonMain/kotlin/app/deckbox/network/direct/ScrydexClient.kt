package app.deckbox.network.direct

import app.deckbox.backend.scrydex.KtorScrydexApi
import app.deckbox.backend.scrydex.ScrydexApi
import app.deckbox.backend.scrydex.ScrydexKey
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark

/**
 * The client for everything that is sent with the user's key. It asks [credentialStore] before each request and keeps
 * nothing, so a key that is saved or removed counts from the next one.
 *
 * @param credentialStore null for a client that only checks keys, which it is given one at a time
 */
internal fun scrydexApi(credentialStore: ScrydexCredentialStore?): ScrydexApi = KtorScrydexApi(
  keySource = { credentialStore?.credentials()?.toKey() },
  log = ::logRequest,
)

internal fun ScrydexCredentials.toKey() = ScrydexKey(teamId = teamId, apiKey = apiKey)

internal fun logRequest(line: String) = bark(tag = "Scrydex", LogPriority.INFO) { line }
