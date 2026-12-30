package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.PokemonIssueCodes

/**
 * A deck has at least one Basic Pokémon.
 *
 * One known Basic is enough whatever the other cards are. Without one, an unchecked card might be the Basic, so the
 * rule is not broken but unchecked.
 */
internal object BasicRule : Rule {
  override val name: String = "basic-rule"

  override fun check(deck: DeckContents): Validation {
    val (cards, unchecked) = deck.readCanonical()
    return when {
      cards.any { it.isBasicPokemon } -> Validation.Valid
      unchecked.isNotEmpty() -> Validation(unchecked)
      else -> Validation(listOf(NoBasic))
    }
  }

  private val NoBasic = ValidationIssue.GameSpecific(
    code = PokemonIssueCodes.NO_BASIC_POKEMON,
    args = emptyList(),
    cards = emptyList(),
  )

  private val CheckedCard.isBasicPokemon: Boolean
    get() = supertype == SUPERTYPE_POKEMON && SUBTYPE_BASIC in subtypes
}
