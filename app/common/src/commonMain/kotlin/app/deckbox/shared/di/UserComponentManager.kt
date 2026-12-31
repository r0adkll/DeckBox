package app.deckbox.shared.di

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.cancel

/** Creates the [UserComponent] of a session and keeps it in [ComponentHolder], in place of the last one. */
@SingleIn(AppScope::class)
@Inject
class UserComponentManager(
  private val userComponentFactory: UserComponent.Factory,
) {

  private var current: UserComponent? = null

  fun create(userSession: UserSession) {
    val component = userComponentFactory.create(userSession)
    ComponentHolder.updateComponent(component)
    current?.coroutineScope?.cancel()
    current = component
  }
}
