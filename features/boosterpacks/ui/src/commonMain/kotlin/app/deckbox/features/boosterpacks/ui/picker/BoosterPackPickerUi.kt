package app.deckbox.features.boosterpacks.ui.picker

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.Booster
import app.deckbox.common.compose.icons.DeckBoxIcons
import app.deckbox.common.compose.icons.rounded.AddBoosterPack
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.EmptyView
import app.deckbox.common.compose.widgets.ErrorView
import app.deckbox.common.compose.widgets.FilledTonalIconButton
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.di.UiScope
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.ui.picker.BoosterPackPickerUiEvent.BoosterPackClick
import app.deckbox.features.boosterpacks.ui.picker.BoosterPackPickerUiEvent.NewPackClick
import app.deckbox.features.boosterpacks.ui.picker.BoosterPackPickerUiEvent.Retry
import app.deckbox.features.boosterpacks.ui.picker.composables.BoosterPackPickerItem
import app.deckbox.features.boosterpacks.ui.picker.composables.NewBoosterPackItem
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.boosterpacks.ui.generated.resources.Res
import deckbox.features.boosterpacks.ui.generated.resources.booster_packs_error_message
import deckbox.features.boosterpacks.ui.generated.resources.booster_packs_title_long
import deckbox.features.boosterpacks.ui.generated.resources.booster_picker_empty_message
import deckbox.features.boosterpacks.ui.generated.resources.fab_action_new_booster_pack
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

private val MinSheetHeight = 300.dp
private val EmptySheetHeightMax = 400.dp

@CircuitInject(BoosterPackPickerScreen::class, UiScope::class)
@Composable
fun BoosterPackPicker(
  state: BoosterPackPickerUiState,
  modifier: Modifier = Modifier,
) {
  val eventSink = state.eventSink

  Column {
    when (val packState = state.packs) {
      LoadState.Loading -> LoadingContent(modifier)
      LoadState.Error -> ErrorContent(onRetry = { eventSink(Retry) }, modifier = modifier)
      is LoadState.Loaded -> if (packState.data.isEmpty()) {
        EmptyContent(
          modifier = modifier,
          onNewClick = {
            eventSink(NewPackClick)
          },
        )
      } else {
        LoadedContent(
          packs = packState.data,
          onPackClick = { pack ->
            eventSink(BoosterPackClick(pack))
          },
          onNewClick = {
            eventSink(NewPackClick)
          },
          modifier = modifier,
        )
      }
    }
  }
}

@Composable
private fun LoadingContent(
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(MinSheetHeight),
    contentAlignment = Alignment.Center,
  ) {
    SpinningPokeballLoadingIndicator(
      size = ContentLoadingSize,
    )
  }
}

@Composable
private fun ErrorContent(
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ErrorView(
    message = stringResource(Res.string.booster_packs_error_message),
    onRetry = onRetry,
    modifier = modifier
      .fillMaxWidth()
      .height(MinSheetHeight),
  )
}

@Composable
private fun EmptyContent(
  onNewClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  EmptyView(
    image = {
      Image(
        DeckBoxIcons.Logos.Booster,
        contentDescription = null,
        modifier = Modifier.size(80.dp),
      )
    },
    label = { Text(stringResource(Res.string.booster_picker_empty_message)) },
    action = {
      FilledTonalIconButton(
        onClick = onNewClick,
        icon = {
          Icon(Icons.Rounded.AddBoosterPack, contentDescription = null)
        },
        label = {
          Text(stringResource(Res.string.fab_action_new_booster_pack))
        },
      )
    },
    modifier = modifier
      .fillMaxWidth()
      .padding(
        top = 8.dp,
        bottom = 16.dp,
      ),
  )
}

@Composable
private fun LoadedContent(
  packs: ImmutableList<BoosterPackSummary>,
  onPackClick: (BoosterPack) -> Unit,
  onNewClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = MinSheetHeight),
    contentPadding = PaddingValues(
      bottom = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
      },
    ),
  ) {
    item {
      Text(
        text = stringResource(Res.string.booster_packs_title_long),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            start = 16.dp,
            end = 16.dp,
            bottom = 4.dp,
          ),
      )
    }
    items(
      items = packs,
      key = { it.boosterPack.id },
    ) { pack ->
      BoosterPackPickerItem(
        pack = pack,
        modifier = Modifier
          .clickable {
            onPackClick(pack.boosterPack)
          },
      )
    }

    item {
      NewBoosterPackItem(
        modifier = Modifier.clickable(onClick = onNewClick),
      )
    }
  }
}
