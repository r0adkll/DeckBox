// Copyright 2023, Google LLC, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared

import androidx.compose.ui.unit.Density
import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.app.Flavor
import app.deckbox.core.di.AppScope
import app.deckbox.db.DesktopDatabaseFile
import app.deckbox.db.catalog.DesktopCatalogDirectory
import app.deckbox.db.user.DesktopUserDatabaseDirectory
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.infra.secrets.SecretStore
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.NoDirectModeUsage
import app.deckbox.network.direct.NoScrydexCredentials
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.shared.di.SharedAppComponent
import coil3.PlatformContext
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.util.prefs.Preferences

@DependencyGraph(AppScope::class)
interface DesktopApplicationComponent : SharedAppComponent {

  /** Where the Scrydex key will be kept. Nothing uses it until #496. */
  val secretStore: SecretStore

  /** The file of the old database. Nothing opens it any more, and the build fails on an unused input. Goes in #440. */
  val oldDatabaseFile: DesktopDatabaseFile

  @SingleIn(AppScope::class)
  @Provides
  fun provideApplicationId(): ApplicationInfo = ApplicationInfo(
    packageName = "app.deckbox",
    debugBuild = !isPackagedApp(),
    flavor = Flavor.Standard,
    versionName = "1.0.0",
    versionCode = 1,
  )

  @Provides
  fun provideSettingsCapabilities(): SettingsCapabilities = SettingsCapabilities(
    dynamicColor = false,
    dataSource = DataSource.Direct,
    keyEntry = true,
    shareExport = false,
  )

  /** Until direct mode is linked (#431, #496, #500). */
  @Provides
  fun provideScrydexCredentialStore(): ScrydexCredentialStore = NoScrydexCredentials

  @Provides
  fun provideDirectModeUsage(): DirectModeUsage = NoDirectModeUsage

  @SingleIn(AppScope::class)
  @Provides
  fun providePreferences(): Preferences = Preferences.userRoot().node("app.deckbox")

  @Provides
  fun providePlatformContext(): PlatformContext = PlatformContext.INSTANCE

  @Provides
  fun provideDensity(): Density = Density(density = 1f) // FIXME

//    @AppScope
//    @Provides
//    fun provideOkHttpClient(
//        // interceptors: Set<Interceptor>,
//    ): OkHttpClient = OkHttpClient.Builder()
//        // .apply { interceptors.forEach(::addInterceptor) }
//        // Adjust the Connection pool to account for historical use of 3 separate clients
//        // but reduce the keepAlive to 2 minutes to avoid keeping radio open.
//        .connectionPool(ConnectionPool(10, 2, TimeUnit.MINUTES))
//        .dispatcher(
//            Dispatcher().apply {
//                // Allow for increased number of concurrent image fetches on same host
//                maxRequestsPerHost = 10
//            },
//        )
//        // Increase timeouts
//        .connectTimeout(20, TimeUnit.SECONDS)
//        .readTimeout(20, TimeUnit.SECONDS)
//        .writeTimeout(20, TimeUnit.SECONDS)
//        .build()

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(
      @Provides databaseFile: DesktopDatabaseFile,
      @Provides catalogDirectory: DesktopCatalogDirectory,
      @Provides userDatabaseDirectory: DesktopUserDatabaseDirectory,
      @Provides imageCacheDirectory: ImageCacheDirectory,
    ): DesktopApplicationComponent
  }
}

/**
 * Whether this is an installed or packaged app, and not one that Gradle or an IDE runs from the build. The launcher
 * that jpackage makes sets the property. Desktop has no other sign of a release: packaging has no build types here.
 */
internal fun isPackagedApp(): Boolean = System.getProperty("jpackage.app-path") != null
