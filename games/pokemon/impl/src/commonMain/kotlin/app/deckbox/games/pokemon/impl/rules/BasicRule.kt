package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.Rule
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.PokemonIssueCodes

/**
 * A deck has at least one Basic Pokémon. Babies are Basics, though Scrydex gives them the subtype "Baby" alone.
 *
 * One known Basic is enough whatever the other cards are. Without one, an unchecked card or a Pokémon with no subtypes
 * might be the Basic, so the rule is not broken but unchecked.
 */
internal object BasicRule : Rule {
  override val name: String = "basic-rule"

  override fun check(deck: DeckContents): Validation {
    val (cards, unchecked) = deck.readCanonical()
    if (cards.any { it.isBasicPokemon }) return Validation.Valid

    val mightBeBasic = unchecked.including(cards.filter { it.isPokemon && it.subtypes.isEmpty() }.keys)
    return if (mightBeBasic.isEmpty()) Validation(listOf(NoBasic)) else Validation(mightBeBasic)
  }

  /** Adds [keys] to the cards reported as incomplete, so that there stays one issue for each reason. */
  private fun List<ValidationIssue.Unchecked>.including(keys: List<CardKey>): List<ValidationIssue.Unchecked> {
    if (keys.isEmpty()) return this
    val (incomplete, others) = partition { it.reason == UncheckedReason.Incomplete }
    val cards = (incomplete.flatMap { it.cards } + keys).distinct()
    return others + ValidationIssue.Unchecked(UncheckedReason.Incomplete, cards)
  }

  private val NoBasic = ValidationIssue.GameSpecific(
    code = PokemonIssueCodes.NO_BASIC_POKEMON,
    args = emptyList(),
    cards = emptyList(),
  )

  private val CheckedCard.isPokemon: Boolean get() = supertype == SUPERTYPE_POKEMON

  private val CheckedCard.isBasicPokemon: Boolean
    get() = isPokemon && (SUBTYPE_BASIC in subtypes || SUBTYPE_BABY in subtypes)
}
