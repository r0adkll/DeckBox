package app.deckbox.shared.di

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.GrandFatherTime
import app.deckbox.shared.initializer.AppInitializers
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO

interface SharedAppComponent : CoreComponent

interface CoreComponent {

  val initializers: AppInitializers
  val userComponentManager: UserComponentManager

  @OptIn(ExperimentalCoroutinesApi::class)
  @SingleIn(AppScope::class)
  @Provides
  fun provideCoroutineDispatchers(): DispatcherProvider = DispatcherProvider(
    io = Dispatchers.IO,
    databaseWrite = Dispatchers.IO.limitedParallelism(1),
    databaseRead = Dispatchers.IO.limitedParallelism(4),
    computation = Dispatchers.Default,
    main = Dispatchers.Main,
  )

  @SingleIn(AppScope::class)
  @Provides
  fun provideFatherTime(): FatherTime = GrandFatherTime
}
