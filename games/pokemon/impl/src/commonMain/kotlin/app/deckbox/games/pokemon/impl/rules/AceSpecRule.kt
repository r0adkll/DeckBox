package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.pokemon.impl.PokemonIssueCodes

/** A deck has at most one ACE SPEC card, Trainer or Energy. */
internal object AceSpecRule : Rule {
  override val name: String = "ace-spec-rule"

  override fun check(deck: DeckContents): Validation = deck.checkOneOf("ACE SPEC", PokemonIssueCodes.ACE_SPEC_LIMIT)
}
