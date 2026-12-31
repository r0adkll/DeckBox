package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.Legality
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.core.model.stack
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import kotlinx.datetime.LocalDate

internal fun card(
  name: String,
  id: String,
  supertype: String?,
  subtypes: List<String?>,
  evolvesFrom: List<String?> = emptyList(),
  nameEn: String? = name,
  language: String = "en",
  canonicalIncomplete: Boolean = false,
  legalities: Map<String, Legality> = emptyMap(),
  types: List<String?> = emptyList(),
) = Card(
  key = CardKey.of(Game.Pokemon, language, id),
  name = name,
  nameEn = nameEn,
  number = id.substringAfter('-'),
  printedNumber = null,
  sortOrder = null,
  rarity = null,
  rarityCode = null,
  artist = null,
  rules = emptyList(),
  images = emptyList(),
  expansion = ExpansionSummary(
    key = ExpansionKey.of(Game.Pokemon, language, id.substringBefore('-')),
    name = id.substringBefore('-'),
    nameEn = null,
    code = null,
  ),
  legalities = legalities,
  variants = emptyList(),
  attributes = CardAttributes.Pokemon(
    supertype = supertype,
    subtypes = subtypes,
    types = types,
    hp = null,
    level = null,
    evolvesFrom = evolvesFrom,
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
    canonicalIncomplete = canonicalIncomplete,
  ),
)

internal fun pokemon(
  name: String,
  id: String = "sv1-1",
  subtypes: List<String?> = listOf("Basic"),
  evolvesFrom: String? = null,
  types: List<String?> = emptyList(),
) = card(name, id, "Pokémon", subtypes, listOfNotNull(evolvesFrom), types = types)

internal fun trainer(
  name: String,
  id: String = "sv1-1",
  subtypes: List<String?> = listOf("Item"),
) = card(name, id, "Trainer", subtypes)

internal fun energy(
  name: String,
  id: String = "sve-1",
  subtypes: List<String?> = listOf("Basic"),
) = card(name, id, "Energy", subtypes)

/** The Japanese print of a Basic Pokémon, marked as the mapper marks one with no English name. */
internal fun japanesePokemon(
  name: String,
  nameEn: String?,
  id: String = "sv1_ja-1",
  subtypes: List<String?> = listOf("Basic"),
) = card(
  name = name,
  id = id,
  supertype = "Pokémon",
  subtypes = subtypes,
  nameEn = nameEn,
  language = "ja",
  canonicalIncomplete = nameEn == null,
)

internal fun expansion(id: String, series: String?, releaseDate: LocalDate? = null) = Expansion(
  key = ExpansionKey.of(Game.Pokemon, "en", id),
  name = id,
  nameEn = id,
  code = null,
  series = series,
  type = null,
  total = null,
  printedTotal = null,
  releaseDate = releaseDate,
  logo = null,
  symbol = null,
)

/** This card as the mapper marks one with a value it does not know. */
internal fun Card.incomplete(): Card =
  copy(attributes = (attributes as CardAttributes.Pokemon).copy(canonicalIncomplete = true))

internal fun Card.unreadable(): Card = copy(attributes = CardAttributes.Unreadable)

internal fun deckOf(vararg cards: Stacked<Card>) = deckOf(cards.toList())

internal fun deckOf(cards: List<Stacked<Card>>) =
  DeckContents(game = Game.Pokemon, format = "standard", cards = mapOf("main" to cards))

internal fun issues(vararg issues: ValidationIssue) = Validation(issues.toList())

internal fun unchecked(reason: UncheckedReason, vararg cards: Card) =
  ValidationIssue.Unchecked(reason, cards.map { it.key })

/** A legal 60 card Charizard ex / Pidgeot ex list. */
internal val CharizardCards: List<Stacked<Card>> = listOf(
  pokemon("Charmander", "sv3pt5-4").stack(4),
  pokemon("Charmeleon", "sv3pt5-5", listOf("Stage 1"), "Charmander").stack(1),
  pokemon("Charizard ex", "sv3-125", listOf("Stage 2", "ex"), "Charmeleon").stack(3),
  pokemon("Pidgey", "sv3pt5-16").stack(2),
  pokemon("Pidgeot ex", "sv3-164", listOf("Stage 2", "ex"), "Pidgeotto").stack(2),
  pokemon("Radiant Charizard", "swsh12pt5-20", listOf("Basic", "Radiant")).stack(1),
  pokemon("Rotom V", "swsh12pt5-45", listOf("Basic", "V")).stack(1),
  pokemon("Lumineon V", "swsh9-40", listOf("Basic", "V")).stack(1),
  pokemon("Manaphy", "swsh9-41").stack(1),
  trainer("Arven", "sv1-166", listOf("Supporter")).stack(4),
  trainer("Iono", "sv2-185", listOf("Supporter")).stack(4),
  trainer("Boss's Orders", "sv2-172", listOf("Supporter")).stack(2),
  trainer("Buddy-Buddy Poffin", "sv5-144").stack(4),
  trainer("Rare Candy", "sv1-191").stack(4),
  trainer("Ultra Ball", "sv1-196").stack(4),
  trainer("Nest Ball", "sv1-181").stack(3),
  trainer("Super Rod", "sv2-188").stack(1),
  trainer("Counter Catcher", "sv4-160").stack(2),
  trainer("Prime Catcher", "sv5-157", listOf("Item", "ACE SPEC")).stack(1),
  trainer("Forest Seal Stone", "swsh12-156", listOf("Pokémon Tool")).stack(1),
  trainer("Technical Machine: Evolution", "sv4-178", listOf("Pokémon Tool")).stack(2),
  trainer("Collapsed Stadium", "swsh9-137", listOf("Stadium")).stack(1),
  trainer("Artazon", "sv2-171", listOf("Stadium")).stack(2),
  trainer("Switch", "sv1-194").stack(2),
  trainer("Lost Vacuum", "swsh12pt5-135").stack(1),
  energy("Basic Fire Energy", "sve-2").stack(6),
)
