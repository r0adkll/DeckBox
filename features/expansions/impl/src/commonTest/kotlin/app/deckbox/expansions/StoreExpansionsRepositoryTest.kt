package app.deckbox.expansions

import app.cash.turbine.test
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.common.test.db.testDb
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.expansions.db.SqlDelightExpansionsDao
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasMessage
import kotlin.test.Test

class StoreExpansionsRepositoryTest {

  @Test
  fun observingFailsWhenNothingIsSavedAndTheFetchFails() = testDb { db ->
    val repository = StoreExpansionsRepository(
      expansionsDao = SqlDelightExpansionsDao(db, asTestDispatcherProvider()),
      api = FailingPokemonTcgApi(),
    )

    repository.observeExpansions().test {
      assertThat(awaitError()).hasMessage("failed to load")
    }
  }

  @Test
  fun observingShowsSavedExpansionsWhenTheFetchFails() = testDb { db ->
    val dao = SqlDelightExpansionsDao(db, asTestDispatcherProvider())
    val expansion = testExpansion("base1")
    dao.insertExpansions(listOf(expansion))

    StoreExpansionsRepository(dao, FailingPokemonTcgApi()).observeExpansions().test {
      assertThat(awaitItem()).containsExactly(expansion)
      expectNoEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }
}
