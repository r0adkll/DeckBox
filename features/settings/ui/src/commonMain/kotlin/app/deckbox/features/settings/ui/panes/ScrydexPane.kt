package app.deckbox.features.settings.ui.panes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.then
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deckbox.common.compose.format.LocalDeviceFormats
import app.deckbox.features.settings.ui.ScrydexSettingsInfo
import app.deckbox.features.settings.ui.SettingsUiEvent.ScrydexEvent
import app.deckbox.features.settings.ui.composables.Header
import app.deckbox.features.settings.ui.composables.InfoNotice
import app.deckbox.features.settings.ui.composables.SettingPaneLayout
import app.deckbox.network.direct.CreditCosts
import app.deckbox.network.direct.CreditUsage
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.scrydex_action_check
import deckbox.features.settings.ui.generated.resources.scrydex_action_deck
import deckbox.features.settings.ui.generated.resources.scrydex_action_expansion_list
import deckbox.features.settings.ui.generated.resources.scrydex_action_open_card
import deckbox.features.settings.ui.generated.resources.scrydex_action_open_expansion
import deckbox.features.settings.ui.generated.resources.scrydex_action_refresh_card
import deckbox.features.settings.ui.generated.resources.scrydex_action_refresh_many
import deckbox.features.settings.ui.generated.resources.scrydex_action_search
import deckbox.features.settings.ui.generated.resources.scrydex_action_show_stored
import deckbox.features.settings.ui.generated.resources.scrydex_cost_about_per_cards
import deckbox.features.settings.ui.generated.resources.scrydex_cost_credits
import deckbox.features.settings.ui.generated.resources.scrydex_cost_free
import deckbox.features.settings.ui.generated.resources.scrydex_cost_free_stored
import deckbox.features.settings.ui.generated.resources.scrydex_cost_per_cards
import deckbox.features.settings.ui.generated.resources.scrydex_cost_per_page
import deckbox.features.settings.ui.generated.resources.scrydex_cost_per_results
import deckbox.features.settings.ui.generated.resources.scrydex_costs_notice
import deckbox.features.settings.ui.generated.resources.scrydex_costs_title
import deckbox.features.settings.ui.generated.resources.scrydex_cycle_usage
import deckbox.features.settings.ui.generated.resources.scrydex_cycle_usage_lag
import deckbox.features.settings.ui.generated.resources.scrydex_daily_limit
import deckbox.features.settings.ui.generated.resources.scrydex_daily_limit_message
import deckbox.features.settings.ui.generated.resources.scrydex_daily_limit_none
import deckbox.features.settings.ui.generated.resources.scrydex_daily_usage
import deckbox.features.settings.ui.generated.resources.scrydex_daily_usage_no_limit
import deckbox.features.settings.ui.generated.resources.scrydex_notice_action
import deckbox.features.settings.ui.generated.resources.scrydex_notice_message
import deckbox.features.settings.ui.generated.resources.scrydex_notice_title
import deckbox.features.settings.ui.generated.resources.scrydex_past_plan
import deckbox.features.settings.ui.generated.resources.settings_scrydex_title
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The user's own Scrydex key, what it costs and the daily limit. Design 0005, sections 4 and 5, and Appendix E.
 *
 * **Provisional.** The results of a check, Scrydex's usage figures and every cost may change after the verification
 * spike (#425).
 */
@Composable
internal fun ScrydexPane(
  info: ScrydexSettingsInfo,
  onEvent: (ScrydexEvent) -> Unit,
  onBackClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  SettingPaneLayout(
    title = stringResource(Res.string.settings_scrydex_title),
    onBackClick = onBackClick,
    modifier = modifier,
  ) {
    InfoNotice(
      title = stringResource(Res.string.scrydex_notice_title),
      text = stringResource(Res.string.scrydex_notice_message),
      action = {
        TextButton(
          onClick = { onEvent(ScrydexEvent.OpenPricing) },
          contentPadding = ButtonDefaults.TextButtonWithIconContentPadding,
        ) {
          Text(stringResource(Res.string.scrydex_notice_action))
          Spacer(Modifier.width(ButtonDefaults.IconSpacing))
          Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
          )
        }
      },
    )
    KeySection(info, onEvent)
    HorizontalDivider()
    val check = (info.key as? ScrydexKeyState.Saved)?.check
    if (check is KeyCheck.Valid && check.usage != null && !info.saving) CycleUsage(check.usage!!)
    DailyLimit(info.usage, onLimitChange = { onEvent(ScrydexEvent.DailyLimit(it)) })
    HorizontalDivider()
    CostTable()
  }
}

/** Scrydex's own count for the billing cycle. */
@Composable
private fun CycleUsage(usage: CreditUsage) {
  val formats = LocalDeviceFormats.current
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .semantics(mergeDescendants = true) {}
      .padding(start = 16.dp, end = 16.dp, top = 16.dp),
  ) {
    Text(
      text = stringResource(Res.string.scrydex_cycle_usage, formats.number(usage.used), formats.number(usage.total)),
      style = MaterialTheme.typography.bodyLarge,
    )
    LinearProgressIndicator(
      progress = { if (usage.total > 0) (usage.used.toFloat() / usage.total).coerceIn(0f, 1f) else 1f },
      // The text above says the same
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .clearAndSetSemantics {},
    )
    if (usage.isPastPlan) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Warning, contentDescription = null)
        Text(stringResource(Res.string.scrydex_past_plan), style = MaterialTheme.typography.bodyMedium)
      }
    }
    QuietText(stringResource(Res.string.scrydex_cycle_usage_lag))
  }
}

/** The app's own count of today, and the field for its limit. An empty field is no limit. */
@Composable
private fun DailyLimit(usage: DirectUsage, onLimitChange: (Int?) -> Unit) {
  val stored = usage.limit?.toString().orEmpty()
  val field = remember(stored) { TextFieldState(stored) }
  var isFocused by remember { mutableStateOf(false) }

  // Not while typing, when the field passes through limits that are not meant
  val save by rememberUpdatedState {
    val limit = field.text.toString().toIntOrNull()
    if (limit != usage.limit) onLimitChange(limit)
    // Until the new limit arrives, or if it is not taken
    field.setTextAndPlaceCursorAtEnd(stored)
  }
  DisposableEffect(Unit) {
    onDispose {
      // Leaving with the field emptied halfway does not take the limit away
      if (isFocused && field.text.isNotEmpty()) save()
    }
  }

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .padding(16.dp),
  ) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      itemVerticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        state = field,
        label = { Text(stringResource(Res.string.scrydex_daily_limit)) },
        labelPosition = TextFieldLabelPosition.Cutout(isAlwaysMinimized = true),
        placeholder = { Text(stringResource(Res.string.scrydex_daily_limit_none)) },
        inputTransformation = DigitsOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        onKeyboardAction = { save() },
        modifier = Modifier
          .width(limitFieldWidth())
          .onFocusChanged {
            if (isFocused && !it.isFocused) save()
            isFocused = it.isFocused
          },
      )
      Text(
        text = stringResource(
          if (usage.limit != null) Res.string.scrydex_daily_usage else Res.string.scrydex_daily_usage_no_limit,
          LocalDeviceFormats.current.number(usage.spentToday),
        ),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
    QuietText(stringResource(Res.string.scrydex_daily_limit_message))
  }
}

/**
 * Wider with larger text, so that the label stays on one line.
 *
 * `toDp` is public. Lint reports it on the JVM because the interface that declares it is not.
 */
@Suppress("RestrictedApi")
@Composable
private fun limitFieldWidth(): Dp = with(LocalDensity.current) { 240.sp.toDp() }

/** At most six digits, which always fit a limit. */
private val DigitsOnly = InputTransformation.maxLengthReject(6).then {
  if (asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
}

@Composable
private fun CostTable() {
  Header(stringResource(Res.string.scrydex_costs_title))
  OutlinedCard(Modifier.padding(horizontal = 16.dp)) {
    costs().forEachIndexed { index, (action, cost) ->
      if (index > 0) HorizontalDivider()
      Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
          .semantics(mergeDescendants = true) {}
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Text(stringResource(action), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(cost, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
      }
    }
  }
  QuietText(stringResource(Res.string.scrydex_costs_notice), Modifier.padding(16.dp))
}

/** Each kind of action with its cost, from [CreditCosts]. */
@Composable
private fun costs(): List<Pair<StringResource, String>> = listOf(
  Res.string.scrydex_action_open_expansion to
    credits(Res.plurals.scrydex_cost_per_cards, CreditCosts.EXPANSION_CARDS_PAGE, CreditCosts.CARDS_PER_PAGE),
  Res.string.scrydex_action_search to
    credits(Res.plurals.scrydex_cost_per_results, CreditCosts.SEARCH_PAGE, CreditCosts.CARDS_PER_PAGE),
  Res.string.scrydex_action_open_card to credits(Res.plurals.scrydex_cost_credits, CreditCosts.CARD),
  Res.string.scrydex_action_refresh_card to credits(Res.plurals.scrydex_cost_credits, CreditCosts.CARD),
  Res.string.scrydex_action_refresh_many to
    credits(Res.plurals.scrydex_cost_about_per_cards, CreditCosts.CARD_BATCH, CreditCosts.CARDS_PER_PAGE),
  Res.string.scrydex_action_expansion_list to
    credits(Res.plurals.scrydex_cost_per_page, CreditCosts.EXPANSION_LIST_PAGE),
  Res.string.scrydex_action_show_stored to stringResource(Res.string.scrydex_cost_free_stored),
  Res.string.scrydex_action_deck to stringResource(Res.string.scrydex_cost_free),
  Res.string.scrydex_action_check to credits(Res.plurals.scrydex_cost_credits, CreditCosts.KEY_CHECK),
)

/** [count] is also the first argument of [text]. */
@Composable
private fun credits(text: PluralStringResource, count: Int, vararg others: Any): String =
  pluralStringResource(text, count, count, *others)

@Composable
private fun QuietText(text: String, modifier: Modifier = Modifier) = Text(
  text = text,
  style = MaterialTheme.typography.bodySmall,
  color = MaterialTheme.colorScheme.onSurfaceVariant,
  modifier = modifier,
)
