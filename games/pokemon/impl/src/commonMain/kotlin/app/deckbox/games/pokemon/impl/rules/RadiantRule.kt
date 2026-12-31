package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.pokemon.impl.PokemonIssueCodes

/** A deck has at most one Radiant Pokémon. */
internal object RadiantRule : Rule {
  override val name: String = "radiant-rule"

  override fun check(deck: DeckContents): Validation = deck.checkOneOf("Radiant", PokemonIssueCodes.RADIANT_LIMIT)
}
