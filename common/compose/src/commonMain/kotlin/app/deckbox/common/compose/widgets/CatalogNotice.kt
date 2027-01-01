package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.format.LocalDeviceFormats
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.catalog_downloaded
import deckbox.common.compose.generated.resources.catalog_limit_message
import deckbox.common.compose.generated.resources.catalog_limit_message_no_settings
import deckbox.common.compose.generated.resources.catalog_limit_message_no_settings_prices
import deckbox.common.compose.generated.resources.catalog_limit_message_prices
import deckbox.common.compose.generated.resources.catalog_limit_title
import deckbox.common.compose.generated.resources.catalog_no_key_message
import deckbox.common.compose.generated.resources.catalog_no_key_title
import deckbox.common.compose.generated.resources.catalog_no_key_title_prices
import deckbox.common.compose.generated.resources.catalog_not_in_build_message
import deckbox.common.compose.generated.resources.catalog_not_in_build_title
import deckbox.common.compose.generated.resources.catalog_not_in_build_title_prices
import deckbox.common.compose.generated.resources.catalog_open_settings
import deckbox.common.compose.generated.resources.catalog_refresh
import deckbox.common.compose.generated.resources.catalog_refresh_failed
import deckbox.common.compose.generated.resources.catalog_refreshing
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a catalog screen says about data it cannot fetch, or does not fetch by itself. Design 0005, section 8 and
 * Appendix E.
 */
@Immutable
sealed interface CatalogNotice {

  /** Nothing can be fetched, for a reason that trying again does not change. Takes the place of what is not stored. */
  sealed interface Blocked : CatalogNotice

  /** This build has no catalog. */
  data object NotInBuild : Blocked

  /** There is no Scrydex key, or the stored one cannot be read. Takes the place of the content, also of prices. */
  data object NoKey : Blocked

  /** Today's credit limit is reached and nothing is stored. Takes the place of the content. */
  data object LimitReached : Blocked

  /**
   * Stored data is past its window. Goes above the data, which is never refreshed by itself.
   *
   * @property credits what a refresh costs, from `CreditCosts`. **Provisional** until the verification spike (#425).
   * @property isLimitReached whether today's credit limit is reached, which disables the refresh
   * @property isRefreshing whether the refresh is running, which is shown in place of the button
   * @property hasFailed whether the last refresh that the user asked for failed. Not said at the limit, which says why
   */
  data class RefreshOffered(
    val downloadedAt: Instant,
    val credits: Int,
    val isLimitReached: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasFailed: Boolean = false,
  ) : CatalogNotice
}

/** What a [CatalogNotice] stands in for, which its text names. */
enum class CatalogNoticeSubject { Cards, Prices }

/**
 * Draws [notice] as wide as it is allowed to be and as high as it needs.
 *
 * @param onOpenSettings opens the Scrydex page of settings. Null where settings does not list it, and then there is no
 * button, and nothing tells the user to go there
 * @param subject [CatalogNoticeSubject.Prices] in place of a price or a value. Only for a [CatalogNotice.Blocked]
 */
@Composable
fun CatalogNotice(
  notice: CatalogNotice,
  onOpenSettings: (() -> Unit)?,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  subject: CatalogNoticeSubject = CatalogNoticeSubject.Cards,
) {
  val isOfPrices = subject == CatalogNoticeSubject.Prices
  val openSettings = @Composable { Text(stringResource(Res.string.catalog_open_settings)) }
  when (notice) {
    CatalogNotice.NotInBuild -> Message(
      title = stringResource(
        if (isOfPrices) Res.string.catalog_not_in_build_title_prices else Res.string.catalog_not_in_build_title,
      ),
      message = stringResource(Res.string.catalog_not_in_build_message),
      action = null,
      modifier = modifier,
    )
    CatalogNotice.NoKey -> Message(
      title = stringResource(
        if (isOfPrices) Res.string.catalog_no_key_title_prices else Res.string.catalog_no_key_title,
      ),
      message = stringResource(Res.string.catalog_no_key_message),
      action = onOpenSettings?.let { { Button(onClick = it) { openSettings() } } },
      modifier = modifier,
    )
    CatalogNotice.LimitReached -> Message(
      title = stringResource(Res.string.catalog_limit_title),
      message = stringResource(
        when {
          onOpenSettings == null && isOfPrices -> Res.string.catalog_limit_message_no_settings_prices
          onOpenSettings == null -> Res.string.catalog_limit_message_no_settings
          isOfPrices -> Res.string.catalog_limit_message_prices
          else -> Res.string.catalog_limit_message
        },
      ),
      action = onOpenSettings?.let { { OutlinedButton(onClick = it, colors = actionColors()) { openSettings() } } },
      modifier = modifier,
    )
    is CatalogNotice.RefreshOffered -> RefreshBar(
      offer = notice,
      onRefresh = onRefresh,
      limitAction = { if (onOpenSettings != null) TextButton(onClick = onOpenSettings) { openSettings() } },
      modifier = modifier,
    )
  }
}

@Composable
private fun Message(title: String, message: String, action: (@Composable () -> Unit)?, modifier: Modifier = Modifier) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier
      .fillMaxWidth()
      .padding(24.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
      modifier = Modifier.semantics {
        heading()
        // It appears in place of something that was loading
        liveRegion = LiveRegionMode.Polite
      },
    )
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(bottom = 8.dp),
    )
    action?.invoke()
  }
}

@Composable
private fun RefreshBar(
  offer: CatalogNotice.RefreshOffered,
  onRefresh: () -> Unit,
  limitAction: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
      SpacedRow {
        Text(
          text = stringResource(Res.string.catalog_downloaded, LocalDeviceFormats.current.date(offer.downloadedAt)),
          style = MaterialTheme.typography.bodyMedium,
        )
        if (offer.isRefreshing) {
          Refreshing()
        } else {
          OutlinedButton(
            onClick = onRefresh,
            enabled = !offer.isLimitReached,
            colors = actionColors(),
          ) {
            Text(pluralStringResource(Res.plurals.catalog_refresh, offer.credits, offer.credits))
          }
        }
      }
      if (offer.isLimitReached) {
        SpacedRow {
          Text(stringResource(Res.string.catalog_limit_title), style = MaterialTheme.typography.bodyMedium)
          limitAction()
        }
      } else if (offer.hasFailed && !offer.isRefreshing) {
        Text(
          text = stringResource(Res.string.catalog_refresh_failed),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
      }
    }
  }
}

/** As high as the button it takes the place of, so that what is below does not move. */
@Composable
private fun Refreshing() {
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.heightIn(min = 48.dp),
  ) {
    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
    Text(
      text = stringResource(Res.string.catalog_refreshing),
      style = MaterialTheme.typography.bodyMedium,
      modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
  }
}

@Composable
private fun actionColors() = ButtonDefaults.outlinedButtonColors(
  contentColor = MaterialTheme.colorScheme.primary,
  // The default is too faint to read
  disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

/** Puts its two parts at either end of a line, or below each other when they do not fit. */
@Composable
private fun SpacedRow(content: @Composable () -> Unit) {
  FlowRow(
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    content()
  }
}
