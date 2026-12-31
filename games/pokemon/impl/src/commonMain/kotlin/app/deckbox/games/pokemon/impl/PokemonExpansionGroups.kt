package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Expansion
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.Label

/**
 * Groups by series. The newest expansion is first in its group, and the group with the latest average release is first.
 * An expansion with no release date comes after the dated ones and does not count towards the average.
 *
 * Expansions with no series share one group, which is always last. A series that the catalog itself names "Other" is
 * part of it, so that heading is never there twice.
 */
internal fun groupBySeries(expansions: List<Expansion>): List<ExpansionGroup> {
  val (other, inSeries) = expansions
    .sortedByDescending { it.releaseDate }
    .partition { it.series.isNullOrBlank() || it.series.equals(OTHER_SERIES, ignoreCase = true) }

  val series = inSeries
    .groupBy { it.series.orEmpty() }
    .map { (name, group) -> ExpansionGroup(Label(PokemonLabels.EXPANSION_SERIES, listOf(name)), group) }
    .sortedByDescending { group ->
      group.expansions.mapNotNull { it.releaseDate?.toEpochDays()?.toDouble() }
        .takeIf { it.isNotEmpty() }
        ?.average()
    }
  return if (other.isEmpty()) series else series + ExpansionGroup(Label(PokemonLabels.EXPANSION_OTHER), other)
}

private const val OTHER_SERIES = "Other"
