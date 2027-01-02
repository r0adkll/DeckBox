package app.deckbox.backend.scrydex.dto

import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What the account has used in this billing period. A figure is null if Scrydex did not send it.
 *
 * @property allocatedCredits what the plan includes
 * @property creditCap its meaning is not documented
 */
@Serializable
data class ScrydexUsage(
  val totalCreditsConsumed: LooseInt = null,
  val creditsRemaining: LooseInt = null,
  val allocatedCredits: LooseInt = null,
  val overageCreditsConsumed: LooseInt = null,
  val creditCap: LooseInt = null,
  @SerialName("period_start") private val periodStartText: String? = null,
  @SerialName("period_end") private val periodEndText: String? = null,
) {
  /** Null if it is missing or cannot be read, like [periodEnd]. */
  val periodStart: Instant? get() = periodStartText?.let(Instant::parseOrNull)
  val periodEnd: Instant? get() = periodEndText?.let(Instant::parseOrNull)
}
