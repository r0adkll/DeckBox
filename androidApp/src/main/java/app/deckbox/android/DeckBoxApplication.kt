package app.deckbox.android

import android.app.Application
import app.deckbox.android.di.AndroidAppComponent
import app.deckbox.android.logging.AndroidBark
import app.deckbox.core.logging.Heartwood
import dev.zacsweers.metro.createGraphFactory

class DeckBoxApplication : Application() {

  override fun onCreate() {
    super.onCreate()
    Heartwood.grow(AndroidBark())
    createGraphFactory<AndroidAppComponent.Factory>().create(this).initializers.initialize()
  }
}
