package app.deckbox.core.catalog

import kotlinx.coroutines.flow.Flow

/** Whether the catalog can be asked for anything. What is already stored can be shown in every case. */
enum class CatalogAccess {
  Allowed,

  /** This build has nothing to ask. */
  NotInBuild,

  /** Direct mode without a Scrydex key, or with one that cannot be read. */
  NoKey,

  /** Direct mode, and today's credit limit is reached. */
  LimitReached,
}

/**
 * What stands between the app and the catalog. Design 0005, sections 4 and 5.
 *
 * While [access] is not [CatalogAccess.Allowed] no request is sent, and one that is made anyway fails at once. That the
 * network is down is not known here: then a request is sent, and fails.
 */
interface CatalogConnection {

  val access: CatalogAccess

  /** The current [access] at once, and then each change. */
  fun observeAccess(): Flow<CatalogAccess>

  /** Whether settings lists the page where the user can change [access]. Nothing may lead to a page that is hidden. */
  val isInSettings: Boolean
}
