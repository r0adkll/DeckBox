package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.games.api.ControlHint
import app.deckbox.games.api.FilterPresentation

private const val GROUP_CARD = "card"
private const val GROUP_PRINT = "print"
private const val GROUP_BATTLE = "battle"

/** Every field of the contract's Pokémon search schema. Design 0001, section 7. */
internal val PokemonFilterPresentation: Map<String, FilterPresentation> = mapOf(
  PokemonFieldIds.SUPERTYPE to FilterPresentation("filter_supertype", GROUP_CARD, 0, ControlHint.Chips),
  PokemonFieldIds.TYPES to FilterPresentation("filter_types", GROUP_CARD, 1, ControlHint.Symbols),
  PokemonFieldIds.SUBTYPES to FilterPresentation("filter_subtypes", GROUP_CARD, 2, ControlHint.List),
  PokemonFieldIds.HP to FilterPresentation("filter_hp", GROUP_CARD, 3, ControlHint.Range),
  PokemonFieldIds.EVOLVES_FROM to FilterPresentation("filter_evolves_from", GROUP_CARD, 4, ControlHint.Text),
  PokemonFieldIds.EXPANSION to FilterPresentation("filter_expansion", GROUP_PRINT, 5, ControlHint.Expansion),
  PokemonFieldIds.RARITY to FilterPresentation("filter_rarity", GROUP_PRINT, 6, ControlHint.List),
  PokemonFieldIds.ATTACK_COST to FilterPresentation("filter_attack_cost", GROUP_BATTLE, 7, ControlHint.Range),
  PokemonFieldIds.ATTACK_DAMAGE to FilterPresentation("filter_attack_damage", GROUP_BATTLE, 8, ControlHint.Range),
  PokemonFieldIds.WEAKNESSES to FilterPresentation("filter_weaknesses", GROUP_BATTLE, 9, ControlHint.Symbols),
  PokemonFieldIds.RESISTANCES to FilterPresentation("filter_resistances", GROUP_BATTLE, 10, ControlHint.Symbols),
  PokemonFieldIds.RETREAT_COST to FilterPresentation("filter_retreat_cost", GROUP_BATTLE, 11, ControlHint.Range),
)
