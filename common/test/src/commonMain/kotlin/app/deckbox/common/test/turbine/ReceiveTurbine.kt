package app.deckbox.common.test.turbine

import app.cash.turbine.Event
import app.cash.turbine.ReceiveTurbine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle

/**
 * Awaits the first item that matches [predicate]. Presenters emit once per recomposition, so a single
 * change can take several items to arrive; every item before the match must satisfy [pending], and any
 * other intermediate state fails the test.
 */
suspend fun <T> ReceiveTurbine<T>.awaitItemMatching(
  pending: (T) -> Boolean,
  predicate: (T) -> Boolean,
): T {
  while (true) {
    val item = awaitItem()
    if (predicate(item)) return item
    if (!pending(item)) throw AssertionError("Unexpected intermediate item: $item")
  }
}

/**
 * Runs all pending work on [scope], then cancels and returns every item that was not consumed yet. Use
 * it to assert that something did not change. Fails if the flow completed or threw.
 */
@OptIn(ExperimentalCoroutinesApi::class)
suspend fun <T> ReceiveTurbine<T>.cancelAndConsumeSettledItems(scope: TestScope): List<T> {
  scope.advanceUntilIdle()
  return cancelAndConsumeRemainingEvents().map { event ->
    when (event) {
      is Event.Item -> event.value
      else -> throw AssertionError("Expected only items but found $event")
    }
  }
}
