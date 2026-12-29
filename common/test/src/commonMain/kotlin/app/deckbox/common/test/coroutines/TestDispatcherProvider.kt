package app.deckbox.common.test.coroutines

import app.deckbox.core.coroutines.DispatcherProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope

/**
 * A [DispatcherProvider] whose dispatchers are all [dispatcher].
 *
 * Inside `runTest`, use [TestScope.asTestDispatcherProvider] instead. A [dispatcher] that does not
 * share the `runTest` scheduler is never advanced by it, so the test can hang until it times out.
 */
fun testDispatcherProvider(
  dispatcher: TestDispatcher,
): DispatcherProvider = DispatcherProvider(
  io = dispatcher,
  databaseWrite = dispatcher,
  databaseRead = dispatcher,
  computation = dispatcher,
  main = dispatcher,
)

/**
 * A [DispatcherProvider] that runs everything on this [TestScope]'s scheduler, so that work
 * dispatched through it is controlled by the enclosing `runTest`.
 */
fun TestScope.asTestDispatcherProvider(): DispatcherProvider {
  return testDispatcherProvider(StandardTestDispatcher(testScheduler))
}
