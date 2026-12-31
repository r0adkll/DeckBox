package app.deckbox.ui.filter.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.PlatformBackHandler
import coil3.compose.AsyncImage
import deckbox.ui.filter.generated.resources.Res
import deckbox.ui.filter.generated.resources.sheet_list_back
import deckbox.ui.filter.generated.resources.sheet_list_clear
import deckbox.ui.filter.generated.resources.sheet_list_no_matches
import deckbox.ui.filter.generated.resources.sheet_list_search
import org.jetbrains.compose.resources.stringResource

/** What a field that opens a list offers, whether canonical values or expansions. */
@Immutable
internal data class OptionList(
  val control: FilterControl.Choice,
  val options: List<ListOption>,
  val hasImages: Boolean,
)

/**
 * @property language of [name], when that is not English
 * @property detail a second line, such as an expansion's English name
 * @property terms what a search finds the option by
 */
@Immutable
internal data class ListOption(
  val value: String,
  val name: String,
  val language: String? = null,
  val detail: String? = null,
  val image: String? = null,
  val terms: List<String> = listOf(name),
)

/** The list of a control that is drawn as a row. Null for the others. */
internal fun FilterControl.asList(): OptionList? = when (this) {
  is FilterControl.Options -> OptionList(this, options.map { ListOption(it, it) }, hasImages = false)

  is FilterControl.Expansions -> OptionList(
    control = this,
    options = expansions.map { expansion ->
      ListOption(
        value = expansion.key.id,
        name = expansion.name,
        language = expansion.language.takeIf { it != "en" },
        detail = expansion.nameEn?.takeIf { it != expansion.name },
        image = expansion.symbol,
        terms = listOfNotNull(expansion.name, expansion.nameEn, expansion.code),
      )
    },
    hasImages = true,
  )

  is FilterControl.Chips, is FilterControl.Symbols, is FilterControl.Range, FilterControl.Text -> null
}

/** A searchable list in place of the fields, with a way back to them. Design 0006, Appendix F. */
@Composable
internal fun OptionListPage(
  title: String,
  list: OptionList,
  selected: Set<String>,
  onSelectedChange: (Set<String>) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var query by rememberSaveable { mutableStateOf("") }
  val shown = remember(list, query) {
    list.options.filter { option -> option.terms.any { it.contains(query.trim(), ignoreCase = true) } }
  }

  PlatformBackHandler(enabled = true, onBack = onBack)
  Column(
    modifier
      .fillMaxWidth()
      .onPreviewKeyEvent { event ->
        // Otherwise Escape closes the whole sheet. Both halves of the key are taken, as either may do so
        if (event.key != Key.Escape) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) onBack()
        true
      },
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.sheet_list_back))
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier
          .weight(1f)
          .semantics { heading() },
      )
      TextButton(onClick = { onSelectedChange(emptySet()) }, enabled = selected.isNotEmpty()) {
        Text(stringResource(Res.string.sheet_list_clear))
      }
    }
    HorizontalDivider()
    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      label = { Text(stringResource(Res.string.sheet_list_search)) },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = SheetPadding, vertical = 12.dp),
    )
    // As tall as it can be, so that the sheet does not shrink while the user types
    LazyColumn(Modifier.weight(1f)) {
      if (shown.isEmpty()) {
        item {
          Text(
            text = stringResource(Res.string.sheet_list_no_matches),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SheetPadding, vertical = 12.dp),
          )
        }
      }
      items(shown, key = { it.value }) { option ->
        OptionRow(
          option = option,
          hasImage = list.hasImages,
          isSelected = option.value in selected,
          onToggle = { onSelectedChange(list.control.toggle(selected, option.value)) },
        )
      }
    }
  }
}

@Composable
private fun OptionRow(option: ListOption, hasImage: Boolean, isSelected: Boolean, onToggle: () -> Unit) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .toggleable(value = isSelected, role = Role.Checkbox, onValueChange = { onToggle() })
      .heightIn(min = 48.dp)
      .padding(horizontal = SheetPadding, vertical = 8.dp),
  ) {
    if (hasImage) AsyncImage(option.image, contentDescription = null, modifier = Modifier.size(24.dp))
    Column(Modifier.weight(1f)) {
      Text(
        // Tagged so that a screen reader pronounces it, and the right glyphs are chosen
        text = buildAnnotatedString {
          val locales = option.language?.let { LocaleList(it) }
          withStyle(SpanStyle(localeList = locales)) { append(option.name) }
        },
        style = MaterialTheme.typography.bodyLarge,
      )
      if (option.detail != null) {
        Text(
          text = option.detail,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Checkbox(checked = isSelected, onCheckedChange = null)
  }
}
