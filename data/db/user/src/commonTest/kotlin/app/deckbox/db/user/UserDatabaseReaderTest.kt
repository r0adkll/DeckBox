package app.deckbox.db.user

import app.cash.sqldelight.Query
import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent

@OptIn(ExperimentalCoroutinesApi::class)
class UserDatabaseReaderTest : UserDatabaseTestCase() {

  @Test
  fun observingReadsAgainAfterAChangeAndSkipsAnEqualResult() = testUserDb { db ->
    val reader = UserDatabaseReader(db, asTestDispatcherProvider())

    reader.observeCard(Charizard.key).test {
      assertThat(awaitItem()).isNull()
      db.ensureSnapshot(Pikachu, T0)
      runCurrent()
      expectNoEvents()

      db.ensureSnapshot(Charizard, T0)
      assertThat(awaitItem()).isEqualTo(Charizard)
    }
  }

  @Test
  fun anObserverThatStopsListensNoMore() = testDriver { driver ->
    val counting = ListenerCountingDriver(driver)
    val reader = UserDatabaseReader(createUserDatabase(counting), asTestDispatcherProvider())

    reader.observe(
      queries = { listOf(deckQueries.selectAll(), favoriteQueries.selectAll()) },
      read = { deckQueries.selectAll().executeAsList() },
      transform = { it.size },
    ).test {
      awaitItem()
      assertThat(counting.listeners).isGreaterThan(0)
    }

    assertThat(counting.listeners).isEqualTo(0)
  }

  private class ListenerCountingDriver(private val driver: SqlDriver) : SqlDriver by driver {
    var listeners = 0

    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {
      listeners++
      driver.addListener(*queryKeys, listener = listener)
    }

    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {
      listeners--
      driver.removeListener(*queryKeys, listener = listener)
    }
  }
}
