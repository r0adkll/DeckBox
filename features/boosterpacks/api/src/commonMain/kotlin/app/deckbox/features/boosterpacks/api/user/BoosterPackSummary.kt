package app.deckbox.features.boosterpacks.api.user

import app.deckbox.core.decks.BoosterPack

/**
 * What a list of booster packs shows.
 *
 * @property cardCount copies of every card
 * @property images small images of its cards, each once, in the order the cards were added. A card without one is left
 * out.
 */
data class BoosterPackSummary(
  val boosterPack: BoosterPack,
  val cardCount: Int,
  val images: List<String>,
)
