package app.deckbox.features.boosterpacks.ui

import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.decks.BoosterPack
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import kotlin.time.Instant

internal fun boosterPack(
  id: String,
  name: String? = "Pack $id",
  game: Game = Game.Pokemon,
  createdAt: Instant = Instant.fromEpochSeconds(0),
  updatedAt: Instant = createdAt,
) = BoosterPack(id, game, name, createdAt, updatedAt)

internal fun BoosterPack.summary(images: List<String> = emptyList()) =
  BoosterPackSummary(this, cardCount = 10, images = images)

internal fun card(
  id: String,
  name: String,
  supertype: String? = "Pokémon",
  evolvesFrom: String? = null,
): Card = testPokemonCard(id, name).run {
  copy(
    attributes = (attributes as CardAttributes.Pokemon).copy(
      supertype = supertype,
      evolvesFrom = listOfNotNull(evolvesFrom),
    ),
  )
}
