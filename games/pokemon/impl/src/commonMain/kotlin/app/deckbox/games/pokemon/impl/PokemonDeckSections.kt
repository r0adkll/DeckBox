package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Stacked
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_ENERGY
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_POKEMON
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_TRAINER

private val KnownSupertypes = setOf(SUPERTYPE_POKEMON, SUPERTYPE_TRAINER, SUPERTYPE_ENERGY)

/**
 * Pokémon, trainers, energy and then every card whose supertype is none of these.
 *
 * An evolution line is in the Pokémon section whatever its cards are, since it can start with a trainer, such as a
 * fossil.
 */
internal fun pokemonSections(board: DeckBoard, cards: List<Stacked<Card>>): List<DeckSection> {
  val (lines, singles) = arrangeEvolutions(cards).partition { it is DeckItem.Group }
  fun singlesOf(supertype: String) = singles.filter { it.supertype == supertype }.sortedByName()

  return listOf(
    section(
      id = "pokemon",
      labelKey = PokemonLabels.SECTION_POKEMON,
      symbol = SUPERTYPE_POKEMON,
      items = lines.sortedByName() + singlesOf(SUPERTYPE_POKEMON),
      exportName = "Pokemon",
      tip = { DeckTip(Label(PokemonLabels.TIP_POKEMON), PokemonPickerIds.POKEMON) },
    ),
    section(
      id = "trainer",
      labelKey = PokemonLabels.SECTION_TRAINER,
      symbol = SUPERTYPE_TRAINER,
      items = singlesOf(SUPERTYPE_TRAINER),
      exportName = "Trainers",
      tip = { DeckTip(Label(PokemonLabels.TIP_TRAINER), PokemonPickerIds.TRAINER) },
    ),
    section(
      id = "energy",
      labelKey = PokemonLabels.SECTION_ENERGY,
      symbol = SUPERTYPE_ENERGY,
      items = singlesOf(SUPERTYPE_ENERGY),
      exportName = "Energy",
      tip = { energyTip(board, cards) },
    ),
    section(
      id = "other",
      labelKey = PokemonLabels.SECTION_OTHER,
      symbol = null,
      items = singles.filter { it.supertype !in KnownSupertypes }.sortedByName(),
      exportName = "Other",
      tip = { null },
    ),
  )
}

/** Copies by supertype. Cards with none of the known ones are counted only when there are any. */
internal fun pokemonCounters(cards: List<Stacked<Card>>): List<DeckCounter> {
  fun counter(labelKey: String, supertype: String) =
    DeckCounter(Label(labelKey), supertype, cards.filter { it.card.supertype == supertype }.sumOf { it.count })

  val other = cards.filter { it.card.supertype !in KnownSupertypes }.sumOf { it.count }
  return listOfNotNull(
    counter(PokemonLabels.COUNTER_POKEMON, SUPERTYPE_POKEMON),
    counter(PokemonLabels.COUNTER_TRAINER, SUPERTYPE_TRAINER),
    counter(PokemonLabels.COUNTER_ENERGY, SUPERTYPE_ENERGY),
    DeckCounter(Label(PokemonLabels.COUNTER_OTHER), symbol = null, count = other).takeIf { other > 0 },
  )
}

private fun energyTip(board: DeckBoard, cards: List<Stacked<Card>>): DeckTip {
  val suggestion = suggestBasicEnergy(board, cards)
  val pickerId = if (suggestion != null) PokemonPickerIds.BASIC_ENERGY else PokemonPickerIds.ENERGY
  return DeckTip(Label(PokemonLabels.TIP_ENERGY), pickerId, suggestion)
}

private fun section(
  id: String,
  labelKey: String,
  symbol: String?,
  items: List<DeckItem>,
  exportName: String,
  tip: () -> DeckTip?,
) = DeckSection(id, Label(labelKey), symbol, items, if (items.isEmpty()) tip() else null, exportName)

private fun List<DeckItem>.sortedByName(): List<DeckItem> = sortedBy { it.cards.first().card.groupingName }

private val DeckItem.supertype: String? get() = cards.first().card.supertype

private val Card.supertype: String? get() = (attributes as? CardAttributes.Pokemon)?.supertype
