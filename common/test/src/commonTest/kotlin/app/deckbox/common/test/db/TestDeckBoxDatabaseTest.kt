package app.deckbox.common.test.db

import assertk.assertThat
import assertk.assertions.isEmpty
import kotlin.test.Test

class TestDeckBoxDatabaseTest {

  @Test
  fun testDbOpensTheSchema() = testDb { db ->
    assertThat(db.expansionQueries.getAll().executeAsList()).isEmpty()
  }
}
