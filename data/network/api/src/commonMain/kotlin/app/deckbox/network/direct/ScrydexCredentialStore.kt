package app.deckbox.network.direct

import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the user's Scrydex team id and key. Design 0005, section 5 and Appendix C.
 *
 * Calls are handled one at a time, so a [remove] that finishes late cannot remove a key saved after it.
 */
interface ScrydexCredentialStore {

  /** What is known about the key, without the key itself. */
  fun observe(): StateFlow<ScrydexKeyState>

  /** The stored credentials, or null when there are none. Direct mode asks for each request, and never keeps them. */
  suspend fun credentials(): ScrydexCredentials?

  /** Stores [credentials] in place of any others, then checks them. They stay stored when the check fails. */
  suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState

  /** Checks the stored key again. A key that fails stays stored. */
  suspend fun check(): ScrydexKeyState

  /** Forgets the key, also one that is held only for this run, with its hint and its last check. */
  suspend fun remove()
}
