package app.deckbox.core.catalog

import kotlinx.coroutines.flow.StateFlow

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
 * @property userUnblocks how many times in this run [access] became [CatalogAccess.Allowed] because the user saved a key
 * or raised the daily limit. Not when the day's count started again, which can happen with nobody there. A screen in
 * direct mode repeats a request by itself only after this went up. Design 0005, amendment 4, A11
 */
data class CatalogAccessState(val access: CatalogAccess, val userUnblocks: Int = 0)

/**
 * What stands between the app and the catalog. Design 0005, sections 4 and 5.
 *
 * While [access] is not [CatalogAccess.Allowed] no request is sent, and one that is made anyway fails at once. That the
 * network is down is not known here: then a request is sent, and fails.
 */
interface CatalogConnection {

  /** Asked for each request, so it is never behind. */
  val access: CatalogAccess

  fun observeAccess(): StateFlow<CatalogAccessState>

  /** Whether settings lists the page where the user can change [access]. Nothing may lead to a page that is hidden. */
  val isInSettings: Boolean
}
