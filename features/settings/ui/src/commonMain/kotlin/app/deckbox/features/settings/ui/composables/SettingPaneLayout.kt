package app.deckbox.features.settings.ui.composables

import DeckBoxAppBar
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.deckBoxSystemBars
import deckbox.features.settings.ui.generated.resources.Res
import deckbox.features.settings.ui.generated.resources.settings_back_content_description
import org.jetbrains.compose.resources.stringResource

/** The frame of every pane: its title above a scrolling column of settings. It has a back button if it stands alone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingPaneLayout(
  title: String,
  onBackClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  Scaffold(
    topBar = {
      DeckBoxAppBar(
        title = title,
        navigationIcon = { if (onBackClick != null) BackButton(onBackClick) },
        scrollBehavior = scrollBehavior,
      )
    },
    modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    contentWindowInsets = settingsWindowInsets,
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(paddingValues),
      content = content,
    )
  }
}

@Composable
internal fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
  IconButton(onClick = onClick, modifier = modifier) {
    Icon(
      Icons.AutoMirrored.Rounded.ArrowBack,
      contentDescription = stringResource(Res.string.settings_back_content_description),
    )
  }
}

/** In a compact window the app's bottom navigation already keeps the content above the system's navigation bar. */
internal val settingsWindowInsets: WindowInsets
  @Composable
  get() = if (LocalWindowSizeClass.current.widthSizeClass == WindowWidthSizeClass.Compact) {
    WindowInsets.deckBoxSystemBars.exclude(WindowInsets.navigationBars)
  } else {
    WindowInsets.deckBoxSystemBars
  }
