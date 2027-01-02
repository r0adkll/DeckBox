package app.deckbox.network.direct

import com.russhwolf.settings.Settings
import kotlin.time.Instant

/**
 * What the app-wide preferences say about the key in the system's store. Design 0005, Appendix C, "What is recorded,
 * and in what order".
 *
 * A [hint] means that a key is there. The mark that [beginChange] sets means that one may be there, which is to be
 * deleted when asked and not read. If there are both, the hint counts.
 *
 * @param flush saves the preferences before it returns. It throws if they could not be saved
 */
internal class ScrydexKeyRecords(
  private val settings: Settings,
  private val flush: () -> Unit,
) {

  val hint: String? get() = settings.getStringOrNull(KEY_HINT)

  /** Whether the system's store could hold a key. */
  val mayHaveKey: Boolean get() = hint != null || settings.getBoolean(KEY_LEFTOVER, false)

  /**
   * The result of the last check. Scrydex's usage figures are not kept. A check that gave no answer about the key is
   * [KeyCheck.NotChecked] after a restart.
   */
  var lastCheck: KeyCheck
    get() {
      val checkedAt = settings.getLongOrNull(KEY_CHECKED_AT)
      return when (settings.getStringOrNull(KEY_CHECK_RESULT)) {
        VALID -> checkedAt?.let { KeyCheck.Valid(usage = null, Instant.fromEpochMilliseconds(it)) }
        NOT_ACCEPTED -> KeyCheck.NotAccepted
        CREDIT_CAP_REACHED -> KeyCheck.CreditCapReached
        else -> null
      } ?: KeyCheck.NotChecked
    }
    set(value) {
      settings.remove(KEY_CHECKED_AT)
      settings.remove(KEY_CHECK_RESULT)
      when (value) {
        is KeyCheck.Valid -> {
          settings.putLong(KEY_CHECKED_AT, value.checkedAt.toEpochMilliseconds())
          settings.putString(KEY_CHECK_RESULT, VALID)
        }
        KeyCheck.NotAccepted -> settings.putString(KEY_CHECK_RESULT, NOT_ACCEPTED)
        KeyCheck.CreditCapReached -> settings.putString(KEY_CHECK_RESULT, CREDIT_CAP_REACHED)
        KeyCheck.Checking, KeyCheck.NotChecked, is KeyCheck.Failed -> Unit
      }
    }

  /**
   * Before the key in the store is replaced or deleted. A crash after this leaves the mark.
   *
   * @return whether the mark is saved
   */
  fun beginChange(): Boolean {
    settings.putBoolean(KEY_LEFTOVER, true)
    settings.remove(KEY_HINT)
    lastCheck = KeyCheck.NotChecked
    return try {
      flush()
      true
    } catch (_: Exception) {
      false
    }
  }

  /** The store has the key that ends in [hint]. */
  fun keyIsStored(hint: String) {
    settings.putString(KEY_HINT, hint)
    settings.remove(KEY_LEFTOVER)
  }

  /** The store has no key. */
  fun noKeyIsStored() {
    settings.remove(KEY_HINT)
    lastCheck = KeyCheck.NotChecked
    settings.remove(KEY_LEFTOVER)
  }
}

internal const val KEY_HINT = "scrydex_key_hint"
internal const val KEY_CHECKED_AT = "scrydex_checked_at"
internal const val KEY_CHECK_RESULT = "scrydex_check_result"
internal const val KEY_LEFTOVER = "scrydex_leftover"

private const val VALID = "valid"
private const val NOT_ACCEPTED = "not_accepted"
private const val CREDIT_CAP_REACHED = "credit_cap_reached"
