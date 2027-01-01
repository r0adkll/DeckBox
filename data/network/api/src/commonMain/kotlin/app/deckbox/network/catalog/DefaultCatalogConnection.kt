package app.deckbox.network.catalog

import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogConnection
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexKeyState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/** What the app graph binds [CatalogApi] to, as far as it decides whether a request can be sent. */
enum class CatalogSource {
  None,

  /** It needs nothing from the user, like the backend. */
  Open,

  /** Scrydex, with the user's key and credits. */
  Direct,
}

class DefaultCatalogConnection(
  private val source: CatalogSource,
  private val credentialStore: ScrydexCredentialStore,
  private val usage: DirectModeUsage,
  override val isInSettings: Boolean,
) : CatalogConnection {

  override val access: CatalogAccess
    get() = access(credentialStore.observe().value, usage.observe().value)

  override fun observeAccess(): Flow<CatalogAccess> = when (source) {
    CatalogSource.Direct -> combine(credentialStore.observe(), usage.observe(), ::access).distinctUntilChanged()
    CatalogSource.None, CatalogSource.Open -> flowOf(access)
  }

  private fun access(key: ScrydexKeyState, usage: DirectUsage): CatalogAccess = when {
    source == CatalogSource.None -> CatalogAccess.NotInBuild
    source == CatalogSource.Open -> CatalogAccess.Allowed
    key !is ScrydexKeyState.Saved -> CatalogAccess.NoKey
    usage.isLimitReached -> CatalogAccess.LimitReached
    else -> CatalogAccess.Allowed
  }
}
