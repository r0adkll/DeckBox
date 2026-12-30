// Copyright 2023, Google LLC, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared.di

import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.app.Flavor
import app.deckbox.core.di.AppScope
import app.deckbox.core.di.MergeAppScope
import coil3.PlatformContext
import com.r0adkll.kotlininject.merge.annotations.MergeComponent
import kotlin.experimental.ExperimentalNativeApi
import me.tatarka.inject.annotations.Provides
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

@AppScope
@MergeComponent(MergeAppScope::class)
abstract class IosApplicationComponent() : SharedAppComponent {

  @OptIn(ExperimentalNativeApi::class)
  @AppScope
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
  fun provideNsUserDefaults(): NSUserDefaults = NSUserDefaults.standardUserDefaults

  @Provides
  fun providePlatformContext(): PlatformContext = PlatformContext.INSTANCE

  @Provides
  fun provideImageCacheDirectory(): ImageCacheDirectory {
    val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
    return ImageCacheDirectory(caches.toPath() / "images")
  }

  companion object
}
