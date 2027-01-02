package app.deckbox.common.compose.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import app.deckbox.network.catalog.CatalogRefusedException
import app.deckbox.network.catalog.isCatalogBlocked
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.catalog_retry
import deckbox.common.compose.generated.resources.catalog_retry_about
import deckbox.common.compose.generated.resources.catalog_retry_minimum
import deckbox.common.compose.generated.resources.retry
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What a screen offers after a failure. Design 0005, Appendix E, "Retry, in direct mode". */
@Immutable
sealed interface RetryOption {

  /** Nothing is sent, or it does not cost the user anything. */
  data object Free : RetryOption

  /** Trying again spends the user's [credits]. */
  data class Costs(val credits: Int, val precision: Precision = Precision.Exact) : RetryOption

  /** Trying again would fail again. */
  data object None : RetryOption

  enum class Precision {
    Exact,
    About,

    /** It can cost more, and how much is not known. */
    AtLeast,
  }
}

/** What the button says, or null if there is none. */
@Composable
internal fun RetryOption.text(): String? = when (this) {
  RetryOption.Free -> stringResource(Res.string.retry)
  is RetryOption.Costs -> pluralStringResource(
    when (precision) {
      RetryOption.Precision.Exact -> Res.plurals.catalog_retry
      RetryOption.Precision.About -> Res.plurals.catalog_retry_about
      RetryOption.Precision.AtLeast -> Res.plurals.catalog_retry_minimum
    },
    credits,
    credits,
  )
  RetryOption.None -> null
}

/**
 * What trying again after [failure] comes to.
 *
 * @param cost what it costs where requests spend the user's credits
 */
fun CatalogStatus.retryAfter(failure: Throwable?, cost: RetryOption.Costs): RetryOption = when {
  failure is CatalogRefusedException -> RetryOption.None
  spendsCredits -> cost
  else -> RetryOption.Free
}

/**
 * Whether a screen may send the request that ended with [failure] again by itself once a block has ended. In direct mode
 * only if the block is why it failed: any other failure may have been charged, and waits for a tap. Design 0005,
 * amendment 5, A9.
 */
fun CatalogStatus.repeatsOnceUnblocked(failure: Throwable?): Boolean =
  !spendsCredits || failure?.isCatalogBlocked == true
