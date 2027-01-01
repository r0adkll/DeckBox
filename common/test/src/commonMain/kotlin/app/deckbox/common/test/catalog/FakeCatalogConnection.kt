package app.deckbox.common.test.catalog

import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogConnection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Allows everything until a test sets [access]. */
class FakeCatalogConnection(override var isInSettings: Boolean = true) : CatalogConnection {

  private val state = MutableStateFlow(CatalogAccess.Allowed)

  override var access: CatalogAccess by state::value

  override fun observeAccess(): Flow<CatalogAccess> = state
}
