package app.deckbox.network.catalog

import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogAccessState
import app.deckbox.core.catalog.CatalogConnection
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexKeyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

/** What the app graph binds [CatalogApi] to, as far as it decides whether a request can be sent. */
enum class CatalogSource {
  None,

  /** It needs nothing from the user, like the backend. */
  Open,

  /** Scrydex, with the user's key and credits. */
  Direct,
}

/** @param scope lives as long as the app. What the user does in settings counts also while no screen listens */
class DefaultCatalogConnection(
  private val source: CatalogSource,
  private val credentialStore: ScrydexCredentialStore,
  private val usage: DirectModeUsage,
  override val isInSettings: Boolean,
  scope: CoroutineScope,
) : CatalogConnection {

  override val access: CatalogAccess get() = current().access

  private val state: StateFlow<CatalogAccessState> = when (source) {
    CatalogSource.None, CatalogSource.Open -> MutableStateFlow(CatalogAccessState(access))
    CatalogSource.Direct -> {
      val first = current()
      combine(credentialStore.observe(), usage.observe(), ::Inputs)
        .scan(first to CatalogAccessState(first.access)) { (before, state), now ->
          val isUnblocked = before.isUnblockedByTheUser(now)
          now to CatalogAccessState(now.access, state.userUnblocks + if (isUnblocked) 1 else 0)
        }
        .map { (_, state) -> state }
        .stateIn(scope, SharingStarted.Eagerly, CatalogAccessState(first.access))
    }
  }

  override fun observeAccess(): StateFlow<CatalogAccessState> = state

  private fun current() = Inputs(credentialStore.observe().value, usage.observe().value)

  private val Inputs.access: CatalogAccess
    get() = when {
      source == CatalogSource.None -> CatalogAccess.NotInBuild
      source == CatalogSource.Open -> CatalogAccess.Allowed
      key !is ScrydexKeyState.Saved -> CatalogAccess.NoKey
      usage.isLimitReached -> CatalogAccess.LimitReached
      else -> CatalogAccess.Allowed
    }

  /** A limit was raised if the count of [now] would still be at the old one. Otherwise the count started again. */
  private fun Inputs.isUnblockedByTheUser(now: Inputs): Boolean = now.access == CatalogAccess.Allowed &&
    when (access) {
      CatalogAccess.NoKey -> true
      CatalogAccess.LimitReached -> now.usage.copy(limit = usage.limit).isLimitReached
      CatalogAccess.Allowed, CatalogAccess.NotInBuild -> false
    }

  private data class Inputs(val key: ScrydexKeyState, val usage: DirectUsage)
}
