package app.deckbox.common.test.catalog

import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogAccessState
import app.deckbox.core.catalog.CatalogConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Allows everything until a test sets [access]. */
class FakeCatalogConnection(override var isInSettings: Boolean = true) : CatalogConnection {

  private val state = MutableStateFlow(CatalogAccessState(CatalogAccess.Allowed))

  /** A block that ends by setting this was ended by the user. For one that was not, see [startNewDay]. */
  override var access: CatalogAccess
    get() = state.value.access
    set(value) = state.update {
      val isUnblocked = it.access != CatalogAccess.Allowed && value == CatalogAccess.Allowed
      CatalogAccessState(value, it.userUnblocks + if (isUnblocked) 1 else 0)
    }

  /** Ends [CatalogAccess.LimitReached] as midnight does, with nobody there. */
  fun startNewDay() {
    check(access == CatalogAccess.LimitReached)
    state.update { it.copy(access = CatalogAccess.Allowed) }
  }

  override fun observeAccess(): StateFlow<CatalogAccessState> = state
}
