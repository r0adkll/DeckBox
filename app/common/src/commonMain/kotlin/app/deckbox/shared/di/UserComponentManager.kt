package app.deckbox.shared.di

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Creates the [UserComponent] of a session and keeps it in [ComponentHolder], in place of the last one. Starts the
 * session's upkeep of the user's cards in the background.
 */
@SingleIn(AppScope::class)
@Inject
class UserComponentManager(
  private val userComponentFactory: UserComponent.Factory,
  private val dispatcherProvider: DispatcherProvider,
) {

  private var current: UserComponent? = null

  fun create(userSession: UserSession) {
    val component = userComponentFactory.create(userSession)
    ComponentHolder.updateComponent(component)
    current?.coroutineScope?.cancel()
    current = component
    // Not on the caller's thread, which is the main one: this opens the databases
    component.coroutineScope.launch(dispatcherProvider.io) {
      try {
        component.userCards.value.keepCurrent()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        // The user's decks and collection say so themselves when they are opened, and the app has to start without them
        bark("UserComponentManager", LogPriority.ERROR, throwable = e) { "Could not look after the user's cards" }
      }
    }
  }
}
