package app.deckbox.features.collection.api.user

import app.deckbox.core.cards.CollectionEntry

/**
 * The copies of one variant of a card that the user owns. Design 0001, section 5.3.
 *
 * @property name the upstream variant name
 * @property isRecognized false when the card no longer has a variant of this name, or this build cannot read the card.
 * The copies are kept and shown either way.
 * @property entries at least one: the plain one, and those with a condition or a grade
 */
data class CollectedVariant(
  val name: String,
  val isRecognized: Boolean,
  val entries: List<CollectionEntry>,
) {
  val count: Int get() = entries.sumOf { it.count }
}

/**
 * How much of an expansion the user owns.
 *
 * @property cards different cards, whatever their variants
 * @property copies every copy of them
 */
data class CollectedCount(val cards: Int, val copies: Int)
