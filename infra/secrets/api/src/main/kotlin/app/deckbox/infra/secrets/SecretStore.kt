package app.deckbox.infra.secrets

import app.deckbox.network.direct.SecretStorageKind

/**
 * Keeps secrets by name, in the operating system's credential store or only for this run. Design 0005, section 5 and
 * Appendix C.
 *
 * Every function throws a [SecretStoreException] when the store fails. A store never falls back to another one.
 *
 * A value is never logged, and no text form of an implementation shows one.
 */
interface SecretStore {

  /** What this store is. It never changes. */
  val kind: SecretStorageKind

  /** The secret called [name]. Null only means that there is none. */
  suspend fun get(name: String): String?

  /** Stores [value] as [name], in place of any earlier value. Once it returns, this build can read it back. */
  suspend fun put(name: String, value: String)

  /** Removes the secret called [name]. Does nothing when there is none. */
  suspend fun remove(name: String)
}

/**
 * The store called [kind] failed. It has no cause and no text of the system's, because either could quote the secret.
 */
class SecretStoreException(
  val kind: SecretStorageKind,
  val reason: Reason,
) : Exception("$kind: $reason") {

  enum class Reason {
    /** The store could not be called, so nothing was written. */
    Unavailable,

    /** It refused, had an error or took too long. A write may have happened. */
    Failed,

    /** The value is there and cannot be decrypted. Reading it again gives the same result. */
    Damaged,
  }
}
