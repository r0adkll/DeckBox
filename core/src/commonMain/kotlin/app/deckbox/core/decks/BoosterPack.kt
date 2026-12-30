package app.deckbox.core.decks

import app.deckbox.core.games.Game
import kotlinx.datetime.Instant

/**
 * A user-defined bundle of cards for one game that can be added to decks together, without its cards. Design 0001,
 * sections 5.3 and 5.5. Not a retail booster pack.
 *
 * @property id a client-generated UUID, stable across devices
 */
data class BoosterPack(
  val id: String,
  val game: Game,
  val name: String?,
  val createdAt: Instant,
  val updatedAt: Instant,
)
