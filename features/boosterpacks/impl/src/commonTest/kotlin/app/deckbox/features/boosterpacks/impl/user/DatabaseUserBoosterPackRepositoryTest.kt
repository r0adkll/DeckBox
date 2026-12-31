package app.deckbox.features.boosterpacks.impl.user

import app.cash.turbine.test
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.UNKNOWN_GAME_ID
import app.deckbox.common.test.db.insertUnknownGameRows
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.db.unknownGameRows
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.WriteRefusedException
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseUserBoosterPackRepositoryTest {

  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()
  private val catalog = FakeCatalogCardRepository()
  private val charizard = testPokemonCard("base1-4", "Charizard")
  private val pikachu = testPokemonCard("base1-58", "Pikachu")

  @Test
  fun aDraftIsShownButNotStoredUntilItChanges() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    repository.observeBoosterPack(id).test {
      assertThat(awaitItem()?.name).isNull()
      assertThat(repository.observeBoosterPacks().first()).isEmpty()

      assertThat(repository.rename(id, "Starters")).isTrue()

      assertThat(awaitItem()?.name).isEqualTo("Starters")
      runCurrent()
      expectNoEvents()
    }
    assertThat(repository.observeBoosterPacks().first().single().boosterPack.id).isEqualTo(id)
  }

  @Test
  fun clearedDraftsAreGone() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    repository.clearDrafts()

    assertThat(repository.observeBoosterPack(id).first()).isNull()
    assertThat(repository.rename(id, "Starters")).isFalse()
  }

  @Test
  fun cardsAreAddedAndRemovedByCopies() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)

    repository.addCards(id, listOf(pikachu.stack(1), charizard.stack(2)))
    repository.addCards(id, listOf(pikachu.stack(3)))
    assertThat(repository.observeCards(id).first()).containsExactly(pikachu.stack(4), charizard.stack(2))

    repository.removeCopies(id, pikachu.key)
    repository.removeCopies(id, charizard.key, count = 9)
    assertThat(repository.observeCards(id).first()).containsExactly(pikachu.stack(3))

    repository.addCards(id, listOf(charizard.stack(1)))
    assertThat(repository.observeCards(id).first()).containsExactly(pikachu.stack(3), charizard.stack(1))
  }

  @Test
  fun aCardAddedAgainComesLast_alsoTogetherWithANewOne() = packTest { repository, _ ->
    val mew = testPokemonCard("base1-151", "Mew")
    val id = repository.createDraft(Game.Pokemon)
    repository.addCards(id, listOf(pikachu.stack(1), charizard.stack(1)))

    repository.removeCopies(id, pikachu.key)
    repository.addCards(id, listOf(pikachu.stack(1)))
    assertThat(repository.observeCards(id).first()).containsExactly(charizard.stack(1), pikachu.stack(1))

    repository.removeCopies(id, charizard.key)
    repository.addCards(id, listOf(mew.stack(1), charizard.stack(1)))
    assertThat(repository.observeCards(id).first())
      .containsExactly(pikachu.stack(1), mew.stack(1), charizard.stack(1))
  }

  @Test
  fun aChangeThatChangesNothingStoresNothing() = packTest { repository, _ ->
    val draft = repository.createDraft(Game.Pokemon)
    val stored = repository.createDraft(Game.Pokemon)
    repository.rename(stored, "Starters")
    val before = repository.observeBoosterPack(stored).first()
    time.now = LocalDateTime(2024, 1, 2, 0, 0)

    assertThat(repository.rename(stored, "Starters")).isFalse()
    listOf(draft, stored).forEach { id ->
      assertThat(repository.addCards(id, emptyList())).isFalse()
      assertThat(repository.removeCopies(id, pikachu.key)).isFalse()
    }

    assertThat(repository.observeBoosterPacks().first().map { it.boosterPack }).containsExactly(before)
    assertThat(repository.observeBoosterPack(draft).first()).isNotNull()
  }

  @Test
  fun cardsAreAddedTogetherOrNotAtAll() = packTest { repository, databases ->
    val id = repository.createDraft(Game.Pokemon)
    val unreadable = charizard.copy(attributes = CardAttributes.Unreadable)

    assertFailure { repository.addCards(id, listOf(pikachu.stack(1), unreadable.stack(1))) }
      .isInstanceOf<IllegalArgumentException>()
    assertFailure { repository.addCards(id, listOf(pikachu.stack(0))) }.isInstanceOf<IllegalArgumentException>()
    assertFailure { repository.removeCopies(id, pikachu.key, count = 0) }.isInstanceOf<IllegalArgumentException>()

    assertThat(databases.user.userCardQueries.selectKeys().executeAsList()).isEmpty()
    assertThat(repository.observeBoosterPacks().first()).isEmpty()
    assertThat(repository.observeBoosterPack(id).first()).isNotNull()
  }

  @Test
  fun aCopyIsAPackOfItsOwnAndTheListShowsCountsAndImages() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    repository.rename(id, "Starters")
    repository.addCards(id, listOf(pikachu.stack(3), charizard.stack(1)))
    time.now = LocalDateTime(2024, 1, 2, 0, 0)

    val copy = checkNotNull(repository.duplicate(id))
    repository.removeCopies(copy, pikachu.key, count = 3)

    val packs = repository.observeBoosterPacks().first()
    assertThat(packs.map { it.boosterPack.id }).containsExactly(copy, id)
    assertThat(packs.map { it.boosterPack.name }).containsExactly("Starters", "Starters")
    assertThat(packs.map { it.cardCount }).containsExactly(1, 4)
    assertThat(packs.last().images).containsExactly("base1-58-s", "base1-4-s")
    assertThat(repository.duplicate("unknown")).isNull()
  }

  @Test
  fun aPackOfAnUnknownGameIsSkippedAndCannotBeChanged() = packTest { repository, databases ->
    databases.insertUnknownGameRows()
    val before = databases.unknownGameRows()
    val id = repository.createDraft(Game.Pokemon)
    repository.addCards(id, listOf(pikachu.stack(1)))

    assertThat(repository.observeBoosterPacks().first().map { it.boosterPack.id }).containsExactly(id)

    val unknown = UNKNOWN_GAME_ID
    assertThat(repository.observeBoosterPack(unknown).first()).isNull()
    assertThat(repository.observeCards(unknown).first()).isEmpty()
    assertThat(repository.rename(unknown, "Other")).isFalse()
    assertThat(repository.duplicate(unknown)).isNull()
    assertThat(databases.unknownGameRows()).isEqualTo(before)
  }

  @Test
  fun aDeletedPackIsGoneAndCannotBeWrittenTo() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    repository.addCards(id, listOf(pikachu.stack(1)))

    repository.delete(id)

    assertThat(repository.observeBoosterPacks().first()).isEmpty()
    assertThat(repository.observeBoosterPack(id).first()).isNull()
    assertThat(repository.observeCards(id).first()).isEmpty()
    assertThat(repository.addCards(id, listOf(pikachu.stack(1)))).isFalse()
  }

  @Test
  fun aWriteWhileTheDataIsBeingDeletedFailsAndIsNotRetried() = packTest { repository, databases ->
    val id = repository.createDraft(Game.Pokemon)
    databases.userWriter.writeExclusively {
      assertFailure { repository.rename(id, "Starters") }.isInstanceOf<WriteRefusedException>()
    }
    runCurrent()

    assertThat(repository.observeBoosterPacks().first()).isEmpty()
  }

  @Test
  fun theValueIsAtTheStoredPricesAndMakesNoRequest() = packTest { repository, _ ->
    val id = repository.createDraft(Game.Pokemon)
    repository.addCards(id, listOf(pikachu.stack(3), charizard.stack(1)))
    val prices = listOf(Price.Raw("NM", market = 2.5, low = null, currency = "USD"))
    val priced = pikachu.copy(
      variants = pikachu.variants.map { it.copy(rawPrices = prices, pricesFetchedAt = now) },
    )
    catalog.storedCards.value = listOf(StoredCard(priced, Freshness(now, 1.hours), Freshness(now, 1.hours)))

    val value = repository.observeValue(id).first()

    assertThat(value.subtotals).containsExactly(Subtotal(Money(750, "USD"), cards = 3))
    assertThat(value.notLoadedCards).isEqualTo(1)
    assertThat(catalog.refreshes).isEmpty()
    assertThat(catalog.observedCards).isEmpty()
  }

  private fun packTest(
    block: suspend TestScope.(UserBoosterPackRepository, TestDatabases) -> Unit,
  ) = testDatabases { databases ->
    block(
      DatabaseUserBoosterPackRepository(databases.userReader, databases.userWriter, catalog, time),
      databases,
    )
  }
}
