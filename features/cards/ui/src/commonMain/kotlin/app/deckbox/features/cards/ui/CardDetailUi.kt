package app.deckbox.features.cards.ui

import DeckBoxAppBar
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.deckbox.common.compose.deckBoxSystemBars
import app.deckbox.common.compose.extensions.applyHoloAndDragEffect
import app.deckbox.common.compose.icons.rounded.AddBoosterPack
import app.deckbox.common.compose.icons.rounded.AddCard
import app.deckbox.common.compose.icons.rounded.AddDeck
import app.deckbox.common.compose.icons.rounded.SubtractCard
import app.deckbox.common.compose.imageloading.isLoading
import app.deckbox.common.compose.message.UiMessageSnackBarEmitter
import app.deckbox.common.compose.overlays.showBottomSheetScreen
import app.deckbox.common.compose.widgets.CardAspectRatio
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogNoticeSubject
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.DismissableSnackbarHost
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.common.compose.widgets.description
import app.deckbox.common.compose.widgets.printedText
import app.deckbox.common.compose.widgets.rememberRetainedPagingItems
import app.deckbox.common.compose.widgets.spokenName
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.ui.CardDetailUiEvent.AddToBoosterPack
import app.deckbox.features.cards.ui.CardDetailUiEvent.AddToDeck
import app.deckbox.features.cards.ui.CardDetailUiEvent.CardClick
import app.deckbox.features.cards.ui.CardDetailUiEvent.ClearUiMessage
import app.deckbox.features.cards.ui.CardDetailUiEvent.DecrementCount
import app.deckbox.features.cards.ui.CardDetailUiEvent.IncrementCount
import app.deckbox.features.cards.ui.CardDetailUiEvent.LoadRelated
import app.deckbox.features.cards.ui.CardDetailUiEvent.NavigateBack
import app.deckbox.features.cards.ui.CardDetailUiEvent.NewBoosterPack
import app.deckbox.features.cards.ui.CardDetailUiEvent.NewDeck
import app.deckbox.features.cards.ui.composables.CollectionCard
import app.deckbox.features.cards.ui.composables.ErrorBox
import app.deckbox.features.cards.ui.composables.InfoCard
import app.deckbox.features.cards.ui.composables.RelatedCards
import app.deckbox.features.cards.ui.composables.RelatedCardsOffer
import app.deckbox.features.cards.ui.pager.LocalCardPagerBottomOffset
import app.deckbox.features.cards.ui.pager.LocalCardPagerEnabled
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.games.api.ui.GameScope
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.ui.pricing.PriceCard
import coil3.compose.rememberAsyncImagePainter
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.overlay.LocalOverlayHost
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.card_count_in_deck
import deckbox.features.cards.ui.generated.resources.card_error_label
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@CircuitInject(CardDetailScreen::class, UiScope::class)
@Composable
internal fun CardDetail(
  state: CardDetailUiState,
  modifier: Modifier = Modifier,
) = GameScope(state.game) {
  CardDetailContent(state, modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardDetailContent(
  state: CardDetailUiState,
  modifier: Modifier = Modifier,
) {
  val card = state.card.dataOrNull
  val eventSink = state.eventSink

  val coroutineScope = rememberCoroutineScope()
  val overlayHost = LocalOverlayHost.current
  val snackbarHostState = remember { SnackbarHostState() }

  // Emit any uiMessage's to the provided Snackbar
  UiMessageSnackBarEmitter(
    uiMessage = state.uiMessage,
    snackbarHostState = snackbarHostState,
    onEmit = { msg -> eventSink(ClearUiMessage(msg.id)) },
  )

  val pagerBottomOffset = LocalCardPagerBottomOffset.current
  val pagerIsEnabled = LocalCardPagerEnabled.current

  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  Scaffold(
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      DeckBoxAppBar(
        title = state.deckState?.let {
          pluralStringResource(Res.plurals.card_count_in_deck, it.count, it.count)
        } ?: "",
        navigationIcon = {
          IconButton(
            onClick = { eventSink(NavigateBack) },
          ) {
            Icon(
              if (pagerIsEnabled) {
                Icons.Rounded.Close
              } else {
                Icons.AutoMirrored.Rounded.ArrowBack
              },
              contentDescription = null,
            )
          }
        },
        actions = {
          if (state.deckState != null) {
            IconButton(
              enabled = state.deckState.count > 0,
              onClick = { eventSink(DecrementCount) },
            ) {
              Icon(
                Icons.Rounded.SubtractCard,
                contentDescription = null,
              )
            }
            IconButton(
              enabled = card != null,
              onClick = { eventSink(IncrementCount) },
            ) {
              Icon(
                Icons.Rounded.AddCard,
                contentDescription = null,
              )
            }
          } else {
            IconButton(
              enabled = card != null,
              onClick = {
                coroutineScope.launch {
                  when (val result = overlayHost.showBottomSheetScreen(BoosterPackPickerScreen(state.game))) {
                    BoosterPackPickerScreen.Response.NewPack -> eventSink(NewBoosterPack)
                    is BoosterPackPickerScreen.Response.Pack -> eventSink(AddToBoosterPack(result))
                    null -> Unit // Do nothing
                  }
                }
              },
            ) {
              Icon(
                Icons.Rounded.AddBoosterPack,
                contentDescription = null,
              )
            }
            IconButton(
              enabled = card != null,
              onClick = {
                coroutineScope.launch {
                  when (val result = overlayHost.showBottomSheetScreen(DeckPickerScreen(state.game))) {
                    DeckPickerScreen.Response.NewDeck -> eventSink(NewDeck)
                    is DeckPickerScreen.Response.Deck -> eventSink(AddToDeck(result))
                    null -> Unit // Do nothing
                  }
                }
              },
            ) {
              Icon(
                Icons.Rounded.AddDeck,
                contentDescription = null,
              )
            }
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
    floatingActionButton = {
      val isFavorite = state.isFavorite
      val containerColor by animateColorAsState(
        if (isFavorite) {
          MaterialTheme.colorScheme.tertiaryContainer
        } else {
          MaterialTheme.colorScheme.surfaceVariant
        },
      )
      val contentColor by animateColorAsState(
        if (isFavorite) {
          MaterialTheme.colorScheme.tertiary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      )
      // Marking a card stores it, so it has to be loaded first
      if (card != null || isFavorite) {
        FloatingActionButton(
          onClick = {
            eventSink(CardDetailUiEvent.Favorite(!isFavorite))
          },
          containerColor = containerColor,
          contentColor = contentColor,
        ) {
          Icon(
            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = null,
          )
        }
      }
    },
    snackbarHost = {
      DismissableSnackbarHost(hostState = snackbarHostState)
    },
    contentWindowInsets = WindowInsets.deckBoxSystemBars
      .add(WindowInsets(bottom = pagerBottomOffset)),
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .padding(
          PaddingValues(
            start = paddingValues.calculateStartPadding(LayoutDirection.Ltr),
            end = paddingValues.calculateEndPadding(LayoutDirection.Ltr),
            top = paddingValues.calculateTopPadding(),
          ),
        )
        .verticalScroll(rememberScrollState()),
    ) {
      CardImage(
        url = state.cardImageUrl,
        description = spokenName(state.cardName, card?.nameEn, state.language),
        modifier = Modifier
          .fillMaxWidth()
          .padding(
            horizontal = 32.dp,
          )
          .zIndex(2f)
          .applyHoloAndDragEffect(),
      )

      Spacer(Modifier.height(16.dp))

      InfoCard(
        name = printedText(state.cardName, state.language),
        card = card,
        textMode = state.textMode,
        canSwitchText = state.canSwitchText,
        isUntranslated = state.isUntranslated,
        onTextModeChange = { eventSink(CardDetailUiEvent.SwitchText(it)) },
        onOpenExpansion = { eventSink(CardDetailUiEvent.OpenExpansion) },
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      val onOpenSettings = { eventSink(CardDetailUiEvent.OpenDirectModeSettings) }
        .takeIf { state.catalog.canOpenSettings }
      val blocked = state.catalog.blocked
      if (state.card is LoadState.Error) {
        Spacer(Modifier.height(16.dp))
        if (blocked != null) {
          CatalogNotice(blocked, onOpenSettings, onRefresh = {})
        } else {
          ErrorBox(stringResource(Res.string.card_error_label))
        }
      }

      Spacer(Modifier.height(16.dp))
      CollectionCard(
        variants = state.collection,
        onIncrementClick = { variant ->
          eventSink(CardDetailUiEvent.IncrementCollectionCount(variant))
        },
        onDecrementClick = { variant ->
          eventSink(CardDetailUiEvent.DecrementCollectionCount(variant))
        },
        modifier = Modifier.padding(horizontal = 16.dp),
      )

      // For a card that is not stored it was said above
      if (state.card !is LoadState.Error || blocked == null) {
        Spacer(Modifier.height(16.dp))
        PriceCard(
          state = state.prices,
          onSelectVariant = { eventSink(CardDetailUiEvent.SelectVariant(it)) },
          onRetry = { eventSink(CardDetailUiEvent.RetryPrices) },
          onRefresh = { eventSink(CardDetailUiEvent.RefreshPrices) },
          onOpenSettings = onOpenSettings,
          connectScrydex = {
            if (blocked != null) {
              CatalogNotice(blocked, onOpenSettings, onRefresh = {}, subject = CatalogNoticeSubject.Prices)
            }
          },
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }

      state.related.forEach { row ->
        // Not the row itself, which changes while it loads
        key(row.query) {
          Spacer(Modifier.height(16.dp))
          val title = LocalGameUi.current.label(row.label)
          when (row) {
            is RelatedRow.Cards -> RelatedCards(
              cards = rememberRetainedPagingItems(row.cards),
              title = title,
              onCardClick = { eventSink(CardClick(it)) },
            )
            is RelatedRow.NotLoaded -> RelatedCardsOffer(
              offer = row,
              title = title,
              onLoad = { eventSink(LoadRelated(row.query)) },
            )
          }
        }
      }

      state.relatedBlocked?.let {
        Spacer(Modifier.height(16.dp))
        CatalogNotice(it, onOpenSettings, onRefresh = {})
      }

      Spacer(Modifier.height(88.dp))
      Spacer(
        Modifier
          .padding(bottom = paddingValues.calculateBottomPadding())
          .windowInsetsBottomHeight(WindowInsets.navigationBars),
      )
    }
  }
}

@Composable
private fun CardImage(
  url: String?,
  description: AnnotatedString,
  modifier: Modifier = Modifier,
) {
  val painter = key(url) { url?.let { rememberAsyncImagePainter(it) } }
  val imageState = key(url) { painter?.state?.collectAsState()?.value }
  Box(
    modifier = modifier,
  ) {
    if (painter != null) {
      Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
          .fillMaxWidth()
          .semantics { role = Role.Image }
          .description(description),
      )
    }

    if (imageState == null || imageState.isLoading) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(CardAspectRatio)
          .background(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(32.dp),
          ),
      ) {
        SpinningPokeballLoadingIndicator(
          size = ContentLoadingSize,
          modifier = Modifier.align(Alignment.Center),
        )
      }
    }
  }
}
