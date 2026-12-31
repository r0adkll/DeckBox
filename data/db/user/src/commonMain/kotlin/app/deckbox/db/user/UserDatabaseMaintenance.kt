package app.deckbox.db.user

import app.deckbox.core.di.UserScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/** The clean-up of an app start. Design 0001, sections 5.2 and 5.5. */
@SingleIn(UserScope::class)
@Inject
class UserDatabaseMaintenance(
  private val writer: UserDatabaseWriter,
) {
  private var hasRun = false

  /**
   * Removes soft-deleted rows for good, and then the snapshots that nothing refers to.
   *
   * Does nothing while an erase is pending, or if it already ran since the app started.
   *
   * @return whether it ran
   */
  suspend fun run(): Boolean = writer.write {
    // Checked in here, where no other write can come between
    if (hasRun || pendingEraseQueries.select().executeAsOneOrNull() != null) return@write false

    deckCardQueries.purge()
    deckQueries.purge()
    boosterPackCardQueries.purge()
    boosterPackQueries.purge()
    collectionEntryQueries.purge()
    favoriteQueries.purge()
    userCardQueries.deleteUnreferenced()

    hasRun = true
    true
  }
}
