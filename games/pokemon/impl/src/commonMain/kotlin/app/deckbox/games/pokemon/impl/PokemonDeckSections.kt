package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.model.Stacked
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_ENERGY
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_POKEMON
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_TRAINER

/**
 * Pokémon, trainers and energy, in that order.
 *
 * An evolution line is in the Pokémon section even if it starts with a trainer, such as a fossil. So is a card with an
 * unknown supertype, because every card has to be listed.
 */
internal fun pokemonSections(cards: List<Stacked<Card>>): List<DeckSection> {
  val (lines, singles) = arrangeEvolutions(cards).partition { it is DeckItem.Group }
  val trainers = singles.filter { it.supertype == SUPERTYPE_TRAINER }
  val energy = singles.filter { it.supertype == SUPERTYPE_ENERGY }
  val pokemon = singles.filter { it.supertype != SUPERTYPE_TRAINER && it.supertype != SUPERTYPE_ENERGY }

  return listOf(
    section(
      id = "pokemon",
      labelKey = PokemonLabels.SECTION_POKEMON,
      symbol = SUPERTYPE_POKEMON,
      items = lines.sortedByName() + pokemon.sortedByName(),
      tip = DeckTip(PokemonLabels.TIP_POKEMON, PokemonPickerIds.POKEMON),
    ),
    section(
      id = "trainer",
      labelKey = PokemonLabels.SECTION_TRAINER,
      symbol = SUPERTYPE_TRAINER,
      items = trainers.sortedByName(),
      tip = DeckTip(PokemonLabels.TIP_TRAINER, PokemonPickerIds.TRAINER),
    ),
    section(
      id = "energy",
      labelKey = PokemonLabels.SECTION_ENERGY,
      symbol = SUPERTYPE_ENERGY,
      items = energy.sortedByName(),
      tip = DeckTip(PokemonLabels.TIP_ENERGY, PokemonPickerIds.ENERGY),
    ),
  )
}

/** Copies by supertype. A card with an unknown one is in no counter. */
internal fun pokemonCounters(cards: List<Stacked<Card>>): List<DeckCounter> {
  fun counter(labelKey: String, supertype: String) =
    DeckCounter(labelKey, supertype, cards.filter { it.card.supertype == supertype }.sumOf { it.count })

  return listOf(
    counter(PokemonLabels.COUNTER_POKEMON, SUPERTYPE_POKEMON),
    counter(PokemonLabels.COUNTER_TRAINER, SUPERTYPE_TRAINER),
    counter(PokemonLabels.COUNTER_ENERGY, SUPERTYPE_ENERGY),
  )
}

private fun section(id: String, labelKey: String, symbol: String, items: List<DeckItem>, tip: DeckTip) =
  DeckSection(id, labelKey, symbol, items, tip.takeIf { items.isEmpty() })

private fun List<DeckItem>.sortedByName(): List<DeckItem> = sortedBy { it.cards.first().card.groupingName }

private val DeckItem.supertype: String? get() = cards.first().card.supertype

private val Card.supertype: String? get() = (attributes as? CardAttributes.Pokemon)?.supertype
