package app.deckbox.features.cards.impl.user

import app.deckbox.backend.contract.CardDto
import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.breakSnapshot
import app.deckbox.common.test.db.insertUnknownGameRows
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.db.unknownGameRows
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
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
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
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestResult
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

  @Test
  fun moreSnapshotsThanOneBatchAreRepaired() = userCardsTest { fixture ->
    (1..250).forEach { fixture.addBroken(card(it)) }
    // The catalog has cards of every batch
    val stored = (1..250 step 5).toList()
    fixture.databases.catalog.saveCards(stored.map { card(it) }.toCatalogCards(now))
    api.answerBatches(time)

    fixture.repository.keepCurrent()
    runCurrent()

    assertThat(fixture.unreadable()).isEmpty()
    val requested = api.calls.map { (it as Call.GetCards).ids }
    assertThat(requested.map { it.size }).containsExactly(100, 100)
    assertThat(requested.flatten().toSet()).isEqualTo(((1..250) - stored.toSet()).map { "base1-$it" }.toSet())
  }

  @Test
  fun moreFetchedCardsThanOneBatchReplaceTheirSnapshots() = userCardsTest { fixture ->
    (1..150).forEach { fixture.favorites.add(card(it).copy(artist = "Old").toCard()) }
    fixture.repository.keepCurrent()
    runCurrent()

    fixture.databases.catalog.saveCards((1..150).map { card(it) }.toCatalogCards(now))
    runCurrent()

    assertThat((1..150).filter { fixture.artist(it) == "Old" }).isEmpty()
  }

  @Test
  fun aRepairThatFailsPartwayKeepsWhatItRepaired_andTheNextStartDoesTheRest() = userCardsTest { fixture ->
    (1..150).forEach { fixture.addBroken(card(it)) }
    api.answerBatches(time)
    val answer = api.onGetCards
    api.onGetCards = { if (api.calls.size == 1) answer(it) else Result.failure(OfflineException()) }

    fixture.repository.keepCurrent()
    runCurrent()
    val left = fixture.unreadable()
    assertThat(left.size).isEqualTo(50)

    api.calls.clear()
    api.onGetCards = answer
    fixture.restart().keepCurrent()
    runCurrent()

    assertThat(fixture.unreadable()).isEmpty()
    assertThat(api.calls).containsExactly(Call.GetCards(key(1).game, "en", left.map { it.id }))
  }

  @Test
  fun eachLanguageIsRepairedWithACallOfItsOwn() = userCardsTest { fixture ->
    // The same ids, so that a mix-up of the languages shows
    val cards = listOf("en", "ja").flatMap { language -> (1..2).map { card(it, language = language) } }
    cards.forEach { fixture.addBroken(it) }
    api.answerBatches(time)

    fixture.repository.keepCurrent()
    runCurrent()

    cards.forEach {
      assertThat(fixture.repository.observeCard(it.toCard().key).first()).isEqualTo(it.toCard())
    }
    assertThat(api.calls).containsExactlyInAnyOrder(
      Call.GetCards(key(1).game, "en", listOf("base1-1", "base1-2")),
      Call.GetCards(key(1).game, "ja", listOf("base1-1", "base1-2")),
    )
  }

  @Test
  fun aCardFetchedDuringTheRepairIsNotReplacedByTheOlderCopy(): TestResult {
    val repairMayGoOn = CompletableDeferred<Unit>()
    var reads = 0
    // The repair reads the catalog first, and is then held before it writes
    val holdFirstRead = { catalog: CatalogCardRepository ->
      object : CatalogCardRepository by catalog {
        override fun observeCards(keys: List<CardKey>) = catalog.observeCards(keys)
          .onEach { if (reads++ == 0) repairMayGoOn.await() }
      }
    }
    return userCardsTest(wrapCatalog = holdFirstRead) { fixture ->
      fixture.addBroken(card(4))
      fixture.databases.catalog.saveCards(listOf(card(4).copy(artist = "Older")).toCatalogCards(now))
      fixture.repository.keepCurrent()
      runCurrent()
      assertThat(reads).isEqualTo(1)

      fixture.databases.catalog.saveCards(listOf(card(4).copy(artist = "Newer")).toCatalogCards(now))
      runCurrent()
      repairMayGoOn.complete(Unit)
      runCurrent()

      assertThat(fixture.artist(4)).isEqualTo("Newer")
    }
  }

  @Test
  fun aSnapshotOfAnUnknownGameIsKeptAndDoesNotStopTheRepair() = userCardsTest { fixture ->
    fixture.databases.insertUnknownGameRows()
    val before = fixture.databases.unknownGameRows()
    (1..2).forEach { fixture.addBroken(card(it)) }
    fixture.databases.catalog.saveCards(listOf(card(1)).toCatalogCards(now))
    api.answerBatches(time)

    fixture.repository.keepCurrent()
    runCurrent()

    (1..2).forEach { assertThat(fixture.repository.observeCard(key(it)).first()).isEqualTo(card(it).toCard()) }
    assertThat(api.calls).containsExactly(Call.GetCards(key(2).game, "en", listOf("base1-2")))
    assertThat(fixture.databases.unknownGameRows()).isEqualTo(before)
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
    /** A repository of the next app start, over the same databases. */
    val restart: () -> DatabaseUserCardRepository,
  ) {
    suspend fun unreadable(): List<CardKey> =
      snapshots().filter { repository.observeCard(it).first()?.attributes == CardAttributes.Unreadable }

    suspend fun addBroken(card: CardDto) {
      favorites.add(card.toCard())
      databases.user.breakSnapshot(card.toCard().key)
    }

    suspend fun artist(number: Int): String? = repository.observeCard(key(number)).first()?.artist

    fun snapshots(): List<CardKey> = databases.user.userCardQueries.selectKeys().executeAsList()
  }

  private fun userCardsTest(
    mode: CatalogMode = CatalogMode.Backend,
    wrapCatalog: (CatalogCardRepository) -> CatalogCardRepository = { it },
    block: suspend TestScope.(Fixture) -> Unit,
  ) = testDatabases { databases ->
    val catalog = StoreCatalogCardRepository(api, databases.catalog, mode, time, backgroundScope)
    var session = backgroundScope + Job(backgroundScope.coroutineContext[Job])
    val newRepository = {
      DatabaseUserCardRepository(
        reader = databases.userReader,
        writer = databases.userWriter,
        maintenance = UserDatabaseMaintenance(databases.userWriter),
        catalog = wrapCatalog(catalog),
        mode = mode,
        fatherTime = time,
        dispatcherProvider = databases.dispatchers,
        scope = session,
      )
    }
    time.pass(1.minutes)
    block(
      Fixture(
        databases = databases,
        catalog = catalog,
        favorites = DatabaseFavoriteRepository(databases.userReader, databases.userWriter, time),
        repository = newRepository(),
        endSession = { session.cancel() },
        restart = {
          session.cancel()
          session = backgroundScope + Job(backgroundScope.coroutineContext[Job])
          newRepository()
        },
      ),
    )
  }
}
