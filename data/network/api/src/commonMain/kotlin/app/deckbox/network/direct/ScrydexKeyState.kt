package app.deckbox.network.direct

import kotlin.time.Instant

/** What the app knows about the user's Scrydex key. It never holds the key or the team id. */
sealed interface ScrydexKeyState {

  data object NoKey : ScrydexKeyState

  /**
   * @property keyHint the last four characters of the key, the only part that may be shown
   * @property storage where the key is kept
   */
  data class Saved(
    val keyHint: String,
    val check: KeyCheck,
    val storage: SecretStorageKind,
  ) : ScrydexKeyState

  /**
   * A key is stored and cannot be read, so there is none to send. Everything but settings treats this as [NoKey].
   *
   * It lasts until [ScrydexCredentialStore.retryRead] succeeds, a key is saved or removed, or the app restarts.
   *
   * @property storage the system's store that failed, never [SecretStorageKind.ThisRunOnly]
   * @property canRetry whether reading again could work. It cannot when the stored value is damaged.
   */
  data class Unreadable(val storage: SecretStorageKind, val canRetry: Boolean) : ScrydexKeyState
}

/** The key is no longer used, but [storage] still holds it, because the system did not delete it. */
class ScrydexKeyNotDeletedException(val storage: SecretStorageKind) : Exception("The stored key could not be deleted")

/**
 * The result of the last check of the key.
 *
 * **Provisional.** How Scrydex answers a wrong key or a wrong team id is not known yet, so the cases may change after
 * the verification spike (#425).
 */
sealed interface KeyCheck {

  /** The key was saved without a check, for example while offline. */
  data object NotChecked : KeyCheck

  data object Checking : KeyCheck

  /** @property usage null when Scrydex accepted the key without giving usable figures */
  data class Valid(val usage: CreditUsage?, val checkedAt: Instant) : KeyCheck

  data object NotAccepted : KeyCheck

  /** The cap the user set in their Scrydex dashboard. The app's own limit is [FailureReason.DailyLimit]. */
  data object CreditCapReached : KeyCheck

  /** The check gave no answer about the key. */
  data class Failed(val reason: FailureReason) : KeyCheck

  /** A closed set, so that no response body or exception message reaches a screen or a log. */
  enum class FailureReason {
    Network,
    Server,

    /** A check costs a credit too, and today's limit in this app is reached. See [DirectModeUsage]. */
    DailyLimit,
  }
}

/**
 * Scrydex's own count for the current billing cycle, which lags by 20 to 30 minutes. For the app's count of today see
 * [DirectUsage].
 *
 * @property used can be more than [total], because Scrydex bills what goes past the plan
 */
data class CreditUsage(val used: Int, val total: Int) {
  val isPastPlan: Boolean get() = used > total
}

/** Where a secret is kept. Settings names it, so that the user knows what protects the key. */
enum class SecretStorageKind {
  MacKeychain,
  WindowsProtectedFile,
  LinuxSecretService,

  /** In memory. The key is asked for again after a restart. */
  ThisRunOnly,
}
