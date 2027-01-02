package app.deckbox.network.direct

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withContext

/**
 * Lets callers that want the same thing at the same time share one call, so that it is paid for once.
 *
 * A call goes on while any caller waits for it, and is cancelled when the last one goes away. Once it has ended, the
 * next caller starts a new one.
 *
 * @param scope lives as long as the app
 * @param context what calls run in
 */
internal class SharedCalls(
  private val scope: CoroutineScope,
  private val context: CoroutineContext,
) {

  private class Call {
    var callers = 0
    lateinit var outcome: Deferred<Result<Result<*>>>
  }

  /** Used only in [locked], as is what a [Call] holds. */
  private val running = mutableMapOf<Any, Call>()

  /** @param key equal for the same thing, which has to be of the same type [T] */
  suspend fun <T> share(key: Any, block: suspend () -> Result<T>): Result<T> {
    val call = locked {
      val call = running.getOrPut(key) {
        Call().also { new ->
          // What is thrown travels as a value, because a failed `async` would cancel a scope without a supervisor
          new.outcome = scope.async(context) {
            runCatching { block() }.also { locked { remove(key, new) } }
          }
        }
      }
      call.also { it.callers++ }
    }
    try {
      @Suppress("UNCHECKED_CAST")
      return call.outcome.await().getOrThrow() as Result<T>
    } finally {
      val isAbandoned = locked {
        call.callers--
        (call.callers == 0).also { if (it) remove(key, call) }
      }
      // Until it has ended, so that its credits are settled
      if (isAbandoned) withContext(NonCancellable) { call.outcome.cancelAndJoin() }
    }
  }

  private fun remove(key: Any, call: Call) {
    if (running[key] === call) running.remove(key)
  }

  private inline fun <T> locked(block: () -> T): T = synchronized(running, block)
}
