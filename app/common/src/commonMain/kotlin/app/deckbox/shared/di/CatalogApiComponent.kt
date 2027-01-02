package app.deckbox.shared.di

import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.catalog.CatalogConnection
import app.deckbox.core.di.AppScope
import app.deckbox.core.time.FatherTime
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.CatalogSource
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.DefaultCatalogConnection
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.demo.DemoCatalogApi
import app.deckbox.network.demo.DemoImageFetcher
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import coil3.Uri
import coil3.fetch.Fetcher
import dev.zacsweers.metro.ForScope
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope

/**
 * Temporary: stands in for the backend and direct mode until they can be bound (#440). Development builds get demo
 * data, and release builds get a [CatalogApi] that only fails.
 */
interface CatalogApiComponent {

  /** The demo needs no key and costs nothing, so it is open also where the real catalog will be direct. */
  @SingleIn(AppScope::class)
  @Provides
  fun provideCatalogConnection(
    applicationInfo: ApplicationInfo,
    credentialStore: ScrydexCredentialStore,
    usage: DirectModeUsage,
    capabilities: SettingsCapabilities,
    @ForScope(AppScope::class) scope: CoroutineScope,
  ): CatalogConnection = DefaultCatalogConnection(
    source = if (applicationInfo.debugBuild) CatalogSource.Open else CatalogSource.None,
    credentialStore = credentialStore,
    usage = usage,
    // As settings decides whether to list the page
    isInSettings = capabilities.keyEntry && credentialStore.acceptsKeys,
    scope = scope,
  )

  @SingleIn(AppScope::class)
  @Provides
  fun provideCatalogApi(
    applicationInfo: ApplicationInfo,
    fatherTime: FatherTime,
    connection: CatalogConnection,
  ): CatalogApi = GatedCatalogApi(
    api = if (applicationInfo.debugBuild) DemoCatalogApi(fatherTime) else UnavailableCatalogApi,
    connection = connection,
  )

  /** Direct mode has to replace this together with the [CatalogApi]: its client is both. */
  @Provides
  fun provideChargedFailures(): ChargedFailures = NoChargedFailures

  /** Draws the demo cards. Only demo data has its URLs, so other builds never use it. */
  @IntoSet
  @Provides
  fun provideDemoImageFetcher(): Fetcher.Factory<Uri> = DemoImageFetcher.Factory()
}
