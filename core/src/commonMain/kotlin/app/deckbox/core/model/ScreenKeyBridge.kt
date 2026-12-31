package app.deckbox.core.model

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game

/*
 * The bridge between this old model, which knows only bare pokemontcg.io ids of English Pokémon cards, and screen keys.
 * It goes when #440 deletes the package. A presenter on an old repository goes back the other way with `key.id`.
 */

/** The game of every deck, booster pack and card in the old model. */
val OldModelGame: Game = Game.Pokemon

val Card.key: CardKey get() = CardKey.of(OldModelGame, "en", id)

/** The key of [Expansion.Favorites] is of no real expansion. #482 gives favorites a screen of their own. */
val Expansion.key: ExpansionKey get() = ExpansionKey.of(OldModelGame, "en", id)
