package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.games.api.ControlHint
import app.deckbox.games.api.FilterPresentation

/** Every field of the contract's Pokémon search schema. Design 0001, section 7. */
internal val PokemonFilterPresentation: Map<String, FilterPresentation> = mapOf(
  PokemonFieldIds.SUPERTYPE to
    FilterPresentation(PokemonLabels.FILTER_SUPERTYPE, PokemonLabels.FILTER_GROUP_CARD, 0, ControlHint.Chips),
  PokemonFieldIds.TYPES to
    FilterPresentation(PokemonLabels.FILTER_TYPES, PokemonLabels.FILTER_GROUP_CARD, 1, ControlHint.Symbols),
  PokemonFieldIds.SUBTYPES to
    FilterPresentation(PokemonLabels.FILTER_SUBTYPES, PokemonLabels.FILTER_GROUP_CARD, 2, ControlHint.List),
  PokemonFieldIds.HP to
    FilterPresentation(PokemonLabels.FILTER_HP, PokemonLabels.FILTER_GROUP_CARD, 3, ControlHint.Range),
  PokemonFieldIds.EVOLVES_FROM to
    FilterPresentation(PokemonLabels.FILTER_EVOLVES_FROM, PokemonLabels.FILTER_GROUP_CARD, 4, ControlHint.Text),
  PokemonFieldIds.EXPANSION to
    FilterPresentation(PokemonLabels.FILTER_EXPANSION, PokemonLabels.FILTER_GROUP_PRINT, 5, ControlHint.Expansion),
  PokemonFieldIds.RARITY to
    FilterPresentation(PokemonLabels.FILTER_RARITY, PokemonLabels.FILTER_GROUP_PRINT, 6, ControlHint.List),
  PokemonFieldIds.ATTACK_COST to
    FilterPresentation(PokemonLabels.FILTER_ATTACK_COST, PokemonLabels.FILTER_GROUP_BATTLE, 7, ControlHint.Range),
  PokemonFieldIds.ATTACK_DAMAGE to
    FilterPresentation(PokemonLabels.FILTER_ATTACK_DAMAGE, PokemonLabels.FILTER_GROUP_BATTLE, 8, ControlHint.Range),
  PokemonFieldIds.WEAKNESSES to
    FilterPresentation(PokemonLabels.FILTER_WEAKNESSES, PokemonLabels.FILTER_GROUP_BATTLE, 9, ControlHint.Symbols),
  PokemonFieldIds.RESISTANCES to
    FilterPresentation(PokemonLabels.FILTER_RESISTANCES, PokemonLabels.FILTER_GROUP_BATTLE, 10, ControlHint.Symbols),
  PokemonFieldIds.RETREAT_COST to
    FilterPresentation(PokemonLabels.FILTER_RETREAT_COST, PokemonLabels.FILTER_GROUP_BATTLE, 11, ControlHint.Range),
)
