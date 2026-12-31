package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.model.Stacked
import app.deckbox.games.api.DeckItem

/** The name cards are sorted and grouped by. Design 0006, section 2. */
internal val Card.groupingName: String get() = nameEn?.takeIf { it.isNotBlank() } ?: name

/** The canonical names this card evolves from, without unknown ones. */
internal val Card.evolvesFrom: List<String>
  get() = (attributes as? CardAttributes.Pokemon)?.evolvesFrom.orEmpty()
    .filterNotNull()
    .filter { it.isNotBlank() }

/**
 * Joins the cards that evolve from each other into a [DeckItem.Group] per evolution line. Every other card is a
 * [DeckItem.Single].
 *
 * Only the cards given are looked at (design 0001, section 9), so a card whose previous stage is missing is not joined
 * to an earlier one. The same cards form the same lines whatever order they are in.
 */
internal fun arrangeEvolutions(cards: List<Stacked<Card>>): List<DeckItem> {
  val names = cards.groupBy { it.card.groupingName }
    .map { (name, prints) -> NamedCards(name, prints, prints.flatMap { it.card.evolvesFrom }.toSet()) }

  return names.joinRelated().flatMap { line ->
    val stages = line.stages()
    if (stages.size > 1) listOf(DeckItem.Group(stages)) else stages.flatten().map { DeckItem.Single(it) }
  }
}

/** Every print of one name. */
private class NamedCards(
  val name: String,
  val prints: List<Stacked<Card>>,
  val evolvesFrom: Set<String>,
) {
  fun isRelatedTo(other: NamedCards): Boolean =
    name in other.evolvesFrom || other.name in evolvesFrom || evolvesFrom.any { it in other.evolvesFrom }
}

private fun List<NamedCards>.joinRelated(): List<List<NamedCards>> {
  val remaining = toMutableList()
  return buildList {
    while (remaining.isNotEmpty()) {
      val line = mutableListOf(remaining.removeAt(0))
      var next = 0
      while (next < line.size) {
        val current = line[next++]
        val related = remaining.filter { it.isRelatedTo(current) }
        remaining -= related.toSet()
        line += related
      }
      add(line)
    }
  }
}

/** The cards by the number of evolutions before them, in the order the deck has them. */
private fun List<NamedCards>.stages(): List<List<Stacked<Card>>> {
  val byName = associateBy { it.name }
  val depths = mutableMapOf<String, Int>()

  // Wrong data could make names evolve from each other, so a name that is being worked out is skipped
  fun depthOf(cards: NamedCards, inProgress: Set<String>): Int = depths.getOrPut(cards.name) {
    val visited = inProgress + cards.name
    cards.evolvesFrom
      .filter { it !in visited }
      .mapNotNull { byName[it] }
      .maxOfOrNull { depthOf(it, visited) + 1 }
      ?: 0
  }

  return groupBy { depthOf(it, emptySet()) }
    .entries
    .sortedBy { (depth, _) -> depth }
    .map { (_, stage) -> stage.flatMap { it.prints } }
}
