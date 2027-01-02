package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Has screen readers say [text], once they are done with what they say, each time [occurrence] changes. It is for news
 * that is not on the screen as text, and draws nothing.
 *
 * Keep it in the composition also while there is nothing to say, because what is announced is a change.
 *
 * @param occurrence how often it happened. Nothing is said of 0
 */
@Composable
fun Announcement(text: String, occurrence: Int, modifier: Modifier = Modifier) {
  var isSaid by remember { mutableStateOf(false) }
  LaunchedEffect(occurrence) {
    isSaid = false
    if (occurrence == 0) return@LaunchedEffect
    delay(GAP_MS)
    isSaid = true
    delay(KEPT_MS)
    isSaid = false
  }
  Spacer(
    modifier
      // Android leaves out what has no size
      .size(1.dp)
      .semantics {
        liveRegion = LiveRegionMode.Polite
        if (isSaid && text.isNotEmpty()) contentDescription = text
      },
  )
}

/** Without a gap the same text twice is no change. Android compares every 100 ms. */
private const val GAP_MS = 150L

/** Then it goes, so that nobody comes across it later. */
private const val KEPT_MS = 5_000L
