package app.deckbox.ui.decks.list

import app.deckbox.core.settings.SortOption
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.games.api.DeckFormat

/**
 * These decks in the chosen order. Decks that are equal in it keep the order they came in.
 *
 * @param formats of the decks' game, in its own order
 * @param tags by deck id. Only read for [SortOption.Legality], which lists decks without one first and those of the
 * first format last. Design 0006, section 3, "Deck tags".
 */
internal fun List<DeckSummary>.orderedBy(
  order: SortOption,
  formats: List<DeckFormat> = emptyList(),
  tags: Map<String, DeckFormat> = emptyMap(),
): List<DeckSummary> = when (order) {
  SortOption.UpdatedAt -> sortedByDescending { it.deck.updatedAt }
  SortOption.CreatedAt -> sortedBy { it.deck.createdAt }
  SortOption.Alphabetically -> sortedBy { it.deck.name.orEmpty() }
  SortOption.Legality -> sortedByDescending { summary ->
    tags[summary.deck.id]?.let { formats.indexOf(it) } ?: formats.size
  }
}
