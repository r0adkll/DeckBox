package app.deckbox.network.test

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogAccessState
import app.deckbox.core.games.Game
import app.deckbox.network.catalog.CatalogApi
import app.deckbox.network.catalog.CatalogSource
import app.deckbox.network.catalog.CatalogUnavailableException
import app.deckbox.network.catalog.DefaultCatalogConnection
import app.deckbox.network.catalog.GatedCatalogApi
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.direct.DailyCreditLimitReachedException
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class GatedCatalogApiTest {

  private val api = FakeCatalogApi()
  private val store = FakeScrydexCredentialStore()
  private val usage = FakeDirectModeUsage()
  private val saved = ScrydexKeyState.Saved("0000", KeyCheck.NotChecked, SecretStorageKind.MacKeychain)

  private val calls: List<suspend CatalogApi.() -> Result<Any>> = listOf(
    { getConfig() },
    { getExpansions(Game.Pokemon, "en") },
    { getExpansion(Game.Pokemon, "en", "sv3") },
    { getExpansionCards(Game.Pokemon, "en", "sv3", page = 1) },
    { getExpansionPrices(Game.Pokemon, "en", "sv3") },
    { getCard(Game.Pokemon, "en", "sv3-1") },
    { getCards(Game.Pokemon, "en", listOf("sv3-1")) },
    { searchCards(Game.Pokemon, "en", CardQuery()) },
    { getPrices(Game.Pokemon, "en", listOf("sv3-1")) },
  )

  @Test
  fun withoutACatalogNoCallMakesARequest() = runTest {
    store.setState(saved)

    assertThat(failures(CatalogSource.None)).containsExactly(CatalogUnavailableException::class)
  }

  @Test
  fun withoutAReadableKeyNoCallMakesARequest() = runTest {
    val storage = SecretStorageKind.MacKeychain
    val unreadable = listOf(true, false).map { ScrydexKeyState.Unreadable(storage, canRetry = it) }
    (unreadable + ScrydexKeyState.NoKey).forEach { state ->
      store.setState(state)

      assertThat(failures(CatalogSource.Direct), "$state").containsExactly(NoScrydexKeyException::class)
    }
  }

  @Test
  fun atTheDailyLimitNoCallMakesARequest() = runTest {
    store.setState(saved)
    usage.dailyCreditLimit = 10
    usage.spentToday = 10

    assertThat(failures(CatalogSource.Direct)).containsExactly(DailyCreditLimitReachedException::class)
  }

  @Test
  fun everyCallIsPassedOnWhileItIsAllowed() = runTest {
    store.setState(saved)

    // None has a handler, so each throws after it was recorded
    val answers = calls.map { call -> runCatching { gated(CatalogSource.Direct).call() } }

    assertThat(answers.count { it.exceptionOrNull() is IllegalStateException }).isEqualTo(calls.size)
    assertThat(api.calls).hasSize(calls.size)
    assertThat(api.calls.distinct()).hasSize(calls.size)
  }

  /** The backend, or the demo on a desktop that will use the user's own key. */
  @Test
  fun anOpenCatalogNeedsNeitherKeyNorCredits() {
    usage.spentToday = Int.MAX_VALUE

    assertThat(connection(CatalogSource.Open).access).isEqualTo(CatalogAccess.Allowed)
  }

  @Test
  fun accessFollowsTheKeyAndTheLimit() = runTest {
    usage.dailyCreditLimit = 10
    usage.spentToday = 10
    val seen = mutableListOf<CatalogAccessState>()
    val job = launch(UnconfinedTestDispatcher(testScheduler)) {
      connection(CatalogSource.Direct).observeAccess().toList(seen)
    }

    store.setState(saved)
    usage.dailyCreditLimit = 20
    store.setState(ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry = true))
    job.cancel()

    assertThat(seen.map { it.access }).containsExactly(
      CatalogAccess.NoKey,
      CatalogAccess.LimitReached,
      CatalogAccess.Allowed,
      CatalogAccess.NoKey,
    )
  }

  @Test
  fun aUserWhoSavesAKeyOrRaisesTheLimitEndsABlock() {
    usage.dailyCreditLimit = 10
    val connection = connection(CatalogSource.Direct)
    val userUnblocks = { connection.observeAccess().value.userUnblocks }

    store.setState(saved)
    assertThat(userUnblocks()).isEqualTo(1)

    usage.spentToday = 10
    usage.dailyCreditLimit = 20
    assertThat(userUnblocks()).isEqualTo(2)

    usage.spentToday = 20
    usage.dailyCreditLimit = null
    assertThat(userUnblocks()).isEqualTo(3)
  }

  /** The user may not be there, and each request would cost them a credit. */
  @Test
  fun aNewDayEndsABlockWithoutTheUser() {
    store.setState(saved)
    usage.dailyCreditLimit = 10
    val connection = connection(CatalogSource.Direct)

    usage.spentToday = 10
    usage.spentToday = 0
    // Not enough, so the block is still there when the day ends
    usage.spentToday = 15
    usage.dailyCreditLimit = 12
    usage.spentToday = 0

    assertThat(connection.observeAccess().value).isEqualTo(CatalogAccessState(CatalogAccess.Allowed, userUnblocks = 0))
  }

  /** The different failures of every call. */
  private suspend fun failures(source: CatalogSource) = calls
    .map { call -> checkNotNull(gated(source).call().exceptionOrNull())::class }
    .distinct()
    .also { assertThat(api.calls).isEmpty() }

  private fun gated(source: CatalogSource) = GatedCatalogApi(api, connection(source))

  private fun connection(source: CatalogSource) =
    DefaultCatalogConnection(source, store, usage, isInSettings = true, CoroutineScope(Dispatchers.Unconfined))
}
