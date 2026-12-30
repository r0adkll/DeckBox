package app.deckbox.expansions.db

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.db.mapping.toEntity
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SqlDelightExpansionsDaoTest {

  /** A card's embedded expansion can lack legalities, and can reach the database before the expansions list. */
  @Test
  fun insertFillsInLegalitiesMissingFromAnExpansionSavedByACard() = testDb { db ->
    val dao = SqlDelightExpansionsDao(db, asTestDispatcherProvider())
    val complete = testExpansion("me6").copy(legalities = Legalities(standard = Legality.LEGAL))
    db.expansionQueries.insert(complete.copy(legalities = null).toEntity())

    dao.insertExpansions(listOf(complete))

    assertThat(dao.getExpansions().single().legalities).isEqualTo(complete.legalities)
  }

  @Test
  fun insertKeepsLegalitiesThatAreAlreadySaved() = testDb { db ->
    val dao = SqlDelightExpansionsDao(db, asTestDispatcherProvider())
    val saved = testExpansion("me6").copy(legalities = Legalities(standard = Legality.LEGAL))
    dao.insertExpansions(listOf(saved))

    dao.insertExpansions(listOf(saved.copy(legalities = Legalities(unlimited = Legality.LEGAL))))

    assertThat(dao.getExpansions().single().legalities).isEqualTo(saved.legalities)
  }
}
