package app.deckbox.decks.impl.user

import app.cash.turbine.test
import app.deckbox.common.test.db.breakSnapshot
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.db.mapping.toCard
import app.deckbox.db.user.refreshSnapshot
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.UncheckedReason
import app.deckbox.games.api.Validation
import app.deckbox.games.api.ValidationIssue
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first

/** Design 0001, section 5.2, and design 0006, sections 2 and 3. */
class UserDeckValidationTest : UserDeckTestCase() {

  @Test
  fun aDeckIsCheckedByTheRulesOfItsGameAsItChanges() = deckTest { repository, _ ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    repository.observeValidation(id).test {
      assertThat(awaitItem()).isEqualTo(Validation.Valid)

      // The clock stands still, and the change is still seen
      repository.addCards(id, listOf(charmander.toCard().stack(1)))

      assertThat(awaitItem()?.issues).isEqualTo(
        listOf(
          ValidationIssue.DeckSize(actual = 61, min = 60, max = 60),
          ValidationIssue.CopyLimit("Charmander", actual = 5, limit = 4, cards = listOf(charmander.toCard().key)),
        ),
      )
    }
  }

  @Test
  fun aDraftIsChecked() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    assertThat(checkNotNull(repository.observeValidation(id).first()).isValid).isFalse()
  }

  @Test
  fun aDeckWithACardThatCannotBeCheckedIsNotValid() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)
    val broken = switch.toCard().key
    databases.user.breakSnapshot(broken)

    assertThat(checkNotNull(repository.observeValidation(id).first()).issues)
      .containsExactly(ValidationIssue.Unchecked(UncheckedReason.Incomplete, listOf(broken)))
  }

  @Test
  fun aDeckOfAGameWithoutRulesIsNotValid() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    val validation = repository(databases, definitions = emptyMap()).observeValidation(id).first()

    assertThat(checkNotNull(validation).issues)
      .containsExactly(ValidationIssue.Unchecked(UncheckedReason.Incomplete, legalDeck.map { it.card.key }))
  }

  @Test
  fun aResultIsKeptUntilTheDeckOrACardChanges() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)
    val other = repository.import(Game.Pokemon, "Other", legalDeck.drop(1))

    repeat(3) { repository.observeValidation(id).first() }
    assertThat(rules.checks).isEqualTo(1)

    // Another deck changes nothing for this one
    repository.edit(other) { it.copy(name = "Renamed") }
    repository.observeValidation(id).first()
    assertThat(rules.checks).isEqualTo(1)

    repository.addCards(id, listOf(switch.toCard().stack(1)))
    repository.observeValidation(id).first()
    assertThat(rules.checks).isEqualTo(2)

    pass(1.minutes)
    val limited = charmander.copy(nameEn = null)
    databases.userWriter.write { refreshSnapshot(limited.toCard(), now) }
    assertThat(repository.unchecked(id)).containsExactly(limited.toCard().key)
    assertThat(rules.checks).isEqualTo(3)
  }

  @Test
  fun eachFormatIsCheckedOnce_whateverTheDecksOwnIs() = deckTest { repository, _ ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    val first = repository.observeValidations(id, setOf(null, "standard")).first()
    assertThat(first?.keys).isEqualTo(setOf(null, "standard"))
    assertThat(rules.checks).isEqualTo(2)

    val second = repository.observeValidations(id, setOf("standard", "expanded")).first()
    assertThat(second?.keys).isEqualTo(setOf("standard", "expanded"))
    assertThat(rules.checks).isEqualTo(3)

    repository.observeValidations(id, setOf(null, "standard", "expanded")).first()
    assertThat(rules.checks).isEqualTo(3)
  }

  private suspend fun UserDeckRepository.unchecked(deckId: String) =
    checkNotNull(observeValidation(deckId).first()).issues
      .filterIsInstance<ValidationIssue.Unchecked>()
      .flatMap { it.cards }
}
