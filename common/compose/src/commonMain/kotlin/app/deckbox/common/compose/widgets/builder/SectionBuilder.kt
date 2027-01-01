package app.deckbox.common.compose.widgets.builder

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.PlatformBackHandler
import app.deckbox.common.compose.extensions.plus
import app.deckbox.common.compose.widgets.ContentLoadingSize
import app.deckbox.common.compose.widgets.EditingAppBar
import app.deckbox.common.compose.widgets.ErrorView
import app.deckbox.common.compose.widgets.SpinningPokeballLoadingIndicator
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.coroutines.LoadState
import app.deckbox.games.api.CardSuggestion
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.builder_back
import deckbox.common.compose.generated.resources.builder_edit_cards
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the header of a [SectionBuilder] warns of. */
enum class BuilderMark {
  /** At least one rule is broken. */
  Problems,

  /** No rule is known to be broken, but something could not be checked. */
  Unchecked,
}

/** Room for the floating action button below the last card. */
private val ButtonSpace = 88.dp

/**
 * The whole screen of the deck and booster pack builders: the name as its title, a [SectionList] with an editing mode,
 * and a bottom sheet whose header has the format and the counts.
 *
 * @param title drawn in the app bar, usually [name] or a text for a deck without one
 * @param errorMessage shown with a retry button, which calls [onRetry], when [sections] failed
 * @param counters from the game's definition, in the sheet's header
 * @param bottomSheetContent below the field for the name
 * @param mark why the header is marked; null for no mark. The issues themselves belong in [bottomSheetContent]
 * @param format the deck's format in the sheet's header. Null for none, as for a game without legality data
 * @param onTipClick null turns tips off. This, [suggestedCards], [onSuggestionClick], [uncheckedCards] and
 * [headerContent] are as for [SectionList]
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectionBuilder(
  sections: LoadState<out ImmutableList<DeckSection>>,
  counters: ImmutableList<DeckCounter>,
  slots: BuilderSlots,
  title: AnnotatedString,
  name: TextFieldValue,
  onNameChange: (TextFieldValue) -> Unit,
  onNavClick: () -> Unit,
  onCardClick: (Stacked<Card>) -> Unit,
  onAddCardClick: (Stacked<Card>) -> Unit,
  onRemoveCardClick: (Stacked<Card>) -> Unit,
  errorMessage: String,
  onRetry: () -> Unit,
  floatingActionButton: @Composable (isScrolled: Boolean) -> Unit,
  modifier: Modifier = Modifier,
  onTipClick: ((DeckTip) -> Unit)? = null,
  suggestedCards: ImmutableMap<CardKey, Card> = persistentMapOf(),
  onSuggestionClick: (CardSuggestion) -> Unit = {},
  uncheckedCards: ImmutableSet<CardKey> = persistentSetOf(),
  mark: BuilderMark? = null,
  format: Label? = null,
  columns: Int = DEFAULT_BUILDER_COLUMNS,
  cardSpacing: Dp = DefaultBuilderCardSpacing,
  topBarActions: @Composable RowScope.() -> Unit = {},
  headerContent: LazyGridScope.() -> Unit = {},
  bottomSheetContent: @Composable ColumnScope.() -> Unit = {},
) {
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val scaffoldState = rememberBottomSheetScaffoldState()
  val nameFocusRequester = remember { FocusRequester() }
  val gridState = rememberLazyGridState()
  val sheetPeekHeight = builderSheetHeaderHeight() +
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  val isSheetCollapsed = scaffoldState.bottomSheetState.currentValue == SheetValue.PartiallyExpanded
  LaunchedEffect(isSheetCollapsed) {
    if (isSheetCollapsed) focusManager.clearFocus()
  }

  // Going back leaves the editing mode first
  var isEditing by remember { mutableStateOf(false) }
  PlatformBackHandler(enabled = isEditing, onBack = { isEditing = false })

  BottomSheetScaffold(
    scaffoldState = scaffoldState,
    topBar = {
      Crossfade(isEditing) { isEditingBar ->
        if (isEditingBar) {
          EditingAppBar(onExitClick = { isEditing = false }, scrollBehavior = scrollBehavior)
        } else {
          BuilderAppBar(
            title = title,
            onTitleClick = {
              coroutineScope.launch {
                scaffoldState.bottomSheetState.expand()
                nameFocusRequester.requestFocus()
              }
            },
            onNavClick = onNavClick,
            onEditClick = { isEditing = true },
            scrollBehavior = scrollBehavior,
            actions = topBarActions,
          )
        }
      }
    },
    sheetContent = {
      SectionBuilderSheet(
        total = sections.dataOrNull.orEmpty().sumOf { it.count },
        counters = counters,
        slots = slots,
        mark = mark,
        format = format,
        name = name,
        onNameChange = onNameChange,
        nameFocusRequester = nameFocusRequester,
        onHeaderClick = { coroutineScope.launch { scaffoldState.bottomSheetState.expand() } },
        content = bottomSheetContent,
      )
    },
    sheetDragHandle = null,
    sheetPeekHeight = sheetPeekHeight,
    sheetTonalElevation = 3.dp,
    modifier = modifier
      .nestedScroll(scrollBehavior.nestedScrollConnection)
      .pointerInput(Unit) {
        detectTapGestures {
          isEditing = false
          focusManager.clearFocus()
        }
      },
  ) { paddingValues ->
    Box(Modifier.fillMaxSize()) {
      when (sections) {
        is LoadState.Loaded -> SectionList(
          sections = sections.data,
          slots = slots,
          onCardClick = onCardClick,
          isEditing = isEditing,
          onCardLongClick = { isEditing = true },
          onAddCardClick = onAddCardClick,
          onRemoveCardClick = onRemoveCardClick,
          onTipClick = onTipClick,
          suggestedCards = suggestedCards,
          onSuggestionClick = onSuggestionClick,
          uncheckedCards = uncheckedCards,
          state = gridState,
          columns = columns,
          cardSpacing = cardSpacing,
          contentPadding = paddingValues + PaddingValues(bottom = ButtonSpace),
          headerContent = headerContent,
        )
        LoadState.Error -> ErrorView(
          message = errorMessage,
          onRetry = onRetry,
          modifier = Modifier.padding(paddingValues),
        )
        LoadState.Loading -> SpinningPokeballLoadingIndicator(
          size = ContentLoadingSize,
          modifier = Modifier.padding(paddingValues).align(Alignment.Center),
        )
      }

      val isScrolled by remember { derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
      AnimatedVisibility(
        visible = !isEditing,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = sheetPeekHeight + 16.dp),
      ) {
        floatingActionButton(isScrolled)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BuilderAppBar(
  title: AnnotatedString,
  onTitleClick: () -> Unit,
  onNavClick: () -> Unit,
  onEditClick: () -> Unit,
  scrollBehavior: TopAppBarScrollBehavior,
  actions: @Composable RowScope.() -> Unit,
) {
  LargeTopAppBar(
    title = { Text(title, Modifier.clickable(onClick = onTitleClick)) },
    navigationIcon = {
      IconButton(onClick = onNavClick) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.builder_back))
      }
    },
    actions = {
      actions()
      IconButton(onClick = onEditClick) {
        Icon(Icons.Rounded.Edit, contentDescription = stringResource(Res.string.builder_edit_cards))
      }
    },
    scrollBehavior = scrollBehavior,
  )
}
