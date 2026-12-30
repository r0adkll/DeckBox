package app.deckbox.shared.di

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** Creates the [UserComponent] of a session and keeps it in [ComponentHolder], in place of the last one. */
@SingleIn(AppScope::class)
@Inject
class UserComponentManager(
  private val userComponentFactory: UserComponent.Factory,
) {

  fun create(userSession: UserSession) {
    ComponentHolder.updateComponent(userComponentFactory.create(userSession))
  }
}
