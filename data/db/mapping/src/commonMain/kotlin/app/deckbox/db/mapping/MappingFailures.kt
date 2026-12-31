package app.deckbox.db.mapping

import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark

internal fun gameOf(slug: String): Game = requireNotNull(Game.fromSlug(slug)) { "Unknown game: '$slug'" }

/** Runs [map], or logs and returns null if it refuses its input, so that one bad item does not fail a list. */
internal inline fun <T> orSkip(what: String, map: () -> T): T? = try {
  map()
} catch (e: IllegalArgumentException) {
  bark("CatalogMapping", LogPriority.WARN, throwable = e) { "Could not map $what" }
  null
}
