package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Expansion
import app.deckbox.games.api.ExpansionGroup

/**
 * Groups by series. The newest expansion is first in its group, and the group with the latest average release is first.
 *
 * An expansion with no release date comes after the dated ones and does not count towards the average.
 */
internal fun groupBySeries(expansions: List<Expansion>): List<ExpansionGroup> =
  expansions
    .sortedByDescending { it.releaseDate }
    .groupBy { it.series.orEmpty() }
    .map { (series, inSeries) -> ExpansionGroup(series, inSeries) }
    .sortedByDescending { group ->
      group.expansions.mapNotNull { it.releaseDate?.toEpochDays()?.toDouble() }
        .takeIf { it.isNotEmpty() }
        ?.average()
    }
