package app.deckbox.ui.expansions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import com.slack.circuit.retained.rememberRetained
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** @property retry loads again, and shows that it is loading */
internal class RetriedLoad<T>(val state: LoadState<out T>, val retry: () -> Unit)

/**
 * Collects what [load] gives, and keeps the last value while the screen is on the back stack.
 *
 * @param input what [load] depends on. Another one starts over
 */
@Composable
internal fun <T> rememberRetriedLoad(input: Any, load: () -> Flow<T>): RetriedLoad<T> {
  var attempt by rememberRetained { mutableIntStateOf(0) }
  var state by rememberRetained(input, attempt) { mutableStateOf<LoadState<out T>>(LoadState.Loading) }
  LaunchedEffect(input, attempt) {
    load()
      .catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Nothing to show for $input" }
        state = LoadState.Error
      }
      .collect { state = LoadState.Loaded(it) }
  }
  return RetriedLoad(state, retry = { attempt++ })
}
