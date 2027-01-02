package app.deckbox.features.cards.ui

import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.time.FatherTime
import app.deckbox.network.catalog.CatalogSource
import app.deckbox.network.catalog.ChargedFailures
import app.deckbox.network.catalog.DefaultCatalogConnection
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** As in the app graph: direct mode asks for a key and credits, and backend mode for nothing. */
fun catalogStatusPresenter(
  mode: CatalogMode,
  credentials: ScrydexCredentialStore,
  usage: DirectModeUsage,
  time: FatherTime,
  source: CatalogSource = if (mode == CatalogMode.Direct) CatalogSource.Direct else CatalogSource.Open,
  isInSettings: Boolean = true,
  chargedFailures: ChargedFailures = NoChargedFailures,
) = CatalogStatusPresenter(
  DefaultCatalogConnection(source, credentials, usage, isInSettings, CoroutineScope(Dispatchers.Unconfined)),
  mode,
  time,
  chargedFailures,
)
