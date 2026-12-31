// Copyright 2023, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared

import app.deckbox.core.di.UiScope
import app.deckbox.core.di.UserScope
import app.deckbox.shared.di.UiComponent
import app.deckbox.shared.root.DeckBoxContentWithInsets
import com.slack.circuit.foundation.Circuit
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.GraphExtension

@GraphExtension(UiScope::class)
interface WindowComponent : UiComponent {
  val deckBoxContent: DeckBoxContentWithInsets
  val circuit: Circuit

  @ContributesTo(UserScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun create(): WindowComponent
  }
}
