package app.deckbox.features.settings.ui

import DeckBoxAppBar
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.PlatformBackHandler
import app.deckbox.core.di.UiScope
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.ui.composables.BackButton
import app.deckbox.features.settings.ui.composables.SettingPaneListItem
import app.deckbox.features.settings.ui.composables.settingsWindowInsets
import app.deckbox.features.settings.ui.panes.AppearancePane
import app.deckbox.features.settings.ui.panes.GamesPane
import app.deckbox.features.settings.ui.panes.ScrydexPane
import app.deckbox.features.settings.ui.panes.gameName
import app.deckbox.features.settings.ui.panes.languageName
import com.slack.circuit.codegen.annotations.CircuitInject
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.settings_appearance_summary_dark
import deckbox.features.settings.ui.generated.resources.settings_appearance_summary_light
import deckbox.features.settings.ui.generated.resources.settings_appearance_summary_system
import deckbox.features.settings.ui.generated.resources.settings_games_summary
import deckbox.features.settings.ui.generated.resources.settings_title
import deckbox.features.settings.ui.generated.resources.settings_version
import org.jetbrains.compose.resources.stringResource

private val ListPaneWidth = 320.dp

/** An expanded window can still leave settings less room than this, beside an open detail screen. */
private val MinTwoPaneWidth = 640.dp

@CircuitInject(SettingsScreen::class, UiScope::class)
@Composable
fun SettingsUi(
  screen: SettingsScreen,
  state: SettingsUiState,
  modifier: Modifier = Modifier,
) {
  SettingsLayout(
    screen = screen,
    state = state,
    paneContent = { pane, onBackClick ->
      when (pane.page) {
        SettingsScreen.Page.Games -> GamesPane(state.games, state.eventSink, onBackClick)
        SettingsScreen.Page.Appearance -> AppearancePane(state.appearance, state.eventSink, onBackClick)
        SettingsScreen.Page.Scrydex -> {
          val scrydex = checkNotNull(state.scrydex) { "The Scrydex pane is listed without its state" }
          ScrydexPane(scrydex, state.eventSink, onBackClick)
        }
        else -> error("SettingsUi has no content for ${pane.page}")
      }
    },
    modifier = modifier,
  )
}

/**
 * The list of panes and the pane that is open: side by side where there is room, otherwise one at a time.
 *
 * [paneContent] draws a pane. It gets the action for its back button, or null when the list is beside it.
 */
@Composable
internal fun SettingsLayout(
  screen: SettingsScreen,
  state: SettingsUiState,
  paneContent: @Composable (pane: SettingsPane, onBackClick: (() -> Unit)?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val eventSink by rememberUpdatedState(state.eventSink)
  val isExpanded = LocalWindowSizeClass.current.widthSizeClass == WindowWidthSizeClass.Expanded
  var selectedPage by rememberSaveable { mutableStateOf<SettingsScreen.Page?>(null) }

  BoxWithConstraints(modifier.fillMaxSize()) {
    val isTwoPane = isExpanded && maxWidth >= MinTwoPaneWidth && state.panes.isNotEmpty()
    val openedPane = state.panes.find { it.page == screen.page }
    val shownPane = if (isTwoPane) {
      state.panes.find { it.page == selectedPage } ?: openedPane ?: state.panes.first()
    } else {
      openedPane
    }

    LaunchedEffect(isTwoPane) {
      if (!isTwoPane) selectedPage = null
    }
    LaunchedEffect(shownPane?.page) {
      eventSink(SettingsUiEvent.PageShown(shownPane?.page ?: SettingsScreen.Page.Root))
    }
    // A pane opened in a narrow window has the list below it on the back stack. Once both are visible, back leaves.
    PlatformBackHandler(enabled = isTwoPane && screen.page != SettingsScreen.Page.Root) {
      eventSink(SettingsUiEvent.Close)
    }

    when {
      isTwoPane && shownPane != null -> Row(Modifier.fillMaxSize()) {
        SettingsList(
          state = state,
          selectedPane = shownPane,
          onPaneClick = { selectedPage = it.page },
          onBackClick = { eventSink(SettingsUiEvent.Close) },
          modifier = Modifier
            .width(ListPaneWidth)
            .fillMaxHeight()
            .focusGroup(),
        )
        VerticalDivider()
        Crossfade(
          targetState = shownPane,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .focusGroup(),
        ) { pane ->
          paneContent(pane, null)
        }
      }

      shownPane != null -> paneContent(shownPane) { eventSink(SettingsUiEvent.Back) }

      else -> SettingsList(
        state = state,
        selectedPane = null,
        onPaneClick = { eventSink(SettingsUiEvent.PaneClick(it)) },
        onBackClick = { eventSink(SettingsUiEvent.Back) },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

/** [selectedPane] is null when the list is on its own, where a row opens its pane rather than selecting it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsList(
  state: SettingsUiState,
  selectedPane: SettingsPane?,
  onPaneClick: (SettingsPane) -> Unit,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  Scaffold(
    topBar = {
      DeckBoxAppBar(
        title = stringResource(Res.string.settings_title),
        navigationIcon = { BackButton(onBackClick) },
        scrollBehavior = scrollBehavior,
      )
    },
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    contentWindowInsets = settingsWindowInsets,
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .verticalScroll(rememberScrollState())
        .padding(paddingValues)
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Column(
        modifier = if (selectedPane != null) Modifier.selectableGroup() else Modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (pane in state.panes) {
          SettingPaneListItem(
            icon = { Icon(pane.icon, contentDescription = null) },
            title = { Text(stringResource(pane.title)) },
            subtitle = state.summaryOf(pane)?.let { summary -> { Text(summary) } },
            onClick = { onPaneClick(pane) },
            selected = selectedPane?.let { it == pane },
          )
        }
      }
      Text(
        text = stringResource(
          Res.string.settings_version,
          state.applicationInfo.versionName,
          state.applicationInfo.versionCode,
        ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
      )
    }
  }
}

/** The line under a pane's title in the list, which says how it is set now. */
@Composable
private fun SettingsUiState.summaryOf(pane: SettingsPane): String? = when (pane.page) {
  SettingsScreen.Page.Games -> games.games.map { (game, languages) ->
    val enabled = languages.filter { it.enabled }.map { languageName(it.code) }
    stringResource(Res.string.settings_games_summary, gameName(game), enabled.joinToString())
  }.joinToString(" · ")
  SettingsScreen.Page.Appearance -> stringResource(
    when (appearance.themeMode) {
      ThemeMode.System -> Res.string.settings_appearance_summary_system
      ThemeMode.Light -> Res.string.settings_appearance_summary_light
      ThemeMode.Dark -> Res.string.settings_appearance_summary_dark
    },
  )
  else -> null
}
