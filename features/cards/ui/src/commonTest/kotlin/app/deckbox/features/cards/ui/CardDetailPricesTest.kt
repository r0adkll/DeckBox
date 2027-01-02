package app.deckbox.features.cards.ui

import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Price
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.core.time.nowInstant
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository.Refresh
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository.Invocation.QuickAdd
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.CatalogSource
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.ScrydexCredentials
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import app.deckbox.ui.pricing.PriceCardState
import app.deckbox.ui.pricing.RawRow
import app.deckbox.ui.pricing.RefreshOffer
import app.deckbox.ui.pricing.VariantOption
import app.deckbox.ui.pricing.VariantPrices
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

/** The price card of card detail: every state of design 0004, section 2, and who is asked for prices and when. */
@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailPricesTest {

  private val charizard = testPokemonCard("base1-4", "Charizard", variants = listOf("unlimited", "holofoil"))
  private val japanese = testPokemonCard("sv3_ja-66", "リザードンex", language = "ja")
  private val navigator = FakeNavigator(CardDetailScreen(charizard))
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()
  private val collection = FakeUserCollectionRepository()
  private val settings = FakeGameSettings()
  private val credentials = FakeScrydexCredentialStore()
  private val usage = FakeDirectModeUsage()
  private val time = FakeFatherTime()
  private val now get() = time.nowInstant()

  // region What is stored

  @Test
  fun showsTheStoredPricesOfTheFirstVariantWithANearMintPrice() {
    val card = charizard.priced(
      "unlimited" to listOf(raw("LP", 70.0)),
      "holofoil" to listOf(raw("NM", 915.43, low = 868.0), raw("LP", null, low = 650.0)),
      age = 2.hours,
    )

    testPrices(card) { prices ->
      assertThat(prices.variants).containsExactly(VariantOption("unlimited", true), VariantOption("holofoil", true))
      assertThat(prices.selectedVariant).isEqualTo("holofoil")
      assertThat(prices.refresh).isEqualTo(RefreshOffer.None)
      val shown = prices.loaded()
      assertThat(shown.checkedAt).isEqualTo(now - 2.hours)
      assertThat(shown.stale).isFalse()
      assertThat(shown.nearMint).isEqualTo(Money(91_543, "USD"))
      assertThat(shown.rows).containsExactly(
        RawRow("NM", Money(91_543, "USD"), Money(86_800, "USD")),
        RawRow("LP", null, Money(65_000, "USD")),
      )
      assertNoRequest()
    }
  }

  @Test
  fun selectsTheFirstVariantWhenNoneHasANearMintPrice() {
    val card = charizard.priced("unlimited" to listOf(raw("LP", 70.0)), "holofoil" to emptyList())

    testPrices(card) { prices ->
      assertThat(prices.selectedVariant).isEqualTo("unlimited")
      assertThat(prices.loaded().nearMint).isNull()
    }
  }

  @Test
  fun leavesOutFlaggedRowsAndRowsWithoutANumber() {
    val card = charizard.priced(
      "holofoil" to listOf(
        raw("NM", 900.0).copy(isSigned = true),
        raw("NM", 800.0).copy(isPerfect = true),
        raw("NM", 700.0).copy(isError = true),
        raw("NM", 10.0),
        raw("DM", null),
      ),
      "unlimited" to listOf(raw("DM", null)),
    )

    testPrices(card) { prices ->
      assertThat(prices.selectedVariant).isEqualTo("holofoil")
      assertThat(prices.loaded().nearMint).isEqualTo(Money(1_000, "USD"))
      assertThat(prices.loaded().rows).containsExactly(RawRow("NM", Money(1_000, "USD"), null))
      assertThat(prices.variants.first { it.name == "unlimited" }.hasPrices).isFalse()
    }
  }

  @Test
  fun saysThatACardHasNoPricesWhenTheyWereFetchedAndThereAreNone() {
    val card = charizard.priced("unlimited" to emptyList(), "holofoil" to emptyList())

    testPrices(card) { prices ->
      assertThat(prices.loaded().rows).isEmpty()
      assertThat(prices.variants.none { it.hasPrices }).isTrue()
      assertNoRequest()
    }
  }

  @Test
  fun aCardWithoutVariantsHasNoPricesAsOfItsOwnFetch() = testPrices(charizard.copy(variants = emptyList())) { prices ->
    assertThat(prices.variants).isEmpty()
    assertThat(prices.loaded().rows).isEmpty()
    assertThat(prices.loaded().checkedAt).isEqualTo(now)
  }

  @Test
  fun aPriceIsStaleAfterTwoDays() {
    listOf(48.hours to false, 49.hours to true).forEach { (age, isStale) ->
      testPrices(priced(age)) { prices -> assertThat(prices.loaded().stale).isEqualTo(isStale) }
    }
  }

  @Test
  fun selectingAVariantShowsItsPrices() = runTest {
    val card = charizard.priced("unlimited" to listOf(raw("NM", 5.0)), "holofoil" to emptyList())
    catalog.storedCards.value = listOf(card.stored())

    presenter().test {
      awaitSettledItem(this@runTest).eventSink(CardDetailUiEvent.SelectVariant("holofoil"))

      val prices = awaitSettledItem(this@runTest).prices
      assertThat(prices.selectedVariant).isEqualTo("holofoil")
      assertThat(prices.loaded().rows).isEmpty()
      assertThat(prices.variants.first().hasPrices).isTrue()
      cancelAndIgnoreRemainingEvents()
    }
    assertNoRequest()
  }

  /** Nothing about prices follows the languages that are switched on. */
  @Test
  fun aJapaneseCardShowsItsYenPricesWithJapaneseOff() {
    val card = japanese.priced("normal" to listOf(raw("NM", 12_800.0, currency = "JPY")))
    userCards.cards.value = listOf(japanese)
    settings.setLanguageEnabled(Game.Pokemon, "ja", true)
    settings.setLanguageEnabled(Game.Pokemon, "ja", false)

    CatalogMode.entries.forEach { mode ->
      testPrices(card, mode) { prices -> assertThat(prices.loaded().nearMint).isEqualTo(Money(12_800, "JPY")) }
    }
    assertNoRequest()
  }

  @Test
  fun aJapaneseCardShowsBothNearMintPricesWithItsOwnCurrencyFirst() {
    val yen = raw("NM", 50.0, low = 50.0, currency = "JPY")
    val dollars = raw("NM", 0.5, low = 0.4)
    val played = raw("LP", 0.3)

    listOf(listOf(yen, dollars, played), listOf(played, dollars, yen)).forEach { rows ->
      testPrices(japanese.priced("normal" to rows)) { prices ->
        assertThat(prices.loaded().nearMint).isEqualTo(Money(50, "JPY"))
        assertThat(prices.loaded().rows.filter { it.condition == "NM" }).containsExactly(
          RawRow("NM", Money(50, "JPY"), Money(50, "JPY")),
          RawRow("NM", Money(50, "USD"), Money(40, "USD")),
        )
        assertThat(prices.loaded().rows.filter { it.condition == "LP" })
          .containsExactly(RawRow("LP", Money(30, "USD"), null))
      }
    }
  }

  @Test
  fun anEnglishCardShowsDollarsFirst() {
    val rows = listOf(raw("NM", 50.0, currency = "JPY"), raw("NM", 0.5))

    testPrices(charizard.priced("unlimited" to rows, "holofoil" to emptyList())) { prices ->
      assertThat(prices.loaded().nearMint).isEqualTo(Money(50, "USD"))
      assertThat(prices.loaded().rows.map { it.market }).containsExactly(Money(50, "USD"), Money(50, "JPY"))
    }
  }

  /** The currency is chosen for the card, and then the variant. */
  @Test
  fun selectsTheFirstVariantWithAPriceInTheCurrencyOfTheCard() = runTest {
    val card = testPokemonCard("sv3_ja-66", "リザードンex", language = "ja", variants = listOf("normal", "holofoil"))
      .priced("normal" to listOf(raw("NM", 0.5)), "holofoil" to listOf(raw("NM", 900.0, currency = "JPY")))
    catalog.storedCards.value = listOf(card.stored())

    presenter(key = card).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.prices.selectedVariant).isEqualTo("holofoil")
      assertThat(state.prices.loaded().nearMint).isEqualTo(Money(900, "JPY"))

      // It has a near-mint price, so there is no dash above it
      state.eventSink(CardDetailUiEvent.SelectVariant("normal"))
      assertThat(awaitSettledItem(this@runTest).prices.loaded().nearMint).isEqualTo(Money(50, "USD"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aCardWithoutPricesCanBeAddedToTheCollection() = runTest {
    val card = charizard.priced("unlimited" to emptyList(), "holofoil" to emptyList())
    catalog.storedCards.value = listOf(card.stored())

    presenter().test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.collection.map { it.name to it.isOffered })
        .containsExactly("unlimited" to true, "holofoil" to true)

      state.eventSink(CardDetailUiEvent.IncrementCollectionCount("holofoil"))
      cancelAndConsumeSettledItems(this@runTest)
    }
    assertThat(collection.invocations).containsExactly(QuickAdd(card.key, "holofoil", 1))
  }

  // endregion

  // region Backend mode

  @Test
  fun inBackendModeStalePricesAreFetchedOnceBehindTheStoredOnes() = runTest {
    val answer = CompletableDeferred<Result<Unit>>()
    catalog.storedCards.value = listOf(priced(3.days).stored())
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { answer.await() }

    presenter().test {
      val during = awaitSettledItem(this@runTest).prices
      assertThat(during.loaded().checkedAt).isEqualTo(now - 3.days)
      assertThat(during.refresh).isEqualTo(RefreshOffer.None)
      assertThat(during.isRefreshing).isFalse()

      catalog.storedCards.value = listOf(priced(0.days).stored())
      answer.complete(Result.success(Unit))
      assertThat(awaitSettledItem(this@runTest).prices.loaded().checkedAt).isEqualTo(now)

      // Due again while the screen is still open
      catalog.priceRefresh.value = PriceRefresh.None
      advanceUntilIdle()
      catalog.priceRefresh.value = PriceRefresh.Automatic
      cancelAndConsumeSettledItems(this@runTest)
    }
    assertThat(catalog.priceRefreshes).containsExactly(listOf(charizard.key))
    assertThat(catalog.refreshes).isEmpty()
  }

  @Test
  fun inBackendModeFreshPricesAreNotFetched() = testPrices(priced(2.hours)) { assertNoRequest() }

  @Test
  fun aFailedRefreshOfStoredPricesIsSilent() {
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { Result.failure(IllegalStateException("offline")) }

    testPrices(priced(3.days)) { prices ->
      assertThat(prices.loaded().stale).isTrue()
      assertThat(prices.refresh).isEqualTo(RefreshOffer.None)
      assertThat(catalog.priceRefreshes.size).isEqualTo(1)
    }
  }

  /** As in a deck after the catalog was wiped. */
  @Test
  fun theUsersCardLoadsItsPricesAndOffersToRetryWhenThatFails() = runTest {
    val answers = List(2) { CompletableDeferred<Result<Unit>>() }
    userCards.cards.value = listOf(charizard)
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { answers[catalog.priceRefreshes.size - 1].await() }

    presenter().test {
      val loading = awaitSettledItem(this@runTest)
      assertThat(loading.card.dataOrNull).isEqualTo(charizard)
      assertThat(loading.prices.prices).isEqualTo(LoadState.Loading)

      answers[0].complete(Result.failure(IllegalStateException("offline")))
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.card.dataOrNull).isEqualTo(charizard)
      assertThat(failed.prices.prices).isEqualTo(LoadState.Error)
      assertThat(failed.prices.isMissing).isFalse()

      // A double tap
      failed.eventSink(CardDetailUiEvent.RetryPrices)
      failed.eventSink(CardDetailUiEvent.RetryPrices)
      assertThat(awaitSettledItem(this@runTest).prices.prices).isEqualTo(LoadState.Loading)

      catalog.storedCards.value = listOf(priced(0.days).stored())
      answers[1].complete(Result.success(Unit))
      assertThat(awaitSettledItem(this@runTest).prices.loaded().nearMint).isNotNull()
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(catalog.priceRefreshes.size).isEqualTo(2)
  }

  @Test
  fun aCatalogThatCannotBeReadOffersToRetry() {
    userCards.cards.value = listOf(charizard)
    val broken = object : CatalogCardRepository by catalog {
      override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> = flow { error("broken") }
      override fun observePriceRefresh(keys: List<CardKey>): Flow<PriceRefresh> = flow { error("broken") }
    }

    testPrices(card = null, presenter = presenter(catalog = broken)) { prices ->
      assertThat(prices.prices).isEqualTo(LoadState.Error)
      assertNoRequest()
    }
  }

  // endregion

  // region Direct mode

  @Test
  fun inDirectModeStalePricesAreNeverFetchedByThemselves() {
    saveKey()
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)

    repeat(3) {
      testPrices(priced(3.days), CatalogMode.Direct) { prices ->
        assertThat(prices.loaded().stale).isTrue()
        assertThat(prices.refresh).isEqualTo(RefreshOffer.Offered(credits = 1))
      }
    }
    assertNoRequest()
    assertThat(catalog.pagedListings).isEmpty()
  }

  @Test
  fun inDirectModeATapRefreshesOnce() = runTest {
    saveKey()
    val answer = CompletableDeferred<Result<Unit>>()
    catalog.storedCards.value = listOf(priced(3.days).stored())
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    catalog.onRefreshPrices = { answer.await() }

    presenter(CatalogMode.Direct).test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(CardDetailUiEvent.RefreshPrices)
      state.eventSink(CardDetailUiEvent.RefreshPrices)
      val during = awaitSettledItem(this@runTest).prices
      assertThat(during.loaded().stale).isTrue()
      assertThat(during.refresh).isEqualTo(RefreshOffer.None)
      assertThat(during.isRefreshing).isTrue()

      catalog.storedCards.value = listOf(priced(0.days).stored())
      catalog.priceRefresh.value = PriceRefresh.None
      answer.complete(Result.success(Unit))
      val after = awaitSettledItem(this@runTest).prices
      assertThat(after.loaded().stale).isFalse()
      assertThat(after.isRefreshing).isFalse()
      assertThat(after.refresh).isEqualTo(RefreshOffer.None)
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(catalog.priceRefreshes).containsExactly(listOf(charizard.key))
  }

  @Test
  fun inDirectModeAFailedRefreshIsOfferedAgain() = runTest {
    saveKey()
    catalog.storedCards.value = listOf(priced(3.days).stored())
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    catalog.onRefreshPrices = { Result.failure(IllegalStateException("offline")) }

    presenter(CatalogMode.Direct).test {
      awaitSettledItem(this@runTest).eventSink(CardDetailUiEvent.RefreshPrices)

      val prices = awaitSettledItem(this@runTest).prices
      assertThat(prices.loaded().stale).isTrue()
      assertThat(prices.refresh).isEqualTo(RefreshOffer.Offered(credits = 1))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun inDirectModePricesThatAreNotStoredAreFetchedOnceAndThenOnRequest() {
    saveKey()
    userCards.cards.value = listOf(charizard)
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    catalog.onRefreshPrices = { Result.failure(IllegalStateException("offline")) }

    testPrices(card = null, CatalogMode.Direct) { prices ->
      assertThat(prices.prices).isEqualTo(LoadState.Error)
      assertThat(prices.refresh).isEqualTo(RefreshOffer.Offered(credits = 1))
      assertThat(catalog.priceRefreshes).containsExactly(listOf(charizard.key))
    }
  }

  @Test
  fun atTheDailyLimitStoredPricesStayAndTheRefreshIsDisabled() {
    saveKey()
    usage.spentToday = FakeDirectModeUsage().dailyCreditLimit!!
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)

    testPrices(priced(3.days), CatalogMode.Direct) { prices ->
      assertThat(prices.loaded().stale).isTrue()
      assertThat(prices.refresh).isEqualTo(RefreshOffer.LimitReached(credits = 1))
      assertNoRequest()
    }
  }

  @Test
  fun atTheDailyLimitPricesThatAreNotStoredWaitUntilTheLimitIsRaised() = runTest {
    saveKey()
    usage.dailyCreditLimit = 10
    usage.spentToday = 10
    userCards.cards.value = listOf(charizard)
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)

    presenter(CatalogMode.Direct).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.prices.prices).isEqualTo(LoadState.Error)
      assertThat(state.prices.refresh).isEqualTo(RefreshOffer.LimitReached(credits = 1))
      assertNoRequest()
      state.eventSink(CardDetailUiEvent.OpenDirectModeSettings)
      assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))

      usage.dailyCreditLimit = 20
      cancelAndConsumeSettledItems(this@runTest)
    }
    assertThat(catalog.priceRefreshes).containsExactly(listOf(charizard.key))
  }

  @Test
  fun withoutAKeyStoredPricesStayAndNoRefreshIsOffered() {
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)

    testPrices(priced(3.days), CatalogMode.Direct) { prices ->
      assertThat(prices.loaded().stale).isTrue()
      assertThat(prices.refresh).isEqualTo(RefreshOffer.NoKey)
      assertNoRequest()
    }
  }

  /** Everything but settings treats it as no key: design 0005, amendment 3. */
  @Test
  fun aKeyThatCannotBeReadIsNoKey() {
    userCards.cards.value = listOf(charizard)
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)

    listOf(true, false).forEach { canRetry ->
      credentials.setState(ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry))
      for (card in listOf(priced(3.days), null)) {
        testPrices(card, CatalogMode.Direct) { prices -> assertThat(prices.refresh).isEqualTo(RefreshOffer.NoKey) }
      }
    }
    assertNoRequest()
  }

  @Test
  fun whenTheCatalogCannotBeAskedACardThatIsNotStoredSaysWhy() {
    val backend = CatalogMode.Backend
    val blocked = mapOf(
      catalogStatusPresenter(backend, credentials, usage, time, CatalogSource.None) to CatalogNotice.NotInBuild,
      catalogStatusPresenter(CatalogMode.Direct, credentials, usage, time) to CatalogNotice.NoKey,
      catalogStatusPresenter(
        CatalogMode.Direct,
        FakeScrydexCredentialStore().apply { setState(FakeKey) },
        FakeDirectModeUsage().apply { spentToday = Int.MAX_VALUE },
        time,
      ) to CatalogNotice.LimitReached,
    )
    catalog.priceRefresh.value = PriceRefresh.Automatic

    blocked.forEach { (status, notice) ->
      val mode = if (notice == CatalogNotice.NotInBuild) backend else CatalogMode.Direct
      val presenter = presenter(mode, status = status)
      userCards.cards.value = emptyList()
      runTest {
        presenter.test {
          val state = awaitSettledItem(this@runTest)
          assertThat(state.card).isEqualTo(LoadState.Error)
          assertThat(state.catalog.blocked).isEqualTo(notice)
          assertThat(state.related).isEmpty()
          cancelAndIgnoreRemainingEvents()
        }
      }

      // The user's own card stays
      userCards.cards.value = listOf(charizard)
      runTest {
        presenter.test {
          val state = awaitSettledItem(this@runTest)
          assertThat(state.card.dataOrNull).isEqualTo(charizard)
          state.eventSink(CardDetailUiEvent.IncrementCollectionCount("holofoil"))
          cancelAndConsumeSettledItems(this@runTest)
        }
      }
    }
    assertThat(collection.invocations.size).isEqualTo(blocked.size)
    assertThat(catalog.pagedListings).isEmpty()
    assertNoRequest()
  }

  @Test
  fun aKeySavedWhileTheScreenIsOpenLoadsThePrices() = runTest {
    userCards.cards.value = listOf(charizard)
    catalog.priceRefresh.value = PriceRefresh.OnRequest(credits = 1)
    catalog.onRefreshPrices = {
      catalog.storedCards.value = listOf(priced(0.days).stored())
      catalog.priceRefresh.value = PriceRefresh.None
      Result.success(Unit)
    }

    presenter(CatalogMode.Direct).test {
      val before = awaitSettledItem(this@runTest).prices
      assertThat(before.refresh).isEqualTo(RefreshOffer.NoKey)
      assertThat(before.prices.dataOrNull).isNull()
      assertNoRequest()

      credentials.save(ScrydexCredentials(teamId = "fake-team", apiKey = "fake-key"))

      val after = awaitSettledItem(this@runTest).prices
      assertThat(after.loaded().nearMint).isNotNull()
      assertThat(after.refresh).isEqualTo(RefreshOffer.None)
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(catalog.priceRefreshes.size).isEqualTo(1)
  }

  @Test
  fun aCardReportedMissingIsAskedForOnlyWhenTheUserRetries() = runTest {
    saveKey()
    userCards.cards.value = listOf(charizard)
    // What the repository says of a card that it remembers as missing
    catalog.priceRefresh.value = PriceRefresh.None
    catalog.missingCards.value = setOf(charizard.key)

    presenter(CatalogMode.Direct).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.prices.isMissing).isTrue()
      assertThat(state.prices.prices).isEqualTo(LoadState.Error)
      assertThat(state.prices.refresh).isEqualTo(RefreshOffer.Offered(credits = 1))
      assertNoRequest()

      state.eventSink(CardDetailUiEvent.RetryPrices)
      cancelAndConsumeSettledItems(this@runTest)
    }
    assertThat(catalog.refreshes).containsExactly(Refresh(listOf(charizard.key), withPrices = true))
  }

  @Test
  fun aCardTheCatalogDoesNotHaveIsSaidToBeMissingAndAskedForOnce() {
    saveKey()
    userCards.cards.value = listOf(charizard)
    catalog.onRefreshPrices = {
      catalog.missingCards.value = setOf(charizard.key)
      catalog.priceRefresh.value = PriceRefresh.None
      Result.success(Unit)
    }

    CatalogMode.entries.forEach { mode ->
      catalog.missingCards.value = emptySet()
      catalog.priceRefresh.value =
        if (mode == CatalogMode.Direct) PriceRefresh.OnRequest(credits = 1) else PriceRefresh.Automatic
      catalog.priceRefreshes.clear()

      // Opened again, it is still known to be missing
      repeat(2) {
        testPrices(card = null, mode) { prices ->
          assertThat(prices.prices).isEqualTo(LoadState.Error)
          assertThat(prices.isMissing).isTrue()
        }
      }
      assertThat(catalog.priceRefreshes).containsExactly(listOf(charizard.key))
      assertThat(catalog.refreshes).isEmpty()
    }
  }

  @Test
  fun aMissingCardWithStoredPricesShowsThem() {
    catalog.missingCards.value = setOf(charizard.key)

    testPrices(priced(3.days)) { prices ->
      assertThat(prices.loaded().nearMint).isNotNull()
      assertThat(prices.isMissing).isFalse()
      assertNoRequest()
    }
  }

  // endregion

  private fun presenter(
    mode: CatalogMode = CatalogMode.Backend,
    catalog: CatalogCardRepository = this.catalog,
    key: Card = charizard,
    status: CatalogStatusPresenter = catalogStatusPresenter(mode, credentials, usage, time),
  ) = CardDetailPresenter(
    navigator = navigator,
    screen = CardDetailScreen(key),
    catalogCardRepository = catalog,
    userCardRepository = userCards,
    favoriteRepository = FakeFavoriteRepository(),
    deckRepository = FakeUserDeckRepository(),
    boosterPackRepository = FakeUserBoosterPackRepository(),
    collectionRepository = collection,
    gameDefinitions = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    gameSettings = settings,
    catalogMode = mode,
    pricesPresenter = CardPricesPresenter(catalog, mode, status, time),
  )

  /** Passes [assertions] the settled price card of a screen that is opened with [card] in the catalog. */
  private fun testPrices(
    card: Card?,
    mode: CatalogMode = CatalogMode.Backend,
    presenter: CardDetailPresenter = presenter(mode, key = card ?: charizard),
    assertions: (PriceCardState) -> Unit,
  ) = runTest {
    catalog.storedCards.value = listOfNotNull(card?.stored())

    presenter.test {
      assertions(awaitSettledItem(this@runTest).prices)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun saveKey() = credentials.setState(FakeKey)

  private fun assertNoRequest() {
    assertThat(catalog.priceRefreshes).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
    assertThat(catalog.observedCards).isEmpty()
  }

  private fun PriceCardState.loaded(): VariantPrices = checkNotNull(prices.dataOrNull) { "$prices" }

  private fun priced(age: Duration) =
    charizard.priced("unlimited" to listOf(raw("NM", 5.0)), "holofoil" to listOf(raw("NM", 10.0)), age = age)

  /** With these prices, which have to be given for each variant. */
  private fun Card.priced(vararg prices: Pair<String, List<Price.Raw>>, age: Duration = 2.hours): Card = copy(
    variants = variants.map { variant ->
      variant.copy(rawPrices = prices.toMap().getValue(variant.name), pricesFetchedAt = now - age)
    },
  )

  private fun raw(condition: String, market: Double?, low: Double? = null, currency: String = "USD") =
    Price.Raw(condition, market = market, low = low, currency = currency)

  private fun Card.stored() = StoredCard(this, details = Freshness(now, 7.days), prices = null)

  private companion object {
    val FakeKey = ScrydexKeyState.Saved(
      keyHint = "0000",
      check = KeyCheck.NotChecked,
      storage = SecretStorageKind.ThisRunOnly,
    )
  }
}
