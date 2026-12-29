package app.deckbox.common.test.fixtures

import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.SuperType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/**
 * An [Expansion] with plain defaults. It reads back from the database equal to itself.
 */
fun testExpansion(
  id: String = "base1",
  name: String = "Base",
  legalities: Legalities? = Legalities(),
): Expansion = Expansion(
  id = id,
  name = name,
  releaseDate = LocalDate(1999, 1, 9),
  total = 102,
  series = "Base",
  printedTotal = 102,
  legalities = legalities,
  ptcgoCode = null,
  updatedAt = LocalDateTime(2024, 1, 1, 0, 0),
  images = Expansion.Images(symbol = "$id-symbol", logo = "$id-logo"),
)

/**
 * A [Card] with plain defaults. It reads back from the database equal to itself: a card with null
 * [Card.legalities], [Card.abilities] or [Card.attacks] does not, since those come back empty.
 */
fun testCard(
  id: String,
  expansion: Expansion = testExpansion(),
  legalities: Legalities? = Legalities(),
  name: String = "Card $id",
): Card = Card(
  id = id,
  name = name,
  image = Card.Image(small = "$id-small", large = "$id-large"),
  supertype = SuperType.POKEMON,
  subtypes = emptyList(),
  level = null,
  hp = null,
  types = null,
  evolvesFrom = null,
  evolvesTo = null,
  rules = null,
  ancientTrait = null,
  abilities = emptyList(),
  attacks = emptyList(),
  weaknesses = null,
  resistances = null,
  retreatCost = null,
  convertedRetreatCost = null,
  number = id.substringAfterLast('-'),
  expansion = expansion,
  artist = null,
  rarity = null,
  flavorText = null,
  nationalPokedexNumbers = null,
  legalities = legalities,
  tcgPlayer = null,
  cardMarket = null,
)
