package app.deckbox.features.settings.ui.panes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.format.LocalDeviceFormats
import app.deckbox.features.settings.ui.ScrydexSettingsInfo
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.scrydex_cap_reached
import deckbox.features.settings.ui.generated.resources.scrydex_cap_reached_message
import deckbox.features.settings.ui.generated.resources.scrydex_checked_on
import deckbox.features.settings.ui.generated.resources.scrydex_checked_today
import deckbox.features.settings.ui.generated.resources.scrydex_checking
import deckbox.features.settings.ui.generated.resources.scrydex_failed
import deckbox.features.settings.ui.generated.resources.scrydex_key_hint
import deckbox.features.settings.ui.generated.resources.scrydex_limit_reached
import deckbox.features.settings.ui.generated.resources.scrydex_no_key
import deckbox.features.settings.ui.generated.resources.scrydex_not_accepted
import deckbox.features.settings.ui.generated.resources.scrydex_not_accepted_message
import deckbox.features.settings.ui.generated.resources.scrydex_not_checked
import deckbox.features.settings.ui.generated.resources.scrydex_not_deleted
import deckbox.features.settings.ui.generated.resources.scrydex_retry_failed
import deckbox.features.settings.ui.generated.resources.scrydex_store_linux
import deckbox.features.settings.ui.generated.resources.scrydex_store_mac
import deckbox.features.settings.ui.generated.resources.scrydex_store_windows
import deckbox.features.settings.ui.generated.resources.scrydex_stored_in
import deckbox.features.settings.ui.generated.resources.scrydex_stored_in_windows
import deckbox.features.settings.ui.generated.resources.scrydex_this_run_only
import deckbox.features.settings.ui.generated.resources.scrydex_unreadable
import deckbox.features.settings.ui.generated.resources.scrydex_unreadable_message
import deckbox.features.settings.ui.generated.resources.scrydex_unreadable_retry
import deckbox.features.settings.ui.generated.resources.scrydex_unreadable_retry_message
import deckbox.features.settings.ui.generated.resources.scrydex_valid
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * What is known about the key, as one node that is read out when it changes. Design 0005, Appendix E.
 *
 * **Provisional.** The results of a check may change after the verification spike (#425).
 */
@Composable
internal fun KeyStatus(info: ScrydexSettingsInfo, modifier: Modifier = Modifier) {
  val key = info.key
  val status = statusOf(info)
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Icon(status.icon, contentDescription = null)
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(status.title, style = MaterialTheme.typography.titleMedium)
        for (detail in status.details) {
          Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
    if (key is ScrydexKeyState.Saved && key.storage == SecretStorageKind.ThisRunOnly && !info.saving) {
      StatusNotice(stringResource(Res.string.scrydex_this_run_only))
    }
    if (info.notDeletedFrom != null) {
      StatusNotice(stringResource(Res.string.scrydex_not_deleted, storeName(info.notDeletedFrom)))
    }
  }
}

@Composable
private fun StatusNotice(text: String) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = MaterialTheme.shapes.medium,
  ) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
  }
}

private class Status(val icon: ImageVector, val title: String, val details: List<String> = emptyList())

@Composable
private fun statusOf(info: ScrydexSettingsInfo): Status {
  // While a new key is being stored, the state is still that of the key before
  if (info.saving) return Status(Icons.Rounded.Sync, stringResource(Res.string.scrydex_checking))
  return when (val key = info.key) {
    ScrydexKeyState.NoKey -> Status(Icons.Rounded.Key, stringResource(Res.string.scrydex_no_key))
    is ScrydexKeyState.Saved -> statusOf(key)
    is ScrydexKeyState.Unreadable -> if (key.canRetry) {
      Status(
        icon = Icons.Rounded.Warning,
        title = stringResource(Res.string.scrydex_unreadable_retry, storeName(key.storage)),
        details = listOfNotNull(
          stringResource(Res.string.scrydex_unreadable_retry_message),
          if (info.retryFailed) stringResource(Res.string.scrydex_retry_failed) else null,
        ),
      )
    } else {
      Status(
        icon = Icons.Rounded.Warning,
        title = stringResource(Res.string.scrydex_unreadable),
        details = listOf(stringResource(Res.string.scrydex_unreadable_message)),
      )
    }
  }
}

@Composable
private fun statusOf(key: ScrydexKeyState.Saved): Status {
  val hint = stringResource(Res.string.scrydex_key_hint, key.keyHint)
  val storedIn = storedIn(key.storage)
  return when (val check = key.check) {
    KeyCheck.Checking -> Status(Icons.Rounded.Sync, stringResource(Res.string.scrydex_checking), listOf(hint))
    is KeyCheck.Valid -> Status(
      icon = Icons.Rounded.Check,
      title = stringResource(Res.string.scrydex_valid, key.keyHint),
      details = listOfNotNull(checkedAt(check.checkedAt), storedIn),
    )
    KeyCheck.NotAccepted -> Status(
      icon = Icons.Rounded.Close,
      title = stringResource(Res.string.scrydex_not_accepted),
      details = listOfNotNull(stringResource(Res.string.scrydex_not_accepted_message), hint, storedIn),
    )
    KeyCheck.CreditCapReached -> Status(
      icon = Icons.Rounded.Block,
      title = stringResource(Res.string.scrydex_cap_reached),
      details = listOfNotNull(stringResource(Res.string.scrydex_cap_reached_message), hint, storedIn),
    )
    // Design 0005 has no text for this one or for the daily limit. Both use sentences of its other texts.
    KeyCheck.NotChecked -> Status(
      icon = Icons.Rounded.Info,
      title = stringResource(Res.string.scrydex_not_checked),
      details = listOfNotNull(hint, storedIn),
    )
    is KeyCheck.Failed -> Status(
      icon = Icons.Rounded.Warning,
      title = stringResource(
        when (check.reason) {
          KeyCheck.FailureReason.Network, KeyCheck.FailureReason.Server -> Res.string.scrydex_failed
          KeyCheck.FailureReason.DailyLimit -> Res.string.scrydex_limit_reached
        },
      ),
      details = listOfNotNull(stringResource(Res.string.scrydex_not_checked), hint, storedIn),
    )
  }
}

@Composable
private fun checkedAt(instant: Instant): String {
  val formats = LocalDeviceFormats.current
  val time = formats.time(instant)
  return if (formats.isToday(instant)) {
    stringResource(Res.string.scrydex_checked_today, time)
  } else {
    stringResource(Res.string.scrydex_checked_on, formats.date(instant), time)
  }
}

/** Null for a key that is not stored. */
@Composable
private fun storedIn(storage: SecretStorageKind): String? = when (storage) {
  SecretStorageKind.MacKeychain, SecretStorageKind.LinuxSecretService ->
    stringResource(Res.string.scrydex_stored_in, storeName(storage))
  SecretStorageKind.WindowsProtectedFile -> stringResource(Res.string.scrydex_stored_in_windows, storeName(storage))
  SecretStorageKind.ThisRunOnly -> null
}

@Composable
private fun storeName(storage: SecretStorageKind): String = when (storage) {
  SecretStorageKind.MacKeychain -> stringResource(Res.string.scrydex_store_mac)
  SecretStorageKind.LinuxSecretService -> stringResource(Res.string.scrydex_store_linux)
  SecretStorageKind.WindowsProtectedFile -> stringResource(Res.string.scrydex_store_windows, WINDOWS_KEY_FILE)
  SecretStorageKind.ThisRunOnly -> error("Memory cannot fail to give or to delete a key")
}

/** As Windows itself writes it, so that it can be pasted into Explorer. Design 0005, Appendix C. */
private const val WINDOWS_KEY_FILE = "%LOCALAPPDATA%\\DeckBox\\scrydex.bin"
