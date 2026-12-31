package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.games.api.Label
import app.deckbox.games.api.RelatedCards

/**
 * Cards of the same name, then the cards that [card] evolves from. "Evolves into" is dropped (design 0001, section 9).
 *
 * The rows are searched in the card's language. They use printed names, because direct mode may match no others (design
 * 0006, section 2).
 */
internal fun pokemonRelated(card: Card): List<RelatedCards> {
  val similar = listOf(card.name.replace(Parenthetical, "").trim())
    .map { related(PokemonLabels.RELATED_SIMILAR, it, TextMatch.Mode.Contains) }
  val evolvesFrom = card.printedEvolvesFrom()
    .map { related(PokemonLabels.RELATED_EVOLVES_FROM, it, TextMatch.Mode.Exact) }
  return (similar + evolvesFrom).filterNot { it.query.text?.text.isNullOrEmpty() }
}

private fun related(labelKey: String, name: String, mode: TextMatch.Mode) =
  RelatedCards(Label(labelKey), CardQuery(text = TextMatch(name, mode)))

/** The names as printed where they line up with the canonical ones, and otherwise the canonical ones. */
private fun Card.printedEvolvesFrom(): List<String> {
  val printed = (attributes as? CardAttributes.Pokemon)
    ?.let { pokemon -> pokemon.native?.evolvesFrom?.takeIf { it.size == pokemon.evolvesFrom.size } }
  return (printed ?: evolvesFrom).map { it.trim() }.distinct()
}

/** A note after the name, such as a card number. */
private val Parenthetical = "\\s*\\(.*\\)".toRegex()
