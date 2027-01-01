package app.deckbox.ui.collection.cardeditor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.common.compose.widgets.CollectionCounterListItem
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.ErrorView
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Decrement
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Increment
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Retry
import app.deckbox.ui.pricing.variantLabel
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.collection.ui.generated.resources.Res
import deckbox.features.collection.ui.generated.resources.collection_error_message
import org.jetbrains.compose.resources.stringResource

private val MinSheetHeight = 300.dp

@CircuitInject(CardCollectionEditorScreen::class, UiScope::class)
@Composable
fun CardCollectionEditor(
  state: CardCollectionEditorUiState,
  modifier: Modifier = Modifier,
) {
  val eventSink = state.eventSink

  Column(
    modifier = modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = MinSheetHeight)
      // A card can have any number of variants, and a desktop window can be short
      .verticalScroll(rememberScrollState())
      .padding(
        bottom = with(LocalDensity.current) {
          WindowInsets.navigationBars.getBottom(this).toDp()
        },
      ),
  ) {
    CardTile(
      imageUrl = state.card?.frontImage?.large,
      name = state.card?.name,
      onClick = {},
      collected = state.totalCount,
      nameEn = state.card?.nameEn,
      language = state.card?.language ?: ENGLISH,
      modifier = Modifier
        .height(350.dp)
        .align(Alignment.CenterHorizontally),
    )

    Spacer(Modifier.height(16.dp))

    when (val variantsState = state.variants) {
      LoadState.Loading -> LoadingContent()
      LoadState.Error -> ErrorContent(onRetry = { eventSink(Retry) })
      is LoadState.Loaded -> LoadedContent(
        variants = variantsState.data,
        onIncrementClick = { eventSink(Increment(it)) },
        onDecrementClick = { eventSink(Decrement(it)) },
      )
    }

    Spacer(Modifier.height(8.dp))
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
    message = stringResource(Res.string.collection_error_message),
    onRetry = onRetry,
    modifier = modifier
      .fillMaxWidth()
      .height(MinSheetHeight),
  )
}

@Composable
private fun LoadedContent(
  variants: List<VariantCount>,
  onIncrementClick: (String) -> Unit,
  onDecrementClick: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier) {
    variants.forEach { variant ->
      CollectionCounterListItem(
        title = variantLabel(variant.name),
        count = variant.count,
        isIncrementEnabled = variant.isOffered,
        canDecrement = variant.plainCount > 0,
        onIncrementClick = { onIncrementClick(variant.name) },
        onDecrementClick = { onDecrementClick(variant.name) },
      )
    }
  }
}
