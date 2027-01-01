package app.deckbox.shared.di

import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.GrandFatherTime
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.ui.GameUi
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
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

interface CoreComponent : CatalogApiComponent {

  val initializers: AppInitializers
  val userComponentManager: UserComponentManager

  /** The games this build supports. Only settings uses them until the switch-over (#440). */
  val gameDefinitions: GameDefinitions

  /** What each of them draws and words, for `LocalGameUis`. */
  val gameUis: Map<Game, GameUi>

  /** The user's Scrydex key and the credits it spends. Settings shows them once the store accepts keys (#496). */
  val scrydexCredentialStore: ScrydexCredentialStore
  val directModeUsage: DirectModeUsage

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

  /** From the data source the platform states, so that settings and the repositories cannot disagree. */
  @Provides
  fun provideCatalogMode(capabilities: SettingsCapabilities): CatalogMode = when (capabilities.dataSource) {
    is DataSource.Backend -> CatalogMode.Backend
    DataSource.Direct -> CatalogMode.Direct
  }
}
