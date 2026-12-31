// Copyright 2022, Google LLC, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.android.di

import android.app.Activity
import androidx.core.os.ConfigurationCompat
import app.deckbox.core.di.UiScope
import app.deckbox.core.di.UserScope
import app.deckbox.shared.di.UiComponent
import app.deckbox.shared.root.DeckBoxContent
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides
import java.util.Locale

@GraphExtension(UiScope::class)
interface ActivityComponent : UiComponent {
  val deckBoxContent: DeckBoxContent

  @Provides
  fun provideActivityLocale(activity: Activity): Locale {
    return ConfigurationCompat.getLocales(activity.resources.configuration)
      .get(0) ?: Locale.getDefault()
  }

  @ContributesTo(UserScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun create(@Provides activity: Activity): ActivityComponent
  }
}
