package app.deckbox.common.test.turbine

import app.cash.turbine.ReceiveTurbine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle

/**
 * Runs all pending work on [scope], including delays, then returns the latest item and drops the ones
 * before it. Use it when only the state a presenter settles on matters. Fails if nothing was emitted
 * since the last item was consumed, or if the flow completed or threw.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun <T> ReceiveTurbine<T>.awaitSettledItem(scope: TestScope): T {
  scope.advanceUntilIdle()
  return expectMostRecentItem()
}
