package app.deckbox.features.cards.impl.user

import app.deckbox.backend.contract.CardDto
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.breakSnapshot
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.time.nowInstant
import app.deckbox.db.mapping.saveResultPage
import app.deckbox.db.mapping.toCard
import app.deckbox.db.mapping.toCatalogCards
import app.deckbox.db.user.UserDatabaseMaintenance
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.impl.catalog.OfflineException
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.cards.impl.catalog.answerBatches
import app.deckbox.features.cards.impl.catalog.card
import app.deckbox.features.cards.impl.catalog.key
import app.deckbox.features.cards.impl.catalog.page
import app.deckbox.features.cards.impl.catalog.pass
import app.deckbox.features.cards.impl.catalog.toResultRequest
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** Design 0001, section 5.2, over both real databases. */
@OptIn(ExperimentalCoroutinesApi::class)
class DatabaseUserCardRepositoryTest {

  private val api = FakeCatalogApi()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()

  // Refreshing

  @Test
  fun aFetchedCardReplacesTheSnapshotOfACardTheUserHas() = userCardsTest { fixture ->
    fixture.favorites.add(card(4).toCard())
    fixture.repository.keepCurrent()
    api.onGetCard = { Result.success(card(4).copy(artist = "Fresh")) }

    fixture.catalog.observeCard(key(4)).first()
    runCurrent()

    assertThat(fixture.repository.observeCard(key(4)).first()).isEqualTo(card(4).copy(artist = "Fresh").toCard())
  }

  @Test
  fun aBatchRefreshAndAListedPageReplaceSnapshotsToo() = userCardsTest { fixture ->
    fixture.favorites.add(card(1).copy(artist = "Old").toCard())
    fixture.favorites.add(card(2).copy(artist = "Old").toCard())
    fixture.repository.keepCurrent()
    api.answerBatches(time)

    fixture.catalog.refresh(listOf(key(1)), withPrices = false)
    runCurrent()
    assertThat(fixture.artist(1)).isEqualTo(card(1).artist)
    assertThat(fixture.artist(2)).isEqualTo("Old")

    val request = CardListing.OfExpansion(card(2).toCard().expansion.key).toResultRequest()
    fixture.databases.catalog.saveResultPage(request, page(1, 2..3, total = 2, next = null, at = now), now)
    runCurrent()
    assertThat(fixture.artist(2)).isEqualTo(card(2).artist)
  }

  @Test
  fun aFetchedCardTheUserDoesNotHaveIsNotKept() = userCardsTest { fixture ->
    fixture.repository.keepCurrent()
    api.answerBatches(time)

    fixture.catalog.refresh(listOf(key(4)), withPrices = false)
    runCurrent()

    assertThat(fixture.repository.observeCard(key(4)).first()).isNull()
  }

  @Test
  fun refreshingGoesOnAfterAWriteWasRefused() = userCardsTest { fixture ->
    fixture.favorites.add(card(1).copy(artist = "Old").toCard())
    fixture.repository.keepCurrent()
    runCurrent()
    api.answerBatches(time)

    fixture.databases.userWriter.writeExclusively {
      fixture.catalog.refresh(listOf(key(1)), withPrices = false)
      runCurrent()
    }
    assertThat(fixture.artist(1)).isEqualTo("Old")

    fixture.catalog.refresh(listOf(key(1)), withPrices = false)
    runCurrent()
    assertThat(fixture.artist(1)).isEqualTo(card(1).artist)
  }

  @Test
  fun nothingIsRefreshedAfterTheSessionEnds() = userCardsTest { fixture ->
    fixture.favorites.add(card(1).copy(artist = "Old").toCard())
    fixture.repository.keepCurrent()
    runCurrent()
    api.answerBatches(time)

    fixture.endSession()
    fixture.catalog.refresh(listOf(key(1)), withPrices = false)
    runCurrent()

    assertThat(fixture.artist(1)).isEqualTo("Old")
  }

  // Repair

  @Test
  fun anUnreadableSnapshotIsRepairedFromTheCatalogWithoutACall() = userCardsTest(CatalogMode.Direct) { fixture ->
    fixture.addBroken(card(4))
    fixture.databases.catalog.saveCards(listOf(card(4)).toCatalogCards(now))

    fixture.repository.keepCurrent()
    runCurrent()

    assertThat(fixture.repository.observeCard(key(4)).first()).isEqualTo(card(4).toCard())
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun backendModeFetchesTheOtherUnreadableSnapshotsTogetherAndOnce() = userCardsTest { fixture ->
    (1..3).forEach { fixture.addBroken(card(it)) }
    fixture.favorites.add(card(4).toCard())
    api.answerBatches(time)

    fixture.repository.keepCurrent()
    fixture.repository.keepCurrent()
    runCurrent()

    (1..3).forEach { assertThat(fixture.repository.observeCard(key(it)).first()).isEqualTo(card(it).toCard()) }
    assertThat(api.calls)
      .containsExactly(Call.GetCards(key(1).game, "en", listOf("base1-1", "base1-2", "base1-3")))
  }

  @Test
  fun directModeNeverFetchesToRepair_butAFetchTheUserCausesDoes() = userCardsTest(CatalogMode.Direct) { fixture ->
    fixture.addBroken(card(4))
    fixture.repository.keepCurrent()
    runCurrent()

    assertThat(api.calls).isEmpty()
    assertThat(fixture.repository.observeCard(key(4)).first()?.attributes).isEqualTo(CardAttributes.Unreadable)

    api.onGetCard = { Result.success(card(4)) }
    fixture.catalog.observeCard(key(4)).first()
    runCurrent()
    assertThat(fixture.repository.observeCard(key(4)).first()).isEqualTo(card(4).toCard())
  }

  @Test
  fun aFailedRepairLeavesTheSnapshotAndIsNotTriedAgain() = userCardsTest { fixture ->
    fixture.addBroken(card(4))
    api.onGetCards = { Result.failure(OfflineException()) }

    fixture.repository.keepCurrent()
    runCurrent()
    fixture.repository.keepCurrent()
    runCurrent()

    assertThat(api.calls.size).isEqualTo(1)
    val row = fixture.databases.user.userCardQueries.selectByKey(key(4)).executeAsOne()
    assertThat(row.snapshot).isEqualTo("not json")
  }

  // Clean-up

  @Test
  fun deletedRowsAreRemovedAtTheStartWithTheirSnapshots() = userCardsTest { fixture ->
    fixture.favorites.add(card(1).toCard())
    fixture.favorites.add(card(2).toCard())
    fixture.favorites.remove(key(1))
    assertThat(fixture.repository.observeCard(key(1)).first()).isNotEqualTo(null)

    fixture.repository.keepCurrent()
    runCurrent()
    assertThat(fixture.snapshots()).containsExactly(key(2))

    // At most once per app start
    fixture.favorites.remove(key(2))
    fixture.repository.keepCurrent()
    runCurrent()
    assertThat(fixture.snapshots()).containsExactly(key(2))
  }

  private class Fixture(
    val databases: TestDatabases,
    val catalog: StoreCatalogCardRepository,
    val favorites: DatabaseFavoriteRepository,
    val repository: DatabaseUserCardRepository,
    val endSession: () -> Unit,
  ) {
    suspend fun addBroken(card: CardDto) {
      favorites.add(card.toCard())
      databases.user.breakSnapshot(card.toCard().key)
    }

    suspend fun artist(number: Int): String? = repository.observeCard(key(number)).first()?.artist

    fun snapshots(): List<CardKey> = databases.user.userCardQueries.selectKeys().executeAsList()
  }

  private fun userCardsTest(
    mode: CatalogMode = CatalogMode.Backend,
    block: suspend TestScope.(Fixture) -> Unit,
  ) = testDatabases { databases ->
    val catalog = StoreCatalogCardRepository(api, databases.catalog, mode, time, backgroundScope)
    val session = backgroundScope + Job(backgroundScope.coroutineContext[Job])
    val repository = DatabaseUserCardRepository(
      reader = databases.userReader,
      writer = databases.userWriter,
      maintenance = UserDatabaseMaintenance(databases.userWriter),
      catalog = catalog,
      mode = mode,
      fatherTime = time,
      dispatcherProvider = databases.dispatchers,
      scope = session,
    )
    time.pass(1.minutes)
    block(
      Fixture(
        databases = databases,
        catalog = catalog,
        favorites = DatabaseFavoriteRepository(databases.userReader, databases.userWriter, time),
        repository = repository,
        endSession = { session.cancel() },
      ),
    )
  }
}
