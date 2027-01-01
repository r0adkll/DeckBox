package app.deckbox.features.boosterpacks.ui

import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** A write can be refused, such as while the user's data is being deleted. That must not end the app. */
internal fun CoroutineScope.launchWrite(write: suspend () -> Unit) {
  launch {
    try {
      write()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark("BoosterPacks", LogPriority.WARN, throwable = e) { "Could not change the user's decks or booster packs" }
    }
  }
}
