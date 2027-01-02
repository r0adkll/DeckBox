package app.deckbox.expansions.catalog

import app.cash.turbine.test
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.common.test.db.testCatalog
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.db.catalog.CatalogDao
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.db.mapping.toExpansionRows
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class StoreCatalogExpansionRepositoryTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val base: ExpansionDto = CatalogFixtures.Expansions.value.first()
  private val renamed = base.copy(name = "Base Set")
  private val key = ExpansionKey("pokemon:en:base1")
  private val offline = OfflineException()

  // The list

  @Test
  fun aListThatIsNotStoredIsFetchedInBothModes() = repositoryTest { repository, _ ->
    api.onGetExpansions = { Result.success(CatalogFixtures.Expansions.value) }

    val stored = repository.observeExpansions(Game.Pokemon, "en").first()

    assertThat(stored.value.map { it.key.id }).containsExactly("sv3", "base1")
    assertThat(stored.freshness.fetchedAt).isEqualTo(time.nowInstant())
    assertThat(stored.freshness.isStale(time.nowInstant() + 23.hours)).isFalse()
    assertThat(stored.freshness.isStale(time.nowInstant() + 24.hours)).isTrue()
    assertThat(api.calls).containsExactly(Call.GetExpansions(Game.Pokemon, "en"))
  }

  @Test
  fun theStoredListIsReadWithoutACallInBothModes() = CatalogMode.entries.forEach { mode ->
    repositoryTest(mode) { repository, dao ->
      assertThat(repository.observeStoredExpansions(Game.Pokemon, "en").first()).isNull()

      dao.saveList(base)
      pass(90.days)

      val stored = repository.observeStoredExpansions(Game.Pokemon, "en").first()
      assertThat(stored?.value?.map { it.key.id }).isEqualTo(listOf("base1"))
      runCurrent()
      assertThat(api.calls).isEmpty()
    }
  }

  @Test
  fun aFreshListMakesNoCall() = repositoryTest { repository, dao ->
    dao.saveList(base)
    pass(23.hours)

    repository.observeExpansions(Game.Pokemon, "en").test {
      assertThat(awaitItem().value.single().name).isEqualTo("Base")
      runCurrent()
      expectNoEvents()
    }

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun backendModeFetchesAStaleListBehindTheStoredOne() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    dao.saveList(base)
    pass(24.hours)
    api.onGetExpansions = { Result.success(listOf(renamed)) }

    repository.observeExpansions(Game.Pokemon, "en").test {
      assertThat(awaitItem().value.single().name).isEqualTo("Base")
      val refreshed = awaitItem()
      assertThat(refreshed.value.single().name).isEqualTo("Base Set")
      assertThat(refreshed.freshness.fetchedAt).isEqualTo(time.nowInstant())
    }

    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun directModeFetchesAStaleListOnlyWhenAsked() = repositoryTest(CatalogMode.Direct) { repository, dao ->
    dao.saveList(base)
    pass(365.days)
    api.onGetExpansions = { Result.success(listOf(renamed)) }

    repository.observeExpansions(Game.Pokemon, "en").test {
      val stale = awaitItem()
      assertThat(stale.freshness.isStale(time.nowInstant())).isTrue()
      runCurrent()
      assertThat(api.calls).isEmpty()

      assertThat(repository.refreshExpansions(Game.Pokemon, "en")).isEqualTo(Result.success(Unit))
      assertThat(awaitItem().value.single().name).isEqualTo("Base Set")
      assertThat(api.calls.size).isEqualTo(1)
    }
  }

  @Test
  fun anEmptyListIsStoredLikeAnyOther() = repositoryTest { repository, _ ->
    api.onGetExpansions = { Result.success(emptyList()) }

    assertThat(repository.observeExpansions(Game.Gundam, "en").first().value).isEmpty()
    assertThat(repository.observeExpansions(Game.Gundam, "en").first().value).isEmpty()

    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun expansionsKnownOnlyFromCardsAreNotAStoredList() = repositoryTest { repository, dao ->
    dao.saveCards(cards.toCatalogCards(time.nowInstant()))
    api.onGetExpansions = { Result.success(listOf(base)) }

    assertThat(repository.observeExpansions(Game.Pokemon, "en").first().value.single().logo).isEqualTo("https://logo")
  }

  @Test
  fun languagesAreFetchedAndStoredApart() = repositoryTest { repository, dao ->
    dao.saveList(base)
    api.onGetExpansions = { Result.success(listOf(CatalogFixtures.Expansion.value)) }

    assertThat(repository.observeExpansions(Game.Pokemon, "ja").first().value.single().key.value)
      .isEqualTo("pokemon:ja:sv3_ja")

    assertThat(api.calls).containsExactly(Call.GetExpansions(Game.Pokemon, "ja"))
  }

  // Failures

  @Test
  fun aFailureWithNothingStoredIsTheRequestsOwn() = repositoryTest { repository, _ ->
    api.onGetExpansions = { Result.failure(offline) }

    assertFailure { repository.observeExpansions(Game.Pokemon, "en").first() }.isInstanceOf<OfflineException>()
    assertThat(repository.refreshExpansions(Game.Pokemon, "en").exceptionOrNull()).isSameInstanceAs(offline)
  }

  @Test
  fun aFailedFetchLeavesTheStoredListAndIsSilentBehindIt() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    dao.saveList(base)
    val before = dao.observeExpansions(Game.Pokemon, "en").first()
    pass(25.hours)
    api.onGetExpansions = { Result.failure(offline) }

    repository.observeExpansions(Game.Pokemon, "en").test {
      assertThat(awaitItem().value.single().name).isEqualTo("Base")
      runCurrent()
      expectNoEvents()
      assertThat(repository.refreshExpansions(Game.Pokemon, "en").exceptionOrNull()).isSameInstanceAs(offline)
      expectNoEvents()
    }

    assertThat(api.calls.size).isEqualTo(2)
    assertThat(dao.observeExpansions(Game.Pokemon, "en").first()).isEqualTo(before)
  }

  @Test
  fun screensThatOpenTheListTogetherShareOneCall() = repositoryTest { repository, _ ->
    val answer = CompletableDeferred<Unit>()
    api.onGetExpansions = {
      answer.await()
      Result.success(listOf(base))
    }

    val first = async { repository.observeExpansions(Game.Pokemon, "en").first() }
    val second = async { repository.observeExpansions(Game.Pokemon, "en").first() }
    runCurrent()
    answer.complete(Unit)

    assertThat(first.await()).isEqualTo(second.await())
    assertThat(api.calls.size).isEqualTo(1)
  }

  // One expansion

  @Test
  fun anExpansionInTheStoredListMakesNoCall() = repositoryTest { repository, dao ->
    dao.saveList(base)

    assertThat(repository.observeExpansion(key).first().value.name).isEqualTo("Base")

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun anExpansionKnownOnlyFromACardIsFetched() = repositoryTest { repository, dao ->
    dao.saveCards(cards.toCatalogCards(time.nowInstant()))
    api.onGetExpansion = { Result.success(base) }

    assertThat(repository.observeExpansion(key).first().value.total).isEqualTo(102)
    assertThat(repository.observeExpansion(key).first().value.total).isEqualTo(102)

    assertThat(api.calls).containsExactly(Call.GetExpansion(Game.Pokemon, "en", "base1"))
  }

  @Test
  fun backendModeFetchesAStaleExpansionBehindTheStoredOne() = repositoryTest(CatalogMode.Backend) { repository, dao ->
    dao.saveList(base)
    pass(24.hours)
    api.onGetExpansion = { Result.success(renamed) }

    repository.observeExpansion(key).test {
      assertThat(awaitItem().value.name).isEqualTo("Base")
      assertThat(awaitItem().value.name).isEqualTo("Base Set")
    }

    assertThat(api.calls.size).isEqualTo(1)
  }

  @Test
  fun directModeNeverFetchesAStaleExpansion() = repositoryTest(CatalogMode.Direct) { repository, dao ->
    dao.saveList(base)
    pass(365.days)

    repository.observeExpansion(key).test {
      assertThat(awaitItem().freshness.isStale(time.nowInstant())).isTrue()
      runCurrent()
      expectNoEvents()
    }

    assertThat(api.calls).isEmpty()
  }

  @Test
  fun aResponseForAnotherExpansionIsAFailure() = repositoryTest { repository, _ ->
    api.onGetExpansion = { Result.success(CatalogFixtures.Expansion.value) }

    assertFailure { repository.observeExpansion(key).first() }
  }

  @Test
  fun aRefreshIsSentAlsoAfterAFailureThatWasPaidFor() = repositoryTest(CatalogMode.Direct) { repository, _ ->
    api.remembersFailures = true
    api.onGetExpansions = { Result.failure(offline) }
    repeat(2) { assertFailure { repository.observeExpansions(Game.Pokemon, "en").first() } }
    assertThat(api.calls.size).isEqualTo(1)

    api.onGetExpansions = { Result.success(listOf(base)) }
    assertThat(repository.refreshExpansions(Game.Pokemon, "en").isSuccess).isTrue()

    assertThat(api.calls.size).isEqualTo(2)
    assertThat(repository.observeExpansions(Game.Pokemon, "en").first().value.size).isEqualTo(1)
  }

  private val cards: List<CardDto> = CatalogFixtures.CardsPage.value.items

  private suspend fun CatalogDao.saveList(expansion: ExpansionDto) {
    val now = time.nowInstant()
    saveExpansions(Game.Pokemon, "en", listOf(expansion).toExpansionRows(now), now)
  }

  private fun pass(duration: Duration) {
    time.now = (time.nowInstant() + duration).toLocalDateTime(TimeZone.UTC)
  }

  /** Runs [block] once for each of [modes], with a new database. */
  private fun repositoryTest(
    vararg modes: CatalogMode = CatalogMode.entries.toTypedArray(),
    block: suspend TestScope.(CatalogExpansionRepository, CatalogDao) -> Unit,
  ) = modes.forEach { mode ->
    api.calls.clear()
    time.now = LocalDateTime(2026, 12, 1, 0, 0)
    testCatalog { dao -> block(StoreCatalogExpansionRepository(api, dao, mode, time, backgroundScope), dao) }
  }
}

private class OfflineException : Exception("offline")
