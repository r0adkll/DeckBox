package app.deckbox.common.test.fixtures

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.VariantAttributes
import app.deckbox.core.games.Game

/** A Pokémon card of the multi-game model with plain defaults. It has no prices, so its snapshot is equal to it. */
fun testPokemonCard(
  id: String,
  name: String = "Card $id",
  variants: List<String> = listOf("normal"),
  language: String = "en",
): Card = Card(
  key = CardKey.of(Game.Pokemon, language, id),
  name = name,
  nameEn = name,
  number = id.substringAfter('-'),
  printedNumber = null,
  sortOrder = null,
  rarity = null,
  rarityCode = null,
  artist = null,
  rules = emptyList(),
  images = listOf(CardImage("front", small = "$id-s", medium = "$id-m", large = "$id-l")),
  expansion = ExpansionSummary(
    key = ExpansionKey.of(Game.Pokemon, language, id.substringBefore('-')),
    name = id.substringBefore('-'),
    nameEn = null,
    code = null,
  ),
  legalities = emptyMap(),
  variants = variants.map { CardVariant(it, images = emptyList(), attributes = VariantAttributes()) },
  attributes = CardAttributes.Pokemon(
    supertype = "Pokémon",
    subtypes = listOf("Basic"),
    types = listOf("Fire"),
    hp = null,
    level = null,
    evolvesFrom = emptyList(),
    ancientTrait = null,
    abilities = emptyList(),
    attacks = emptyList(),
    weaknesses = emptyList(),
    resistances = emptyList(),
    retreatCost = emptyList(),
    convertedRetreatCost = null,
    nationalPokedexNumbers = emptyList(),
    flavorText = null,
    regulationMark = null,
  ),
)
