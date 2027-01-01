package app.deckbox.infra.secrets

import app.deckbox.network.direct.SecretStorageKind

/**
 * Keeps secrets by name, in the operating system's credential store or only for this run. Design 0005, section 5 and
 * Appendix C.
 *
 * A value is never logged, and no text form of an implementation shows one.
 */
interface SecretStore {

  /** Where the secrets are kept now. */
  val kind: SecretStorageKind

  /** The secret called [name], or null when there is none. */
  suspend fun get(name: String): String?

  /** Stores [value] as [name], in place of any earlier value. */
  suspend fun put(name: String, value: String)

  /** Removes the secret called [name]. Does nothing when there is none. */
  suspend fun remove(name: String)
}
