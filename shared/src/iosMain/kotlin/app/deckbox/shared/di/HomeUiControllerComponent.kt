// Copyright 2023, Drew Heavner and the Deckbox project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared.di

import app.deckbox.core.di.ComponentHolder
import app.deckbox.core.di.UiScope
import app.deckbox.core.di.UserScope
import app.deckbox.shared.DeckBoxUiViewController
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.GraphExtension
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import platform.UIKit.UIViewController

@GraphExtension(UiScope::class)
interface HomeUiControllerComponent : UiComponent {
  val uiViewControllerFactory: () -> UIViewController

  @Provides
  @SingleIn(UiScope::class)
  fun uiViewController(deckBoxUiViewController: DeckBoxUiViewController): UIViewController = deckBoxUiViewController()

  @ContributesTo(UserScope::class)
  @GraphExtension.Factory
  interface Factory {
    fun create(): HomeUiControllerComponent
  }
}

/** Creates the view controller's graph; called from Swift (`iOSApp.swift`) after the app is initialized. */
fun createHomeUiControllerComponent(): HomeUiControllerComponent =
  ComponentHolder.component<HomeUiControllerComponent.Factory>().create()
