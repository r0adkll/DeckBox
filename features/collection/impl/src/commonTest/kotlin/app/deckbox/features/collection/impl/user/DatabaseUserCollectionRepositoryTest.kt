package app.deckbox.features.collection.impl.user

import app.cash.turbine.test
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.breakSnapshot
import app.deckbox.common.test.db.insertUnknownGameRows
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.db.unknownGameRows
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.time.nowInstant
import app.deckbox.db.user.WriteRefusedException
import app.deckbox.db.user.refreshSnapshot
import app.deckbox.features.collection.api.user.CollectedCount
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime

/** Design 0001, section 5.3. */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseUserCollectionRepositoryTest {

  private val time = FakeFatherTime()
  private val charizard = testPokemonCard("base1-4", variants = listOf("unlimited", "firstEdition"))

  @Test
  fun quickAddsOfAVariantAddUpInOneEntryPerVariant() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "firstEdition")
    repository.quickAdd(charizard, "unlimited", count = 2)
    repository.quickAdd(charizard, "unlimited")

    // In the card's own order
    assertThat(repository.held(charizard)).containsExactly("unlimited" to listOf(3), "firstEdition" to listOf(1))
  }

  @Test
  fun aQuickAddKeepsASnapshotAndARefusedOneKeepsNothing() = collectionTest { repository, databases ->
    repository.quickAdd(charizard, "unlimited")
    assertThat(databases.userReader.observeCard(charizard.key).first()).isEqualTo(charizard)

    val unreadable = testPokemonCard("base1-5").copy(attributes = CardAttributes.Unreadable)
    assertFailure { repository.quickAdd(unreadable, "normal") }.isInstanceOf<IllegalArgumentException>()
    assertFailure { repository.quickAdd(testPokemonCard("base1-6"), "normal", count = 0) }
      .isInstanceOf<IllegalArgumentException>()

    assertThat(databases.user.userCardQueries.selectKeys().executeAsList()).containsExactly(charizard.key)
    assertThat(repository.observeCounts().first()).isEqualTo(mapOf(charizard.key to 1))
  }

  @Test
  fun quickRemoveTakesOnlyPlainCopies() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "unlimited", count = 3)
    repository.refineToCondition(repository.entryId(charizard), count = 1, condition = "LP")

    assertThat(repository.quickRemove(charizard.key, "unlimited", count = 3)).isFalse()
    assertThat(repository.quickRemove(charizard.key, "firstEdition")).isFalse()
    assertThat(repository.quickRemove(charizard.key, "unlimited", count = 2)).isTrue()

    val left = repository.observeCard(charizard.key).first().single().entries.single()
    assertThat(left.identity.condition).isEqualTo("LP")
    assertThat(left.count).isEqualTo(1)
  }

  @Test
  fun addingAgainAfterRemovingTheLastCopyStartsFromTheAddedCount() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "unlimited", count = 4)
    repository.quickRemove(charizard.key, "unlimited", count = 4)
    assertThat(repository.held(charizard)).isEmpty()

    repository.quickAdd(charizard, "unlimited")

    assertThat(repository.held(charizard)).containsExactly("unlimited" to listOf(1))
  }

  @Test
  fun anEntryAddedAgainComesLastWithinItsVariant() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "unlimited", count = 2)
    time.now = LocalDateTime(2024, 1, 2, 0, 0)
    repository.refineToCondition(repository.entryId(charizard), count = 1, condition = "LP")
    repository.quickRemove(charizard.key, "unlimited")

    time.now = LocalDateTime(2024, 1, 3, 0, 0)
    repository.quickAdd(charizard, "unlimited")

    val entries = repository.observeCard(charizard.key).first().single().entries
    assertThat(entries.map { it.identity.condition }).containsExactly("LP", null)
  }

  @Test
  fun entriesOfAnUnknownGameAreSkippedAndKept() = collectionTest { repository, databases ->
    databases.insertUnknownGameRows()
    val before = databases.unknownGameRows()
    repository.quickAdd(charizard, "unlimited", count = 3)

    assertThat(repository.observeCounts().first()).isEqualTo(mapOf(charizard.key to 3))
    assertThat(repository.observeExpansionCounts().first())
      .isEqualTo(mapOf(charizard.expansion.key to CollectedCount(cards = 1, copies = 3)))
    assertThat(repository.remove("future-1")).isFalse()
    assertThat(repository.refineToCondition("future-1", count = 1, condition = "LP")).isFalse()
    assertThat(databases.unknownGameRows()).isEqualTo(before)
  }

  @Test
  fun partOfACountIsRefinedToAConditionOrToACompanyAndGrade() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "unlimited", count = 5)
    val plain = repository.entryId(charizard)

    assertThat(repository.refineToCondition(plain, count = 2, condition = "LP")).isTrue()
    assertThat(repository.refineToGrade(plain, count = 1, company = "PSA", grade = "10")).isTrue()
    assertThat(repository.refineToCondition(plain, count = 3, condition = "NM")).isFalse()
    assertThat(repository.refineToGrade("unknown", count = 1, company = "PSA", grade = "10")).isFalse()

    val variant = repository.observeCard(charizard.key).first().single()
    assertThat(variant.count).isEqualTo(5)
    val counts = variant.entries.associate {
      listOf(it.identity.condition, it.identity.gradeCompany, it.identity.grade) to it.count
    }
    assertThat(counts).isEqualTo(
      mapOf(listOf(null, null, null) to 2, listOf("LP", null, null) to 2, listOf(null, "PSA", "10") to 1),
    )
  }

  @Test
  fun copiesOfOneEntryAreRemovedByItsId() = collectionTest { repository, _ ->
    repository.quickAdd(charizard, "unlimited", count = 2)
    val id = repository.entryId(charizard)

    assertThat(repository.remove(id, count = 3)).isFalse()
    assertThat(repository.remove("unknown")).isFalse()
    assertFailure { repository.remove(id, count = 0) }.isInstanceOf<IllegalArgumentException>()
    assertThat(repository.remove(id)).isTrue()

    assertThat(repository.held(charizard)).containsExactly("unlimited" to listOf(1))
  }

  @Test
  fun anEntryWhoseVariantIsGoneIsKeptAsUnrecognized() = collectionTest { repository, databases ->
    repository.quickAdd(charizard, "firstEdition", count = 2)
    repository.quickAdd(charizard, "unlimited")

    repository.observeCard(charizard.key).test {
      assertThat(awaitItem().map { it.isRecognized }).containsExactly(true, true)

      val renamed = testPokemonCard("base1-4", variants = listOf("unlimited", "firstEditionHolofoil"))
      databases.userWriter.write { refreshSnapshot(renamed, time.nowInstant()) }

      val variants = awaitItem()
      assertThat(variants.map(CollectedVariant::name)).containsExactly("unlimited", "firstEdition")
      assertThat(variants.map(CollectedVariant::isRecognized)).containsExactly(true, false)
      assertThat(variants.map(CollectedVariant::count)).containsExactly(1, 2)
    }
  }

  @Test
  fun anUnreadableSnapshotKeepsItsEntriesAsUnrecognized() = collectionTest { repository, databases ->
    repository.quickAdd(charizard, "unlimited", count = 2)
    databases.user.breakSnapshot(charizard.key)

    val variant = repository.observeCard(charizard.key).first().single()

    assertThat(variant.isRecognized).isFalse()
    assertThat(variant.count).isEqualTo(2)
  }

  @Test
  fun countsPerCardAndPerExpansionFollowTheEntries() = collectionTest { repository, _ ->
    val jungle = testPokemonCard("base2-1")
    repository.quickAdd(charizard, "unlimited", count = 2)
    repository.quickAdd(charizard, "firstEdition")
    repository.quickAdd(testPokemonCard("base1-5"), "normal")
    repository.quickAdd(jungle, "normal")

    assertThat(repository.observeCounts().first().getValue(charizard.key)).isEqualTo(3)
    assertThat(repository.observeExpansionCounts().first()).isEqualTo(
      mapOf(
        charizard.expansion.key to CollectedCount(cards = 2, copies = 4),
        jungle.expansion.key to CollectedCount(cards = 1, copies = 1),
      ),
    )

    repository.quickRemove(jungle.key, "normal")
    assertThat(repository.observeExpansionCounts().first()[jungle.expansion.key]).isNull()
    assertThat(repository.observeCounts().first()[jungle.key]).isNull()
  }

  @Test
  fun aWriteWhileTheDataIsBeingDeletedFailsAndIsNotRetried() = collectionTest { repository, databases ->
    databases.userWriter.writeExclusively {
      assertFailure { repository.quickAdd(charizard, "unlimited") }.isInstanceOf<WriteRefusedException>()
    }
    runCurrent()

    assertThat(repository.held(charizard)).isEmpty()
  }

  private suspend fun UserCollectionRepository.held(card: Card): List<Pair<String, List<Int>>> =
    observeCard(card.key).first().map { variant -> variant.name to variant.entries.map { it.count } }

  private suspend fun UserCollectionRepository.entryId(card: Card): String =
    observeCard(card.key).first().single().entries.single().id

  private fun collectionTest(
    block: suspend TestScope.(UserCollectionRepository, TestDatabases) -> Unit,
  ) = testDatabases { databases ->
    block(DatabaseUserCollectionRepository(databases.userReader, databases.userWriter, time), databases)
  }
}
