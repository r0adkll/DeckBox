package app.deckbox.features.settings.impl

import app.deckbox.core.di.AppScope
import app.deckbox.features.settings.api.SessionSettings
import com.russhwolf.settings.ObservableSettings
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<SessionSettings>())
@Inject
class SessionSettingsImpl(
  @ForScope(AppScope::class) override val settings: ObservableSettings,
  @ForScope(AppScope::class) override val scope: CoroutineScope,
  private val flusher: SettingsFlusher,
) : SessionSettings, AppSettings() {

  @OptIn(ExperimentalUuidApi::class)
  override val anonymousSessionId: String by stringSetting(
    key = KEY_ANONYMOUS_SESSION_ID,
    // The id names the user database, so it has to be saved before anything can create a file with it.
    onInitialized = { flusher.flush() },
  ) { Uuid.random().toString() }
}

internal const val KEY_ANONYMOUS_SESSION_ID = "anonymous_session_id"
