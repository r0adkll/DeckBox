package app.deckbox.shared.di

import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.di.AppScope
import app.deckbox.core.time.FatherTime
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.demo.DemoCatalogApi
import app.deckbox.network.demo.DemoImageFetcher
import coil3.Uri
import coil3.fetch.Fetcher
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * Temporary: stands in for the backend and direct mode until they can be bound (#440). Development builds get demo
 * data, and release builds get a [CatalogApi] that only fails.
 */
interface CatalogApiComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideCatalogApi(applicationInfo: ApplicationInfo, fatherTime: FatherTime): CatalogApi =
    if (applicationInfo.debugBuild) DemoCatalogApi(fatherTime) else UnavailableCatalogApi

  /** Draws the demo cards. Only demo data has its URLs, so other builds never use it. */
  @IntoSet
  @Provides
  fun provideDemoImageFetcher(): Fetcher.Factory<Uri> = DemoImageFetcher.Factory()
}
