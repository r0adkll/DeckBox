// Copyright 2023, Google LLC, Christopher Banes and the Tivi project contributors
// SPDX-License-Identifier: Apache-2.0

package app.deckbox.shared

import androidx.compose.ui.unit.Density
import app.deckbox.common.compose.imageloading.ImageCacheDirectory
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.app.Flavor
import app.deckbox.core.di.AppScope
import app.deckbox.core.di.MergeAppScope
import app.deckbox.db.DesktopDatabaseFile
import app.deckbox.shared.di.SharedAppComponent
import coil3.PlatformContext
import com.r0adkll.kotlininject.merge.annotations.MergeComponent
import java.util.prefs.Preferences
import me.tatarka.inject.annotations.Provides

@AppScope
@MergeComponent(MergeAppScope::class)
abstract class DesktopApplicationComponent(
  @get:Provides val databaseFile: DesktopDatabaseFile,
  @get:Provides val imageCacheDirectory: ImageCacheDirectory,
) : SharedAppComponent {

  @AppScope
  @Provides
  fun provideApplicationId(): ApplicationInfo = ApplicationInfo(
    packageName = "app.deckbox",
    debugBuild = true,
    flavor = Flavor.Standard,
    versionName = "1.0.0",
    versionCode = 1,
  )

  @AppScope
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

  companion object
}
