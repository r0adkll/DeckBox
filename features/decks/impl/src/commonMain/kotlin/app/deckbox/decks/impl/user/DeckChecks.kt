package app.deckbox.decks.impl.user

import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.UserScope
import app.deckbox.core.games.Game
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.validate
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Checks decks by their game's rules, and keeps the results in memory. Design 0001, section 5.2. */
@SingleIn(UserScope::class)
@Inject
class DeckChecks(private val definitions: Map<Game, GameDefinition>) {

  /**
   * The state of a stored deck. Its cards cannot change without one of these.
   *
   * @property refreshedAt the newest of its snapshots
   */
  data class Version(val updatedAt: Instant, val refreshedAt: Instant?)

  private class Checked(val version: Version, val byFormat: Map<String?, Validation>)

  private val checked = MutableStateFlow<Map<String, Checked>>(emptyMap())

  /** The result for each of [formats]. [contents] is called only if one of them is not known for this [version]. */
  fun check(
    deckId: String,
    version: Version,
    formats: Set<String?>,
    contents: () -> DeckContents,
  ): Map<String?, Validation> {
    val known = checked.value[deckId]?.takeIf { it.version == version }?.byFormat.orEmpty()
    val unknown = formats - known.keys
    if (unknown.isEmpty()) return known.filterKeys { it in formats }

    val deck = contents()
    val new = unknown.associateWith { check(deck.copy(format = it)) }
    checked.update { all ->
      // Another check of this version may have added formats meanwhile
      val current = all[deckId]?.takeIf { it.version == version }?.byFormat.orEmpty()
      all + (deckId to Checked(version, current + new))
    }
    return (known + new).filterKeys { it in formats }
  }

  private fun check(contents: DeckContents): Validation = definitions[contents.game]?.validate(contents)
    // Without the game's rules nothing was checked, and that must not read as valid
    ?: Validation(
      listOf(
        ValidationIssue.Unchecked(
          reason = UncheckedReason.Incomplete,
          cards = contents.cards.values.flatten().map { it.card.key }.distinct(),
        ),
      ),
    )

  fun forget(deckId: String) = checked.update { it - deckId }
}
