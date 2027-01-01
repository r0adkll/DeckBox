package app.deckbox.ui.decks.builder

import androidx.compose.runtime.Immutable
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.decks.DeckContents
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * The result of a deck's check, as its summary and details show it. Design 0006, section 2 ("Deck checks").
 *
 * @property problems the rules that are broken
 * @property unchecked what could not be checked, by reason
 * @property cardCount copies on the main board
 * @property deckSize how many cards the main board holds at most; null when there is no limit
 * @property isConstructionOnly whether the rules say nothing about legality, because the game has no data for it or the
 * deck has no format. That is no problem of the deck
 */
@Immutable
data class DeckCheck(
  val problems: ImmutableList<ValidationIssue>,
  val unchecked: ImmutableList<UncheckedGroup>,
  val cardCount: Int,
  val deckSize: Int?,
  val isConstructionOnly: Boolean,
) {
  /** Only if everything was checked. */
  val isValid: Boolean get() = problems.isEmpty() && unchecked.isEmpty()

  val uncheckedCards: ImmutableSet<CardKey> = unchecked.flatMap { it.keys }.toImmutableSet()
}

/**
 * @property keys every card concerned. Empty for an empty deck of a game without rules
 * @property cards those of [keys] to show
 */
@Immutable
data class UncheckedGroup(
  val reason: UncheckedReason,
  val keys: ImmutableList<CardKey>,
  val cards: ImmutableList<Card>,
)

/** @param definition null if this build does not have the game. Then nothing was checked, not even construction */
internal fun deckCheck(validation: Validation, contents: DeckContents, definition: GameDefinition?): DeckCheck {
  val (unchecked, problems) = validation.issues.partition { it is ValidationIssue.Unchecked }
  val cards = contents.cards.values.flatten().map { it.card }.associateBy { it.key }
  return DeckCheck(
    problems = problems.toImmutableList(),
    unchecked = unchecked.filterIsInstance<ValidationIssue.Unchecked>()
      .map { UncheckedGroup(it.reason, it.cards.toImmutableList(), it.cards.mapNotNull(cards::get).toImmutableList()) }
      .toImmutableList(),
    cardCount = contents.cards[MAIN_BOARD].orEmpty().sumOf { it.count },
    deckSize = definition?.boards?.find { it.id == MAIN_BOARD }?.max,
    isConstructionOnly = definition != null &&
      (!definition.capabilities.hasLegalityData || contents.format == null),
  )
}
