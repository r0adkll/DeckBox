package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import app.deckbox.core.di.UserScope
import app.deckbox.core.session.UserSession
import app.deckbox.features.settings.api.UserSettingsStore
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<UserSettingsStore>())
@Inject
class DefaultUserSettingsStore(
  @ForScope(AppScope::class) private val settings: ObservableSettings,
) : UserSettingsStore {

  override fun clear(sessionId: String) = UserPrefixedSettings(settings, sessionId).clear()
}

@ContributesTo(UserScope::class)
interface UserSettingsComponent {

  @ForScope(UserScope::class)
  @SingleIn(UserScope::class)
  @Provides
  fun provideUserSettings(
    userSession: UserSession,
    @ForScope(AppScope::class) settings: ObservableSettings,
  ): ObservableSettings = UserPrefixedSettings(settings, userSession.id)
}
