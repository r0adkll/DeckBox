package app.deckbox.network.direct

import kotlinx.coroutines.flow.StateFlow

/**
 * Holds the user's Scrydex team id and key. Design 0005, section 5 and Appendix C.
 *
 * Calls are handled one at a time, so a [remove] that finishes late cannot remove a key saved after it. [save] and
 * [remove] do not wait for a check: one that is running ends without a result.
 */
interface ScrydexCredentialStore {

  /** Whether this store takes a key at all. Settings lists the Scrydex connection only where it does. */
  val acceptsKeys: Boolean

  /** What is known about the key, without the key itself. */
  fun observe(): StateFlow<ScrydexKeyState>

  /**
   * How many keys were saved since the app started, also if one was the same as before. It changes as soon as
   * [credentials] has the new key, before that is checked. What direct mode remembers of a key's requests ends with it.
   */
  val saves: StateFlow<Int>

  /**
   * The stored credentials, or null when there are none or they cannot be read. Direct mode asks for each request, and
   * never keeps them.
   */
  suspend fun credentials(): ScrydexCredentials?

  /** Stores [credentials] in place of any others, then checks them. They stay stored when the check fails. */
  suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState

  /** Checks the stored key again. A key that fails stays stored. Without a readable key nothing is sent. */
  suspend fun check(): ScrydexKeyState

  /** Reads a key that is [ScrydexKeyState.Unreadable] once more. Asks Scrydex nothing, so it costs no credit. */
  suspend fun retryRead(): ScrydexKeyState

  /**
   * Forgets the key, also one that is held only for this run, with its hint and its last check. The state is then
   * [ScrydexKeyState.NoKey], even when this throws.
   *
   * @throws ScrydexKeyNotDeletedException when the system's store still holds the key
   */
  suspend fun remove()
}
