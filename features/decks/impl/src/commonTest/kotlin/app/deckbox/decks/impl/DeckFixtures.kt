package app.deckbox.decks.impl

import app.deckbox.core.model.Card
import app.deckbox.core.model.Deck
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Stacked
import app.deckbox.core.model.SuperType
import app.deckbox.core.model.stack
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

internal fun expansion(
  id: String,
  ptcgoCode: String?,
) = Expansion(
  id = id,
  name = id,
  releaseDate = LocalDate(2023, 3, 31),
  total = 0,
  series = "Scarlet & Violet",
  printedTotal = 0,
  legalities = null,
  ptcgoCode = ptcgoCode,
  updatedAt = LocalDateTime(2023, 3, 31, 0, 0),
  images = Expansion.Images("", ""),
)

internal val ScarletViolet = expansion("sv1", "SVI")
internal val PaldeaEvolved = expansion("sv2", "PAL")
internal val ObsidianFlames = expansion("sv3", "OBF")
internal val Pokemon151 = expansion("sv3pt5", "MEW")
internal val ParadoxRift = expansion("sv4", "PAR")
internal val TemporalForces = expansion("sv5", "TEF")
internal val BrilliantStars = expansion("swsh9", "BRS")
internal val SilverTempest = expansion("swsh12", "SIT")
internal val CrownZenith = expansion("swsh12pt5", "CRZ")
internal val ScarletVioletEnergies = expansion("sve", "SVE")

internal fun card(
  name: String,
  expansion: Expansion,
  number: String,
  supertype: SuperType,
  subtypes: List<String>,
  evolvesFrom: String? = null,
) = Card(
  id = "${expansion.id}-$number",
  name = name,
  image = Card.Image("", ""),
  supertype = supertype,
  subtypes = subtypes,
  level = null,
  hp = null,
  types = null,
  evolvesFrom = evolvesFrom,
  evolvesTo = null,
  rules = null,
  ancientTrait = null,
  abilities = null,
  attacks = null,
  weaknesses = null,
  resistances = null,
  retreatCost = null,
  convertedRetreatCost = null,
  number = number,
  expansion = expansion,
  artist = null,
  rarity = null,
  flavorText = null,
  nationalPokedexNumbers = null,
  legalities = null,
  tcgPlayer = null,
  cardMarket = null,
)

internal fun pokemon(
  name: String,
  expansion: Expansion = ScarletViolet,
  number: String = "1",
  subtypes: List<String> = listOf("Basic"),
  evolvesFrom: String? = null,
) = card(name, expansion, number, SuperType.POKEMON, subtypes, evolvesFrom)

internal fun trainer(
  name: String,
  expansion: Expansion = ScarletViolet,
  number: String = "1",
  subtypes: List<String> = listOf("Item"),
) = card(name, expansion, number, SuperType.TRAINER, subtypes)

internal fun energy(
  name: String,
  expansion: Expansion = ScarletVioletEnergies,
  number: String = "1",
  subtypes: List<String> = listOf("Basic"),
) = card(name, expansion, number, SuperType.ENERGY, subtypes)

internal fun deck(name: String) = Deck(
  id = "deck-id",
  name = name,
  createdAt = LocalDateTime(2024, 4, 1, 0, 0),
  updatedAt = LocalDateTime(2024, 4, 1, 0, 0),
)

/**
 * A legal 60 card Charizard ex / Pidgeot ex list.
 */
internal val CharizardDeck: List<Stacked<Card>> = listOf(
  pokemon("Charmander", Pokemon151, "4").stack(4),
  pokemon("Charmeleon", Pokemon151, "5", listOf("Stage 1"), "Charmander").stack(1),
  pokemon("Charizard ex", ObsidianFlames, "125", listOf("Stage 2", "ex"), "Charmeleon").stack(3),
  pokemon("Pidgey", Pokemon151, "16").stack(2),
  pokemon("Pidgeot ex", ObsidianFlames, "164", listOf("Stage 2", "ex"), "Pidgeotto").stack(2),
  pokemon("Radiant Charizard", CrownZenith, "20", listOf("Basic", "Radiant")).stack(1),
  pokemon("Rotom V", CrownZenith, "45", listOf("Basic", "V")).stack(1),
  pokemon("Lumineon V", BrilliantStars, "40", listOf("Basic", "V")).stack(1),
  pokemon("Manaphy", BrilliantStars, "41").stack(1),
  trainer("Arven", ScarletViolet, "166", listOf("Supporter")).stack(4),
  trainer("Iono", PaldeaEvolved, "185", listOf("Supporter")).stack(4),
  trainer("Boss's Orders", PaldeaEvolved, "172", listOf("Supporter")).stack(2),
  trainer("Buddy-Buddy Poffin", TemporalForces, "144").stack(4),
  trainer("Rare Candy", ScarletViolet, "191").stack(4),
  trainer("Ultra Ball", ScarletViolet, "196").stack(4),
  trainer("Nest Ball", ScarletViolet, "181").stack(3),
  trainer("Super Rod", PaldeaEvolved, "188").stack(1),
  trainer("Counter Catcher", ParadoxRift, "160").stack(2),
  trainer("Prime Catcher", TemporalForces, "157", listOf("Item", "ACE SPEC")).stack(1),
  trainer("Forest Seal Stone", SilverTempest, "156", listOf("Pokémon Tool")).stack(1),
  trainer("Technical Machine: Evolution", ParadoxRift, "178", listOf("Pokémon Tool")).stack(2),
  trainer("Collapsed Stadium", BrilliantStars, "137", listOf("Stadium")).stack(1),
  trainer("Artazon", PaldeaEvolved, "171", listOf("Stadium")).stack(2),
  trainer("Switch", ScarletViolet, "194").stack(2),
  trainer("Lost Vacuum", CrownZenith, "135").stack(1),
  energy("Basic Fire Energy", ScarletVioletEnergies, "2").stack(6),
)
