package app.deckbox.shared.di

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import app.deckbox.features.cards.api.user.UserCardRepository
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/** Everything that belongs to one user. The activity, window and view controller components are its children. */
@GraphExtension(UserScope::class)
interface UserComponent {

  val currentUserSession: UserSession

  /** Runs for as long as the session. [UserComponentManager] cancels it when another session replaces this one. */
  @ForScope(UserScope::class)
  val coroutineScope: CoroutineScope

  /** Lazy, because creating it opens the user and catalog databases. */
  val userCards: Lazy<UserCardRepository>

  @ForScope(UserScope::class)
  @SingleIn(UserScope::class)
  @Provides
  fun provideUserCoroutineScope(
    dispatcherProvider: DispatcherProvider,
  ): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcherProvider.computation)

  @ContributesTo(AppScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides userSession: UserSession): UserComponent
  }
}
