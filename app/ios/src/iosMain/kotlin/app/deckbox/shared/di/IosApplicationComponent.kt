// Copyright 2023, Google LLC, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared.di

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
import coil3.PlatformContext
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraph
import kotlin.experimental.ExperimentalNativeApi
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

@DependencyGraph(AppScope::class)
interface IosApplicationComponent : SharedAppComponent {

  @OptIn(ExperimentalNativeApi::class)
  @SingleIn(AppScope::class)
  @Provides
  fun provideApplicationId(): ApplicationInfo = ApplicationInfo(
    packageName = NSBundle.mainBundle.bundleIdentifier ?: "app.deckbox",
    debugBuild = Platform.isDebugBinary,
    flavor = Flavor.Standard,
    versionName = NSBundle.mainBundle.infoDictionary
      ?.get("CFBundleShortVersionString") as? String
      ?: "",
    versionCode = (
      NSBundle.mainBundle.infoDictionary
        ?.get("CFBundleVersion") as? String
      )
      ?.toIntOrNull()
      ?: 0,
  )

  @Provides
  fun provideSettingsCapabilities(): SettingsCapabilities = SettingsCapabilities(
    dynamicColor = false,
    dataSource = DataSource.Backend(host = "api.deckboxtcg.app"),
    keyEntry = false,
    shareExport = true,
  )

  @Provides
  fun provideScrydexCredentialStore(): ScrydexCredentialStore = NoScrydexCredentials

  @Provides
  fun provideDirectModeUsage(): DirectModeUsage = NoDirectModeUsage

  @Provides
  fun provideNsUserDefaults(): NSUserDefaults = NSUserDefaults.standardUserDefaults

  @Provides
  fun providePlatformContext(): PlatformContext = PlatformContext.INSTANCE

  @Provides
  fun provideImageCacheDirectory(): ImageCacheDirectory {
    val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
    return ImageCacheDirectory(caches.toPath() / "images")
  }
}

/** Creates the application graph; called from Swift (`iOSApp.swift`). */
fun createIosApplicationComponent(): IosApplicationComponent = createGraph<IosApplicationComponent>()
