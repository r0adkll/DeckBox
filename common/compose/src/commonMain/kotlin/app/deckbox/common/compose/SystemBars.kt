package app.deckbox.common.compose

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/**
 * The status, navigation and caption bars. This equals `WindowInsets.systemBars` on Android and desktop.
 *
 * On iOS `systemBars` is the whole safe area, so in landscape it also has the left and right insets of the notch.
 * Our nested scaffolds do not consume insets, so those would be applied twice.
 */
val WindowInsets.Companion.deckBoxSystemBars: WindowInsets
  @Composable
  get() = statusBars.union(navigationBars).union(captionBar)
