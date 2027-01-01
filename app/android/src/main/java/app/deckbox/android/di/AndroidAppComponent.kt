package app.deckbox.android.di

import android.app.Application
import app.deckbox.android.BuildConfig
import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.app.Flavor
import app.deckbox.core.di.AppScope
import app.deckbox.features.settings.api.DataSource
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.NoDirectModeUsage
import app.deckbox.network.direct.NoScrydexCredentials
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.shared.di.SharedAppComponent
import coil3.PlatformContext
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import okio.Path.Companion.toOkioPath

@DependencyGraph(AppScope::class)
interface AndroidAppComponent : SharedAppComponent {

  @Suppress("DEPRECATION")
  @SingleIn(AppScope::class)
  @Provides
  fun provideApplicationInfo(application: Application): ApplicationInfo {
    val packageInfo = application.packageManager.getPackageInfo(application.packageName, 0)

    return ApplicationInfo(
      packageName = application.packageName,
      debugBuild = BuildConfig.DEBUG,
      flavor = Flavor.Standard,
      versionName = packageInfo.versionName.orEmpty(),
      versionCode = packageInfo.versionCode,
    )
  }

  @Provides
  fun provideSettingsCapabilities(): SettingsCapabilities = SettingsCapabilities(
    dynamicColor = true,
    dataSource = DataSource.Backend(host = "api.deckboxtcg.app"),
    keyEntry = false,
    shareExport = true,
  )

  @Provides
  fun provideScrydexCredentialStore(): ScrydexCredentialStore = NoScrydexCredentials

  @Provides
  fun provideDirectModeUsage(): DirectModeUsage = NoDirectModeUsage

  @Provides
  fun providePlatformContext(application: Application): PlatformContext = application

  @Provides
  fun provideImageCacheDirectory(application: Application): ImageCacheDirectory =
    ImageCacheDirectory(application.cacheDir.resolve("images").toOkioPath())

  @DependencyGraph.Factory
  fun interface Factory {
    fun create(@Provides application: Application): AndroidAppComponent
  }
}
