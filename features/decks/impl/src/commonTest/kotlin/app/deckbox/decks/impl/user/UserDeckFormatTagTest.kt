package app.deckbox.decks.impl.user

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.stack
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.db.mapping.toCard
import app.deckbox.features.decks.api.user.observeFormatTag
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.Rule
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.flow.first

/** Design 0006, section 3, "Deck tags", with a game that has the legality data and the rule Pokémon waits for (#565). */
class UserDeckFormatTagTest : UserDeckTestCase() {

  private val legalities = GameWithLegalities(rules)

  @Test
  fun aDeckHasTheFirstFormatInWhichEveryCardIsLegal() {
    testTag(standard, standard, expected = "standard")
    testTag(standard, expanded, expected = "expanded")
    testTag(standard, expanded, unlimited, expected = "unlimited")
  }

  @Test
  fun aCardThatIsNotLegalAnywhereOrHasNoLegalitiesRemovesTheTag() {
    testTag(standard, mapOf("standard" to "Banned", "expanded" to "Banned", "unlimited" to "Banned"), expected = null)
    testTag(standard, emptyMap(), expected = null)
    testTag(standard, mapOf("standard" to "a value nobody knows"), expected = null)
  }

  @Test
  fun aGameWithoutLegalityDataHasNoTagAndChecksNothing() = deckTest { repository, _ ->
    val id = repository.import(Game.Pokemon, "Deck", listOf(card(0, standard).stack(4)))

    assertThat(repository.observeFormatTag(id, rules).first()).isNull()
    assertThat(repository.observeFormatTag(id, definition = null).first()).isNull()
    assertThat(rules.checks).isEqualTo(0)
  }

  @Test
  fun aDeckThatIsGoneHasNoTag() = deckTest { repository, _ ->
    assertThat(repository.observeFormatTag("gone", legalities).first()).isNull()
  }

  /** The decks are unfinished and break the copy limit, which a tag does not look at. */
  private fun testTag(vararg cards: Map<String, String>, expected: String?) = deckTest { _, databases ->
    val repository = repository(databases, definitions = mapOf(Game.Pokemon to legalities))
    val id = repository.import(Game.Pokemon, "Deck", cards.mapIndexed { i, it -> card(i, it).stack(5) })

    assertThat(repository.observeFormatTag(id, legalities).first()?.id).isEqualTo(expected)
  }

  private fun card(index: Int, legalities: Map<String, String>): Card =
    cardDto("sv3-$index", "Card $index", "Trainer", "Item").copy(legalities = legalities).toCard()

  private companion object {
    val unlimited = mapOf("standard" to "Banned", "expanded" to "Banned", "unlimited" to "Legal")
    val expanded = unlimited + ("expanded" to "Legal")
    val standard = expanded + ("standard" to "Legal")
  }
}

private class GameWithLegalities(private val base: GameDefinition) : GameDefinition by base {
  override val capabilities = base.capabilities.copy(hasLegalityData = true)

  override val rules: Set<Rule> = base.rules + object : Rule {
    override val name = "legality"

    override fun check(deck: DeckContents): Validation {
      val format = formats.find { it.id == deck.format } ?: return Validation.Valid
      val (unknown, known) = deck.cards.values.flatten().map { it.card }
        .filterNot(format::isKnownLegal)
        .partition { it.legalities[format.id] == null }
      val issues = listOf(
        ValidationIssue.GameSpecific("not_legal", listOf(format.id), known.map { it.key }),
        ValidationIssue.Unchecked(UncheckedReason.Incomplete, unknown.map { it.key }),
      )
      return Validation(issues.filter { it.cards.isNotEmpty() })
    }
  }
}
