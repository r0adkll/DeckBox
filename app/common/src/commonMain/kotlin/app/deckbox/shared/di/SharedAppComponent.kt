package app.deckbox.shared.di

import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.GrandFatherTime
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.ui.GameUi
import app.deckbox.shared.initializer.AppInitializers
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob

interface SharedAppComponent : CoreComponent

interface CoreComponent {

  val initializers: AppInitializers
  val userComponentManager: UserComponentManager

  /** The games this build supports. Nothing injects them until the switch-over (#440). */
  val gameDefinitions: Map<Game, GameDefinition>

  /** What each of them draws and words, for `LocalGameUis`. Unused until the switch-over too. */
  val gameUis: Map<Game, GameUi>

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

  @ForScope(AppScope::class)
  @SingleIn(AppScope::class)
  @Provides
  fun provideApplicationCoroutineScope(
    dispatcherProvider: DispatcherProvider,
  ): CoroutineScope = CoroutineScope(SupervisorJob() + dispatcherProvider.computation)

  @SingleIn(AppScope::class)
  @Provides
  fun provideFatherTime(): FatherTime = GrandFatherTime
}
