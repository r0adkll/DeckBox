package app.deckbox.games.pokemon.impl.rules

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.decks.DeckContents
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.ValidationIssue

internal const val SUPERTYPE_POKEMON = "Pokémon"
internal const val SUPERTYPE_TRAINER = "Trainer"
internal const val SUPERTYPE_ENERGY = "Energy"
internal const val SUBTYPE_BASIC = "Basic"
internal const val SUBTYPE_BABY = "Baby"

/** Every card of the deck. Pokémon has one board, so a card filed under any other id still counts. */
internal val DeckContents.allCards: List<Stacked<Card>> get() = cards.values.flatten()

/** A card whose canonical values are all known, with the ones the rules read. */
internal data class CheckedCard(
  val key: CardKey,
  val nameEn: String,
  val supertype: String,
  val subtypes: List<String>,
  val count: Int,
)

/** A deck split into the cards the rules can judge and an issue for each reason they cannot judge the others. */
internal data class CheckedCards(
  val cards: List<CheckedCard>,
  val unchecked: List<ValidationIssue.Unchecked>,
)

internal fun DeckContents.readCanonical(): CheckedCards {
  val cards = mutableListOf<CheckedCard>()
  val unchecked = mutableMapOf<UncheckedReason, MutableSet<CardKey>>()
  allCards.forEach { stack ->
    when (val read = stack.read()) {
      is Read.Known -> cards += read.card
      is Read.Unknown -> unchecked.getOrPut(read.reason) { mutableSetOf() } += stack.card.key
    }
  }
  return CheckedCards(
    cards = cards,
    unchecked = unchecked.map { (reason, keys) -> ValidationIssue.Unchecked(reason, keys.toList()) },
  )
}

private sealed interface Read {
  data class Known(val card: CheckedCard) : Read
  data class Unknown(val reason: UncheckedReason) : Read
}

private fun Stacked<Card>.read(): Read {
  val attributes = when (val attributes = card.attributes) {
    is CardAttributes.Pokemon -> attributes
    CardAttributes.Unreadable -> return Read.Unknown(UncheckedReason.Incomplete)
  }
  val nameEn = card.nameEn
  if (nameEn.isNullOrBlank()) return Read.Unknown(UncheckedReason.NoEnglishName)

  // The mapper marks a card with either gap, but a rule must not depend on that to avoid a wrong answer
  val supertype = attributes.supertype
  val subtypes = attributes.subtypes.filterNotNull()
  if (attributes.canonicalIncomplete || supertype == null || subtypes.size != attributes.subtypes.size) {
    return Read.Unknown(UncheckedReason.Incomplete)
  }
  return Read.Known(CheckedCard(card.key, nameEn, supertype, subtypes, count))
}

/** The cards of each English name, ignoring case, in the order the names first appear. */
internal fun List<CheckedCard>.groupByName(): Collection<List<CheckedCard>> = groupBy { it.nameEn.lowercase() }.values

internal val List<CheckedCard>.copies: Int get() = sumOf { it.count }

internal val List<CheckedCard>.keys: List<CardKey> get() = map { it.key }.distinct()
