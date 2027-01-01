package app.deckbox.common.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.rememberCoroutineScope
import com.slack.circuit.retained.rememberRetained
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * A scope that ends when its screen is closed, and not while the screen is on the back stack.
 *
 * For a request that costs credits. An effect would be cancelled when the user looks at another screen, and then there
 * is no telling on return whether the request went out.
 */
@Composable
fun rememberRetainedCoroutineScope(): CoroutineScope {
  val dispatcher = rememberCoroutineScope().coroutineContext[ContinuationInterceptor]
  return rememberRetained { RetainedScope(CoroutineScope(SupervisorJob() + (dispatcher ?: EmptyCoroutineContext))) }
    .scope
}

private class RetainedScope(val scope: CoroutineScope) : RememberObserver {
  override fun onRemembered() = Unit
  override fun onForgotten() = scope.cancel()
  override fun onAbandoned() = scope.cancel()
}
