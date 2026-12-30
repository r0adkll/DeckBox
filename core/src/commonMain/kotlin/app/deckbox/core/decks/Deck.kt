package app.deckbox.core.decks

import app.deckbox.core.cards.Card
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import kotlinx.datetime.Instant

/**
 * A user-built deck for one game, without its cards. Design 0001, sections 1, 5.3 and 5.5, and the `decks` table in
 * Appendix B.
 *
 * Legality and validation are not here: they are computed on demand (section 5.2).
 *
 * @property id a client-generated UUID, stable across devices
 */
data class Deck(
  val id: String,
  val game: Game,
  val name: String?,
  val description: String?,
  val tags: Set<String>,
  val format: String?,
  val createdAt: Instant,
  val updatedAt: Instant,
)

/**
 * What a deck rule checks: game, format and cards by board. Design 0001, section 9.
 *
 * @property cards counted cards by board id, such as `main`. The boards a game has are defined in `:games:api`.
 */
data class DeckContents(
  val game: Game,
  val format: String?,
  val cards: Map<String, List<Stacked<Card>>>,
)
