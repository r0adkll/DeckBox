package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.games.api.Label
import app.deckbox.games.api.Picker
import app.deckbox.games.pokemon.impl.rules.SUBTYPE_BASIC
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_ENERGY
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_POKEMON
import app.deckbox.games.pokemon.impl.rules.SUPERTYPE_TRAINER

internal object PokemonPickerIds {
  const val POKEMON = "pokemon"
  const val TRAINER = "trainer"
  const val ENERGY = "energy"
  const val BASIC_ENERGY = "basic-energy"

  /** Followed by the canonical name of the card to evolve, since an id is all that a screen key holds. */
  const val EVOLVES_FROM_PREFIX = "evolves-from:"
}

internal val PokemonPickers: List<Picker> = listOf(
  Picker(PokemonPickerIds.POKEMON, Label(PokemonLabels.PICKER_POKEMON), listOf(supertypeIs(SUPERTYPE_POKEMON))),
  Picker(PokemonPickerIds.TRAINER, Label(PokemonLabels.PICKER_TRAINER), listOf(supertypeIs(SUPERTYPE_TRAINER))),
  Picker(PokemonPickerIds.ENERGY, Label(PokemonLabels.PICKER_ENERGY), listOf(supertypeIs(SUPERTYPE_ENERGY))),
  Picker(
    id = PokemonPickerIds.BASIC_ENERGY,
    label = Label(PokemonLabels.PICKER_BASIC_ENERGY),
    clauses = listOf(
      supertypeIs(SUPERTYPE_ENERGY),
      Clause.Equals(PokemonFieldIds.SUBTYPES, SUBTYPE_BASIC),
    ),
  ),
)

/** Evolutions are matched on the canonical name, so a card without one has no picker. */
internal fun pokemonPickers(card: Card): List<Picker> {
  val isPokemon = (card.attributes as? CardAttributes.Pokemon)?.supertype == SUPERTYPE_POKEMON
  val name = card.nameEn?.takeIf { it.isNotBlank() }
  return if (isPokemon && name != null) listOf(evolvesFromPicker(name)) else emptyList()
}

internal fun pokemonPicker(id: String): Picker? =
  PokemonPickers.find { it.id == id }
    ?: id.takeIf { it.startsWith(PokemonPickerIds.EVOLVES_FROM_PREFIX) }
      ?.removePrefix(PokemonPickerIds.EVOLVES_FROM_PREFIX)
      ?.takeIf { it.isNotBlank() }
      ?.let(::evolvesFromPicker)

private fun evolvesFromPicker(name: String) = Picker(
  id = PokemonPickerIds.EVOLVES_FROM_PREFIX + name,
  label = Label(PokemonLabels.PICKER_EVOLVES_FROM, listOf(name)),
  clauses = listOf(Clause.Equals(PokemonFieldIds.EVOLVES_FROM, name)),
)

private fun supertypeIs(supertype: String) = Clause.Equals(PokemonFieldIds.SUPERTYPE, supertype)
