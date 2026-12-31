package app.deckbox.db.user

import app.deckbox.core.cards.CollectionEntry.Identity
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

/** Design 0001, section 5.3. */
class CollectionEntriesTest : UserDatabaseTestCase() {

  private val holofoil = Identity(Charizard.key, "holofoil")
  private val normal = Identity(Charizard.key, "normal")

  @Test
  fun quickAddsIncrementOneUnrefinedEntry() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 1, T0)
    db.addToCollection(holofoil, 2, T1)

    assertThat(db.contents()).containsExactly(holofoil to 3)
  }

  @Test
  fun refiningMovesPartOfTheCountToAConditionAndToAGrade() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 4, T0)
    val id = db.entryId(holofoil)

    assertThat(db.refineCollectionEntry(id, 1, T1, condition = "LP")).isTrue()
    assertThat(db.refineCollectionEntry(id, 2, T1, gradeCompany = "PSA", grade = "10")).isTrue()

    assertThat(db.contents()).containsExactly(
      holofoil to 1,
      holofoil.copy(condition = "LP") to 1,
      holofoil.copy(gradeCompany = "PSA", grade = "10") to 2,
    )
  }

  @Test
  fun refiningTheWholeCountDeletesTheEntry_andAQuickAddRevivesIt() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 2, T0)
    val id = db.entryId(holofoil)

    db.refineCollectionEntry(id, 2, T1, condition = "NM")
    assertThat(db.contents()).containsExactly(holofoil.copy(condition = "NM") to 2)

    db.addToCollection(holofoil, 1, T2)
    assertThat(db.entryId(holofoil)).isEqualTo(id)
    assertThat(db.contents()).containsExactly(holofoil to 1, holofoil.copy(condition = "NM") to 2)
  }

  @Test
  fun refiningAnEntryToItselfKeepsItsCount() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 2, T0)

    db.refineCollectionEntry(db.entryId(holofoil), 2, T1)

    assertThat(db.contents()).containsExactly(holofoil to 2)
  }

  @Test
  fun refiningMoreThanThereAreChangesNothing() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 1, T0)

    assertThat(db.refineCollectionEntry(db.entryId(holofoil), 2, T1, condition = "NM")).isFalse()
    assertThat(db.refineCollectionEntry("missing", 1, T1, condition = "NM")).isFalse()

    assertThat(db.contents()).containsExactly(holofoil to 1)
  }

  @Test
  fun anInvalidRefinementChangesNothing() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.addToCollection(holofoil, 1, T0)
    val id = db.entryId(holofoil)

    assertFailure { db.refineCollectionEntry(id, 1, T1, condition = "NM", gradeCompany = "PSA", grade = "10") }
    assertFailure { db.refineCollectionEntry(id, 1, T1, grade = "10") }

    assertThat(db.contents()).containsExactly(holofoil to 1)
  }

  @Test
  fun countsAreSumsOverTheEntries() = testUserDb { db ->
    db.ensureSnapshot(Charizard, T0)
    db.ensureSnapshot(Pikachu, T0)
    db.addToCollection(holofoil, 2, T0)
    db.addToCollection(holofoil.copy(condition = "NM"), 3, T0)
    db.addToCollection(normal, 1, T0)
    db.addToCollection(Identity(Pikachu.key, "normal"), 9, T0)
    db.addToCollection(normal.copy(condition = "HP"), 5, T0)
    db.collectionEntryQueries.softDelete(now = T1, id = db.entryId(normal.copy(condition = "HP")))

    assertThat(db.collectionEntryQueries.countsByVariant(Charizard.key).executeAsList())
      .containsExactly(CountsByVariant("holofoil", 5), CountsByVariant("normal", 1))
    assertThat(db.collectionEntryQueries.countByCard(Charizard.key).executeAsOne()).isEqualTo(6)
  }

  private fun UserDatabase.contents(): List<Pair<Identity, Int>> =
    collectionEntryQueries.selectAll().executeAsList()
      .map { Identity(it.card_key, it.variant, it.condition, it.grade_company, it.grade) to it.count }
      .sortedBy { (identity) -> listOf(identity.condition, identity.grade).joinToString() { it.orEmpty() } }
      .sortedBy { (identity) -> identity.grade != null }

  private fun UserDatabase.entryId(identity: Identity): String =
    collectionEntryQueries.selectByCard(identity.cardKey).executeAsList()
      .single { Identity(it.card_key, it.variant, it.condition, it.grade_company, it.grade) == identity }
      .id
}
