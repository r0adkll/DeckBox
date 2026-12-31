package app.deckbox.shared.di

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides

/** Everything that belongs to one user. The activity, window and view controller components are its children. */
@GraphExtension(UserScope::class)
interface UserComponent {

  val currentUserSession: UserSession

  @ContributesTo(AppScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides userSession: UserSession): UserComponent
  }
}
