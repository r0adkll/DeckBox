package app.deckbox.features.cards.ui.pager

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.isAskedByUser
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository.NextPage
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isSameInstanceAs
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest

class CardDetailPagerPresenterTest {

  private val catalog = FakeCatalogCardRepository()
  private val favorites = FakeFavoriteRepository()
  private val decks = FakeUserDeckRepository()
  private val boosterPacks = FakeUserBoosterPackRepository()

  private val abra = testPokemonCard("base1-43", "Abra")
  private val zubat = testPokemonCard("base1-5", "Zubat")
  private val potion = testPokemonCard("base1-94", "Potion").ofSupertype("Trainer")
  private val energy = testPokemonCard("base1-98", "Fire Energy").ofSupertype("Energy")

  private val initial = CardDetailScreen(abra)
  private val expansionKey = ExpansionKey.of(Game.Pokemon, "en", "base1")
  private val query = CardQuery(text = TextMatch("a", TextMatch.Mode.Contains))
  private val asExpansion = PagedCards.AsExpansion(initial, expansionKey)
  private val asSearch = PagedCards.AsSearch(initial, Game.Pokemon, "ja", query)
  private val asFavorites = PagedCards.AsFavorites(initial, Game.Pokemon)
  private val asDeck = PagedCards.AsDeck(CardDetailScreen(abra, deckId = "deck"), "deck")
  private val asBoosterPack = PagedCards.AsBoosterPack(CardDetailScreen(abra, packId = "pack"), "pack")

  private val listings = mapOf(
    asExpansion to CardListing.OfExpansion(expansionKey),
    asSearch to CardListing.Search(Game.Pokemon, "ja", query),
  )
  private val sources = listOf(asExpansion, asSearch, asFavorites, asDeck, asBoosterPack)

  private val connection = FakeCatalogConnection()

  // region Each source

  @Test
  fun everySourceStartsAtTheTappedCard() {
    val cards = listOf(zubat, abra)
    catalog.storedListedCards.value = cards
    favorites.favorites.value = cards
    decks.contents.value = contents(cards.map { it.stack(2) })
    boosterPacks.cards.value = cards.map { it.stack(1) }

    sources.forEach { source ->
      testSettled(source) { page ->
        assertThat(page.screens.map { it.key }.toSet(), "$source").isEqualTo(setOf(zubat.key, abra.key))
        assertThat(page.screens[page.initialIndex], "$source").isEqualTo(source.initialCard)
      }
    }
  }

  @Test
  fun everySourceShowsTheTappedCardUntilItHasLoaded() = runTest {
    sources.forEach { source ->
      presenter(source).test {
        assertThat(awaitItem().detailPage).isEqualTo(CardDetailPage(source.initialCard, listOf(source.initialCard)))
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun everySourceKeepsTheTappedCardWhenItCannotBeRead() = sources.forEach { source ->
    testSettled(brokenPresenter(source)) { page -> assertThat(page.screens).containsExactly(source.initialCard) }
  }

  @Test
  fun aTappedCardThatTheSourceLacksComesFirst() {
    favorites.favorites.value = listOf(potion, zubat)

    testSettled(asFavorites) { page ->
      assertThat(page.screens).containsExactly(
        initial,
        CardDetailScreen(potion, isSwipedTo = true),
        CardDetailScreen(zubat, isSwipedTo = true),
      )
      assertThat(page.initialIndex).isEqualTo(0)
    }
  }

  @Test
  fun expansionsAndSearchesKeepTheOrderOfTheListing() {
    catalog.storedListedCards.value = listOf(potion, abra, zubat)

    listings.keys.forEach { source ->
      testSettled(source) { page ->
        assertThat(page.screens.map { it.key }).containsExactly(potion.key, abra.key, zubat.key)
      }
    }
  }

  @Test
  fun aSearchForADeckKeepsTheDeck() {
    catalog.storedListedCards.value = listOf(zubat, abra)
    val forDeck = asSearch.copy(initialCard = CardDetailScreen(abra, deckId = "deck"))

    testSettled(forDeck) { page -> assertThat(page.screens.map { it.deckId }).containsExactly("deck", "deck") }
  }

  @Test
  fun favoritesKeepTheirOrderAndAreThoseOfTheGame() {
    val lorcana = abra.copy(key = CardKey.of(Game.Lorcana, "en", "1-1"))
    favorites.favorites.value = listOf(potion, lorcana, abra, zubat)

    testSettled(asFavorites) { page ->
      assertThat(page.screens.map { it.key }).containsExactly(potion.key, abra.key, zubat.key)
    }
  }

  @Test
  fun aFavoriteThatIsUnmarkedKeepsItsPage() = runTest {
    favorites.favorites.value = listOf(abra, zubat)

    presenter(asFavorites).test {
      awaitSettledItem(this@runTest)

      favorites.favorites.value = listOf(zubat)

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun deckAndBoosterPackHaveTheOrderOfTheirBuilder() {
    val unreadable = testPokemonCard("base1-99", "Unknown").copy(attributes = CardAttributes.Unreadable)
    val stacks = listOf(unreadable, energy, potion, zubat, abra).map { it.stack(1) }
    decks.contents.value = contents(stacks)
    boosterPacks.cards.value = stacks
    val builderOrder = PokemonGameDefinition.sections(PokemonGameDefinition.boards.single(), stacks)
      .flatMap { section -> section.items.flatMap { it.cards } }
      .map { it.card.key }

    testSettled(asDeck) { page ->
      assertThat(page.screens.map { it.key }).isEqualTo(builderOrder)
      assertThat(page.screens.map { it.deckId }.distinct()).containsExactly("deck")
    }
    testSettled(asBoosterPack) { page ->
      assertThat(page.screens.map { it.key }).isEqualTo(builderOrder)
      assertThat(page.screens.map { it.packId }.distinct()).containsExactly("pack")
    }
    assertThat(builderOrder.takeLast(3)).containsExactly(potion.key, energy.key, unreadable.key)
  }

  @Test
  fun aDeckShowsOnlyTheBoardThatItsBuilderDraws() {
    decks.contents.value = DeckContents(
      Game.Pokemon,
      format = null,
      cards = mapOf("side" to listOf(potion.stack(1)), MAIN_BOARD to listOf(abra.stack(1), zubat.stack(1))),
    )

    testSettled(asDeck) { page -> assertThat(page.screens.map { it.key }).containsExactly(abra.key, zubat.key) }
  }

  // endregion

  // region Fetching more

  @Test
  fun openingFetchesNothingWhileTheEndIsFar() = runTest {
    catalog.storedListedCards.value = cards(1..10)

    listings.keys.forEach { source ->
      presenter(source.startingAt(1)).test {
        awaitSettledItem(this@runTest).eventSink(CardDetailPagerUiEvent.PageShown(6))
        cancelAndConsumeSettledItems(this@runTest)
      }
    }

    assertThat(catalog.nextPages).isEmpty()
  }

  @Test
  fun gettingNearTheEndFetchesTheNextCardsOnceAndKeepsThePage() = runTest {
    listings.forEach { (source, listing) ->
      catalog.nextPages.clear()
      catalog.storedListedCards.value = cards(1..10)
      catalog.onFetchNextPage = {
        catalog.storedListedCards.value = cards(1..20)
        Result.success(Unit)
      }

      presenter(source.startingAt(8)).test {
        val state = awaitSettledItem(this@runTest)
        state.eventSink(CardDetailPagerUiEvent.PageShown(7))

        val more = awaitSettledItem(this@runTest).detailPage
        assertThat(more.size).isEqualTo(20)
        assertThat(more.initialIndex).isEqualTo(state.detailPage.initialIndex)

        state.eventSink(CardDetailPagerUiEvent.PageShown(8))
        state.eventSink(CardDetailPagerUiEvent.PageShown(9))
        cancelAndConsumeSettledItems(this@runTest)
      }

      assertThat(catalog.nextPages).containsExactly(NextPage(listing, after = cards(10..10).single().key))
    }
  }

  @Test
  fun theNextCardsWaitUntilTheCatalogCanBeAsked() = runTest {
    catalog.storedListedCards.value = cards(1..10)
    connection.access = CatalogAccess.NotInBuild

    presenter(asExpansion.startingAt(8)).test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.detailPage.size).isEqualTo(10)
      state.eventSink(CardDetailPagerUiEvent.PageShown(8))
      for (access in listOf(CatalogAccess.NoKey, CatalogAccess.LimitReached)) {
        connection.access = access
        testScheduler.advanceUntilIdle()
        assertThat(catalog.nextPages, "$access").isEmpty()
      }

      connection.access = CatalogAccess.Allowed
      cancelAndConsumeSettledItems(this@runTest)
    }
    assertThat(catalog.nextPages.size).isEqualTo(1)
  }

  @Test
  fun atTheDailyLimitTheNextCardsWaitForTheUser() = runTest {
    catalog.storedListedCards.value = cards(1..10)
    connection.access = CatalogAccess.LimitReached

    presenter(asSearch.startingAt(8)).test {
      val state = awaitSettledItem(this@runTest)
      state.eventSink(CardDetailPagerUiEvent.PageShown(7))
      testScheduler.advanceUntilIdle()

      // At midnight nobody may be there
      connection.startNewDay()
      testScheduler.advanceUntilIdle()
      assertThat(catalog.nextPages).isEmpty()

      state.eventSink(CardDetailPagerUiEvent.PageShown(8))
      testScheduler.advanceUntilIdle()
      assertThat(catalog.nextPages.size).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** So that one that failed and was paid for is not sent again. */
  @Test
  fun aSwipeDoesNotCountAsAskingForAPage() = runTest {
    catalog.storedListedCards.value = cards(1..10)
    var isAsked: Boolean? = null
    catalog.onFetchNextPage = {
      isAsked = isAskedByUser()
      Result.success(Unit)
    }

    presenter(asExpansion.startingAt(8)).test {
      awaitSettledItem(this@runTest).eventSink(CardDetailPagerUiEvent.PageShown(8))
      testScheduler.advanceUntilIdle()
      cancelAndIgnoreRemainingEvents()
    }

    assertThat(isAsked).isEqualTo(false)
  }

  @Test
  fun aFailedRequestIsMadeAgainOnlyWhenTheUserComesBackToTheEnd() = runTest {
    catalog.storedListedCards.value = cards(1..10)
    catalog.onFetchNextPage = { Result.failure(IllegalStateException("offline")) }

    presenter(asExpansion.startingAt(8)).test {
      val state = awaitSettledItem(this@runTest)
      listOf(7 to 1, 8 to 1, 9 to 1, 2 to 1, 8 to 2).forEach { (page, requests) ->
        state.eventSink(CardDetailPagerUiEvent.PageShown(page))
        testScheduler.advanceUntilIdle()
        assertThat(catalog.nextPages.size, "at page $page").isEqualTo(requests)
      }
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aListingThatIsNotStoredIsFetchedFromItsStart() = runTest {
    catalog.onFetchNextPage = {
      catalog.storedListedCards.value = listOf(zubat, abra)
      Result.success(Unit)
    }

    presenter(asExpansion).test {
      awaitItem().eventSink(CardDetailPagerUiEvent.PageShown(0))

      val page = awaitSettledItem(this@runTest).detailPage
      assertThat(page.screens).containsExactly(CardDetailScreen(zubat, isSwipedTo = true), initial)
      assertThat(page.initialIndex).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }

    assertThat(catalog.nextPages.first().after).isEqualTo(null)
  }

  @Test
  fun aTappedCardThatALaterPageHasStaysFirst() = runTest {
    catalog.storedListedCards.value = cards(1..3)
    catalog.onFetchNextPage = {
      catalog.storedListedCards.value = cards(1..6)
      Result.success(Unit)
    }

    presenter(asExpansion.startingAt(5)).test {
      awaitSettledItem(this@runTest).eventSink(CardDetailPagerUiEvent.PageShown(1))

      val page = awaitSettledItem(this@runTest).detailPage
      assertThat(page.screens.map { it.key.id })
        .containsExactly("base1-5", "base1-1", "base1-2", "base1-3", "base1-4", "base1-6")
      assertThat(page.initialIndex).isEqualTo(0)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun theUsersOwnCardsMakeNoRequest() = runTest {
    listOf(asFavorites, asDeck, asBoosterPack).forEach { source ->
      presenter(source).test {
        awaitItem().eventSink(CardDetailPagerUiEvent.PageShown(0))
        cancelAndConsumeSettledItems(this@runTest)
      }
    }

    assertThat(catalog.nextPages).isEmpty()
    assertThat(catalog.pagedListings).isEmpty()
    assertThat(catalog.observedCards).isEmpty()
  }

  // endregion

  @Test
  fun navigateBackPops() = runTest {
    val navigator = FakeNavigator(CardDetailPagerScreen(asFavorites))

    presenter(asFavorites, navigator).test {
      val state = awaitItem()
      assertThat(state.navigator).isSameInstanceAs(navigator)

      state.eventSink(CardDetailPagerUiEvent.NavigateBack)

      navigator.awaitPop()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun presenter(
    source: PagedCards,
    navigator: FakeNavigator = FakeNavigator(CardDetailPagerScreen(source)),
    catalog: CatalogCardRepository = this.catalog,
    favorites: FavoriteRepository = this.favorites,
    decks: UserDeckRepository = this.decks,
    boosterPacks: UserBoosterPackRepository = this.boosterPacks,
  ) = CardDetailPagerPresenter(
    navigator = navigator,
    screen = CardDetailPagerScreen(source),
    catalogCardRepository = catalog,
    favoriteRepository = favorites,
    deckRepository = decks,
    boosterPackRepository = boosterPacks,
    gameDefinitions = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    catalogStatusPresenter = CatalogStatusPresenter(
      connection,
      CatalogMode.Direct,
      FakeFatherTime(),
      NoChargedFailures,
    ),
  )

  private fun brokenPresenter(source: PagedCards) = presenter(
    source = source,
    catalog = object : CatalogCardRepository by catalog {
      override fun observeListedCards(listing: CardListing): Flow<List<Card>?> = broken()
    },
    favorites = object : FavoriteRepository by favorites {
      override fun observeFavorites(game: Game): Flow<List<Card>> = broken()
    },
    decks = object : UserDeckRepository by decks {
      override fun observeContents(deckId: String): Flow<DeckContents?> = broken()
    },
    boosterPacks = object : UserBoosterPackRepository by boosterPacks {
      override fun observeCards(id: String): Flow<List<Stacked<Card>>> = broken()
    },
  )

  private fun <T> broken(): Flow<T> = flow { error("failed to load") }

  private fun testSettled(source: PagedCards, assertions: (CardDetailPage) -> Unit) =
    testSettled(presenter(source), assertions)

  private fun testSettled(presenter: CardDetailPagerPresenter, assertions: (CardDetailPage) -> Unit) = runTest {
    presenter.test {
      assertions(awaitSettledItem(this@runTest).detailPage)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun cards(numbers: IntRange) = numbers.map { testPokemonCard("base1-$it") }

  private fun PagedCards.startingAt(number: Int): PagedCards {
    val card = CardDetailScreen(testPokemonCard("base1-$number"))
    return when (this) {
      is PagedCards.AsExpansion -> copy(initialCard = card)
      is PagedCards.AsSearch -> copy(initialCard = card)
      is PagedCards.AsBoosterPack, is PagedCards.AsDeck, is PagedCards.AsFavorites -> error("Not a listing")
    }
  }

  private fun contents(cards: List<Stacked<Card>>) =
    DeckContents(Game.Pokemon, format = null, cards = mapOf(MAIN_BOARD to cards))

  private fun Card.ofSupertype(supertype: String) =
    copy(attributes = (attributes as CardAttributes.Pokemon).copy(supertype = supertype))
}
