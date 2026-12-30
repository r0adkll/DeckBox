package app.deckbox.common.settings

import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.ContributesTo

expect interface PreferencesPlatformComponent

@ContributesTo(AppScope::class)
interface SettingsComponent : PreferencesPlatformComponent
