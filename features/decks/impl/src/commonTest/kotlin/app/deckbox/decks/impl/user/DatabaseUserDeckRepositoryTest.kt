package app.deckbox.decks.impl.user

import app.cash.turbine.test
import app.deckbox.common.test.db.UNKNOWN_GAME_ID
import app.deckbox.common.test.db.insertUnknownGameRows
import app.deckbox.common.test.db.unknownGameRows
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.core.model.stack
import app.deckbox.db.mapping.toCard
import app.deckbox.db.user.Booster_pack_cards
import app.deckbox.db.user.Booster_packs
import app.deckbox.db.user.WriteRefusedException
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.features.decks.api.user.DeckSummary
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent

@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseUserDeckRepositoryTest : UserDeckTestCase() {

  // Drafts

  @Test
  fun aDraftIsShownButNotStoredUntilItChanges() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    repository.observeDeck(id).test {
      assertThat(awaitItem()?.name).isNull()
      assertThat(repository.observeContents(id).first()?.cards).isEqualTo(emptyMap())
      assertThat(repository.observeDecks().first()).isEmpty()

      pass(1.minutes)
      assertThat(repository.edit(id) { it.copy(name = "Fire") }).isTrue()

      // Never null in between, although the draft goes when the row is there
      assertThat(awaitItem()?.name).isEqualTo("Fire")
      runCurrent()
      expectNoEvents()
    }
    assertThat(repository.observeDecks().first().single().deck.id).isEqualTo(id)
  }

  @Test
  fun aDraftWhoseFirstWriteFailsStaysADraft() = deckTest { repository, databases ->
    val id = repository.createDraft(Game.Pokemon)

    assertFailure { repository.addCards(id, listOf(charmander.toCard().stack(0))) }
      .isInstanceOf<IllegalArgumentException>()
    assertThat(repository.addBoosterPack(id, "unknown")).isFalse()

    assertThat(repository.observeDeck(id).first()).isNotNull()
    assertThat(repository.observeDecks().first()).isEmpty()
    assertThat(databases.user.userCardQueries.selectKeys().executeAsList()).isEmpty()
  }

  @Test
  fun clearedAndDeletedDraftsAreGone() = deckTest { repository, _ ->
    val cleared = repository.createDraft(Game.Pokemon)
    repository.clearDrafts()
    assertThat(repository.observeDeck(cleared).first()).isNull()
    assertThat(repository.edit(cleared) { it.copy(name = "Fire") }).isFalse()

    val deleted = repository.createDraft(Game.Pokemon)
    repository.delete(deleted)
    assertThat(repository.observeDeck(deleted).first()).isNull()
  }

  @Test
  fun aDeletedDeckDoesNotComeBackAsItsDraft() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    // Cancelled as soon as the write is queued, as when the user leaves the builder
    launch(start = CoroutineStart.UNDISPATCHED) { repository.edit(id) { it.copy(name = "Fire") } }.cancel()
    runCurrent()
    assertThat(repository.observeDeck(id).first()?.name).isEqualTo("Fire")

    repository.delete(id)

    assertThat(repository.observeDeck(id).first()).isNull()
  }

  // Editing

  @Test
  fun editingStoresTheDetailsAndIgnoresTheRest() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    val before = checkNotNull(repository.observeDeck(id).first())
    pass(1.minutes)

    repository.edit(id) {
      it.copy(
        id = "other",
        game = Game.Lorcana,
        name = "Fire",
        description = "Hot",
        tags = it.tags + "best",
        format = "standard",
        createdAt = now,
      )
    }

    assertThat(repository.observeDeck(id).first()).isEqualTo(
      before.copy(name = "Fire", description = "Hot", tags = setOf("best"), format = "standard", updatedAt = now),
    )
  }

  @Test
  fun copiesAddUpPerBoardAndKeepTheOrderTheyWereAddedIn() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    repository.addCards(id, listOf(switch.toCard().stack(1), charmander.toCard().stack(2)))
    repository.addCards(id, listOf(charmander.toCard().stack(1)), board = "sideboard")
    repository.addCards(id, listOf(switch.toCard().stack(3)))

    assertThat(repository.counts(id)).containsExactly("Switch" to 4, "Charmander" to 2)
    assertThat(repository.counts(id, "sideboard")).containsExactly("Charmander" to 1)
  }

  @Test
  fun aCardAddedAgainComesLast_alsoTogetherWithANewOne() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    repository.addCards(id, listOf(switch.toCard().stack(1), charmander.toCard().stack(1)))

    repository.removeCard(id, switch.toCard().key)
    repository.addCards(id, listOf(switch.toCard().stack(1)))
    assertThat(repository.counts(id)).containsExactly("Charmander" to 1, "Switch" to 1)

    repository.removeCard(id, charmander.toCard().key)
    repository.addCards(id, listOf(fireEnergy.toCard().stack(1), charmander.toCard().stack(1)))
    assertThat(repository.counts(id)).containsExactly("Switch" to 1, "Basic Fire Energy" to 1, "Charmander" to 1)
    assertThat(repository.observeDecks().first().single().images)
      .containsExactly("sv1-194-small", "sve-2-small", "sv3-26-small")
  }

  @Test
  fun aChangeThatChangesNothingStoresNothing() = deckTest { repository, databases ->
    databases.userWriter.write {
      boosterPackQueries.upsert(Booster_packs("empty", Game.Pokemon, "Pack", now, now, null))
    }
    val draft = repository.createDraft(Game.Pokemon)
    val stored = repository.import(Game.Pokemon, "Deck", listOf(switch.toCard().stack(1)))
    val before = repository.observeDeck(stored).first()
    pass(1.minutes)

    listOf(draft, stored).forEach { id ->
      assertThat(repository.edit(id) { it.copy(id = "other") }).isFalse()
      assertThat(repository.addCards(id, emptyList())).isFalse()
      assertThat(repository.addBoosterPack(id, "empty")).isFalse()
      assertThat(repository.removeCopies(id, charmander.toCard().key)).isFalse()
      assertThat(repository.removeCard(id, charmander.toCard().key)).isFalse()
      assertThat(repository.removeCard(id, switch.toCard().key, board = "sideboard")).isFalse()
    }

    assertThat(repository.observeDecks().first().map { it.deck }).containsExactly(before)
    assertThat(repository.observeDeck(draft).first()).isNotNull()
  }

  @Test
  fun copiesAreRemovedFromOneBoardAndACardCanBeAddedAgain() = deckTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    val card = charmander.toCard()
    repository.addCards(id, listOf(card.stack(4)))
    repository.addCards(id, listOf(card.stack(1)), board = "sideboard")

    repository.removeCopies(id, card.key)
    assertThat(repository.counts(id)).containsExactly("Charmander" to 3)
    repository.removeCopies(id, card.key, count = 5)
    assertThat(repository.counts(id)).isEmpty()
    repository.addCards(id, listOf(card.stack(2)))
    assertThat(repository.counts(id)).containsExactly("Charmander" to 2)
    repository.removeCard(id, card.key)
    assertThat(repository.counts(id)).isEmpty()

    assertThat(repository.counts(id, "sideboard")).containsExactly("Charmander" to 1)
    assertFailure { repository.removeCopies(id, card.key, count = 0) }.isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun cardsAreAddedTogetherOrNotAtAll() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", listOf(switch.toCard().stack(1)))
    val unreadable = charmander.toCard().copy(attributes = CardAttributes.Unreadable)
    val otherGame = testPokemonCard("1-1").copy(
      key = CardKey.of(Game.Lorcana, "en", "1-1"),
      attributes = CardAttributes.Unreadable,
    )

    listOf(unreadable, otherGame).forEach { bad ->
      assertFailure { repository.addCards(id, listOf(fireEnergy.toCard().stack(1), bad.stack(1))) }
        .isInstanceOf<IllegalArgumentException>()
    }

    assertThat(repository.counts(id)).containsExactly("Switch" to 1)
    assertThat(databases.user.userCardQueries.selectKeys().executeAsList()).containsExactly(switch.toCard().key)
  }

  @Test
  fun aBoosterPackIsAddedOnTopOfTheDeck() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", listOf(switch.toCard().stack(1)))
    databases.userWriter.write {
      boosterPackQueries.upsert(Booster_packs("pack", Game.Pokemon, "Pack", now, now, null))
      boosterPackQueries.upsert(Booster_packs("lorcana", Game.Lorcana, "Pack", now, now, null))
      listOf(switch to 2, fireEnergy to 5).forEach { (card, count) ->
        ensureSnapshot(card.toCard(), now)
        boosterPackCardQueries.add(Booster_pack_cards(card.id, "pack", card.toCard().key, count, now, now, null))
      }
    }

    assertThat(repository.addBoosterPack(id, "pack")).isTrue()
    assertFailure { repository.addBoosterPack(id, "lorcana") }.isInstanceOf<IllegalArgumentException>()

    assertThat(repository.counts(id)).containsExactly("Switch" to 3, "Basic Fire Energy" to 5)
  }

  // Lists and copies

  @Test
  fun theListHasTheLastChangedDeckFirstWithItsCountAndImages() = deckTest { repository, _ ->
    val first = repository.import(Game.Pokemon, "First", legalDeck)
    pass(1.minutes)
    val second = repository.import(Game.Pokemon, "Second", emptyList())

    repository.observeDecks().test {
      assertThat(awaitItem().map { it.deck.name }).containsExactly("Second", "First")

      pass(1.minutes)
      repository.addCards(first, listOf(charmander.toCard().stack(1)), board = "sideboard")

      val decks = awaitItem()
      assertThat(decks.map { it.deck.id }).containsExactly(first, second)
      assertThat(decks.map(DeckSummary::cardCount)).containsExactly(61, 0)
      assertThat(decks.first().images).containsExactly("sv3-26-small", "sv1-194-small", "sve-2-small")
    }
  }

  @Test
  fun aDeckOfAnUnknownGameIsSkippedAndCannotBeChanged() = deckTest { repository, databases ->
    databases.insertUnknownGameRows()
    val before = databases.unknownGameRows()
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    assertThat(repository.observeDecks().first().map { it.deck.id }).containsExactly(id)

    val unknown = UNKNOWN_GAME_ID
    assertThat(repository.observeDeck(unknown).first()).isNull()
    assertThat(repository.observeContents(unknown).first()).isNull()
    assertThat(repository.edit(unknown) { it.copy(name = "Other") }).isFalse()
    assertThat(repository.addBoosterPack(id, unknown)).isFalse()
    assertThat(repository.duplicate(unknown)).isNull()
    assertThat(databases.unknownGameRows()).isEqualTo(before)
  }

  @Test
  fun aCopyIsADeckOfItsOwn() = deckTest { repository, _ ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    val copy = checkNotNull(repository.duplicate(id))
    repository.removeCard(copy, switch.toCard().key)

    assertThat(copy).isNotEqualTo(id)
    assertThat(repository.observeContents(id).first()?.cards).isEqualTo(mapOf("main" to legalDeck))
    assertThat(repository.counts(copy)).containsExactly("Charmander" to 4, "Basic Fire Energy" to 52)
    assertThat(repository.duplicate("unknown")).isNull()
  }

  @Test
  fun aDeletedDeckIsGoneAndCannotBeWrittenTo() = deckTest { repository, _ ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    repository.delete(id)

    assertThat(repository.observeDecks().first()).isEmpty()
    assertThat(repository.observeContents(id).first()).isNull()
    assertThat(repository.observeValidation(id).first()).isNull()
    assertThat(repository.addCards(id, legalDeck)).isFalse()
    assertThat(repository.removeCard(id, switch.toCard().key)).isFalse()
  }

  @Test
  fun aWriteWhileTheDataIsBeingDeletedFailsAndIsNotRetried() = deckTest { repository, databases ->
    val id = repository.createDraft(Game.Pokemon)
    databases.userWriter.writeExclusively {
      assertFailure { repository.addCards(id, legalDeck) }.isInstanceOf<WriteRefusedException>()
      repository.clearDrafts()
    }
    runCurrent()

    assertThat(repository.observeDecks().first()).isEmpty()
    assertThat(repository.addCards(id, legalDeck)).isFalse()
  }
}
