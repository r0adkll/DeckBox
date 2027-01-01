package app.deckbox.ui.decks.builder

import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD

internal val charmander = builderCard("sv3-26", "Charmander")
internal val charmeleon = builderCard("sv3-27", "Charmeleon", evolvesFrom = "Charmander")
internal val abra = builderCard("sv3-80", "Abra", type = "Psychic")
internal val potion = builderCard("sv3-94", "Potion", supertype = "Trainer", type = null)
internal val grassEnergy = builderCard("sve-1", "Basic Grass Energy", supertype = "Energy", type = null)
internal val fireEnergy = builderCard("sve-2", "Basic Fire Energy", supertype = "Energy", type = null)
internal val psychicEnergy = builderCard("sve-5", "Basic Psychic Energy", supertype = "Energy", type = null)

/** A Japanese print that Scrydex gives no English name for. */
internal val unnamed = builderCard("sv3_ja-66", "ミュウex", language = "ja").copy(nameEn = null)

internal fun builderCard(
  id: String,
  name: String,
  supertype: String = "Pokémon",
  type: String? = "Fire",
  evolvesFrom: String? = null,
  language: String = "en",
): Card {
  val card = testPokemonCard(id, name = name, language = language)
  return card.copy(
    attributes = (card.attributes as CardAttributes.Pokemon).copy(
      supertype = supertype,
      types = listOfNotNull(type),
      evolvesFrom = listOfNotNull(evolvesFrom),
    ),
  )
}

internal fun contentsOf(vararg cards: Stacked<Card>, game: Game = Game.Pokemon, format: String? = null) =
  DeckContents(game, format, mapOf(MAIN_BOARD to cards.toList()))
