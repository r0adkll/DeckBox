// Copyright 2023, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import app.deckbox.common.compose.imageloading.desktopImageCacheDirectory
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.logging.bark
import app.deckbox.db.DesktopDatabaseFile
import app.deckbox.db.catalog.DesktopCatalogDirectory
import app.deckbox.db.user.DesktopUserDatabaseDirectory
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.shared.DesktopApplicationComponent
import app.deckbox.shared.WindowComponent
import app.deckbox.shared.navigator.openSettings
import app.deckbox.shared.root.firstBackStack
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import com.slack.circuit.foundation.rememberDefaultCircuitSaver
import dev.zacsweers.metro.createGraphFactory
import java.awt.Desktop
import java.net.URI

fun main() = application {
  val applicationComponent = remember {
    val dataDirectory = DesktopCatalogDirectory.default()
    createGraphFactory<DesktopApplicationComponent.Factory>().create(
      DesktopDatabaseFile.default(),
      dataDirectory,
      DesktopUserDatabaseDirectory(dataDirectory.file),
      desktopImageCacheDirectory(),
    ).also { it.initializers.initialize() }
  }

  Window(
    title = "DeckBox",
    onCloseRequest = ::exitApplication,
  ) {
    val component: WindowComponent = remember(applicationComponent) {
      ComponentHolder.component<WindowComponent.Factory>().create()
    }

    val backstack = rememberSaveableBackStack(
      remember { firstBackStack() },
      circuitSaver = rememberDefaultCircuitSaver(),
    )
    val navigator = rememberCircuitNavigator(
      backstack,
      onRootPop = { /* no-op */ },
      // Escape goes back. Only in settings for now: on other screens it would also skip an open filter or sheet, because
      // PlatformBackHandler does nothing on desktop.
      enableBackHandler = backstack.topRecord?.screen is SettingsScreen,
    )

    PreferencesMenu(onOpenPreferences = navigator::openSettings)

    component.deckBoxContent(
      backstack,
      navigator,
      { url ->
        try {
          val uri = URI(url)
          val dt = Desktop.getDesktop()
          dt.browse(uri)
        } catch (ex: Exception) {
          bark(throwable = ex) { "Unable to open URL" }
        }
      },
      WindowInsets(
        top = 24.dp,
        bottom = 24.dp,
      ),
      Modifier,
    )
  }
}
