package app.deckbox.features.cards.api.screen

import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.SuperType

/*
 * The only bridge between the old model, which knows only bare pokemontcg.io ids of English Pokémon cards, and screen
 * keys. It is here because this is the lowest module that sees both the old model and CardDetailScreen. It goes when
 * #440 deletes the old model, and a screen that has moved to the new repositories uses nothing in this file. A
 * presenter on an old repository goes back the other way with `key.id`.
 */

/** The game of every deck, booster pack and card in the old model. */
val OldModelGame: Game = Game.Pokemon

val Card.key: CardKey get() = CardKey.of(OldModelGame, "en", id)

/** The key of [Expansion.Favorites] is of no real expansion. #482 gives favorites a screen of their own. */
val Expansion.key: ExpansionKey get() = ExpansionKey.of(OldModelGame, "en", id)

/** The key of card detail for an old [card]. For a new one there is a constructor. */
fun CardDetailScreen(card: Card, deckId: String? = null, packId: String? = null): CardDetailScreen =
  CardDetailScreen(card.key, card.name, card.image.large, deckId, packId)

/** The id of the picker in Pokémon's `GameDefinition` that lists the cards of this supertype. */
val SuperType.pickerId: String?
  get() = when (this) {
    SuperType.POKEMON -> "pokemon"
    SuperType.TRAINER -> "trainer"
    SuperType.ENERGY -> "energy"
    SuperType.UNKNOWN -> null
  }

/** The supertype that the old Browse lists for [pickerId]. Null for a picker that no old screen opens. */
fun superTypeOfPicker(pickerId: String): SuperType? = SuperType.entries.find { it.pickerId == pickerId }
