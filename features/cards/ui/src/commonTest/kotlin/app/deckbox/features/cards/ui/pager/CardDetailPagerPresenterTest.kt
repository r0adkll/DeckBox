package app.deckbox.features.cards.ui.pager

import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.stack
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.SuperType
import app.deckbox.expansions.test.FakeExpansionsRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.key
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.cards.test.FakeExpansionCardRepository
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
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

  private val cardRepository = FakeCardRepository()
  private val expansionsRepository = FakeExpansionsRepository()
  private val expansionCardRepository = FakeExpansionCardRepository()
  private val deckRepository = FakeUserDeckRepository()

  private val expansion = testExpansion("base1")
  private val abra = testCard("base1-43", name = "Abra")
  private val zubat = testCard("base1-5", name = "Zubat")
  private val potion = testCard("base1-94", name = "Potion").copy(supertype = SuperType.TRAINER)
  private val energy = testCard("base1-98", name = "Fire Energy").copy(supertype = SuperType.ENERGY)

  private val initial = CardDetailScreen(abra)
  private val asExpansion = PagedCards.AsExpansion(initial, ExpansionKey.of(Game.Pokemon, "en", "base1"))
  private val asFavorites = PagedCards.AsExpansion(initial, Expansion.Favorites.key)
  private val asDeck = PagedCards.AsDeck(CardDetailScreen(abra, deckId = "deck"), "deck")
  private val asBoosterPack = PagedCards.AsBoosterPack(CardDetailScreen(abra, packId = "pack"), "pack")

  @Test
  fun listShowsTheCardsOfTheScreen() {
    val cards = listOf(CardDetailScreen(zubat), CardDetailScreen(abra))

    testSettled(PagedCards.AsList(initial, cards)) { page ->
      assertThat(page).isEqualTo(CardDetailPage(initial, cards))
      assertThat(page.initialIndex).isEqualTo(1)
      assertThat(page.size).isEqualTo(2)
    }
  }

  @Test
  fun showsOnlyTheInitialCardWhileLoading() = runTest {
    listOf(asExpansion, asFavorites, asDeck, asBoosterPack).forEach { pagedCards ->
      presenter(pagedCards).test {
        val page = awaitSettledItem(this@runTest).detailPage

        assertThat(page.screens).containsExactly(page.initialScreen)
        assertThat(page.initialIndex).isEqualTo(0)
        cancelAndIgnoreRemainingEvents()
      }
    }

    assertThat(expansionsRepository.requestedIds).containsExactly("base1")
    assertThat(cardRepository.observedBoosterPackIds).containsExactly("pack")
  }

  @Test
  fun expansionShowsItsCardsByNumber() {
    loadExpansion(potion, abra, zubat)

    testSettled(asExpansion) { page ->
      assertThat(page.screens).containsExactly(
        CardDetailScreen(zubat),
        CardDetailScreen(abra),
        CardDetailScreen(potion),
      )
      assertThat(page.initialIndex).isEqualTo(1)
      assertThat(expansionCardRepository.requestedExpansions).containsExactly(expansion)
    }
  }

  @Test
  fun currentBehaviour_expansionCardsWithoutANumericNumberSortAsNumberOne() {
    val gallery = testCard("base1-TG01")
    loadExpansion(abra, zubat, gallery)

    testSettled(asExpansion) { page ->
      assertThat(page.screens).containsExactly(
        CardDetailScreen(gallery),
        CardDetailScreen(zubat),
        CardDetailScreen(abra),
      )
    }
  }

  @Test
  fun currentBehaviour_initialIndexIsNegativeWhenTheInitialCardIsMissing() {
    loadExpansion(zubat)

    testSettled(asExpansion) { page ->
      assertThat(page.initialIndex).isEqualTo(-1)
    }
  }

  @Test
  fun favoritesKeepTheRepositoryOrder() {
    cardRepository.favoriteCards.value = Result.success(listOf(potion, abra, zubat))

    testSettled(asFavorites) { page ->
      assertThat(page.screens).containsExactly(
        CardDetailScreen(potion),
        CardDetailScreen(abra),
        CardDetailScreen(zubat),
      )
      assertThat(expansionsRepository.requestedIds).isEmpty()
    }
  }

  @Test
  fun favoritesDoNotUpdateOnceLoaded() = runTest {
    cardRepository.favoriteCards.value = Result.success(listOf(abra, zubat))

    presenter(asFavorites).test {
      awaitSettledItem(this@runTest)

      cardRepository.favoriteCards.value = Result.success(listOf(zubat))

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun deckShowsItsCardsAsTheBuilderDoes() {
    val abra = testPokemonCard("base1-43", name = "Abra")
    val zubat = testPokemonCard("base1-5", name = "Zubat")
    val unreadable = testPokemonCard("base1-99", name = "Unknown").copy(attributes = CardAttributes.Unreadable)
    deckRepository.contents.value = DeckContents(
      game = Game.Pokemon,
      format = null,
      cards = mapOf("main" to listOf(unreadable, zubat, abra).map { it.stack(2) }),
    )

    testSettled(asDeck) { page ->
      assertThat(page.screens).containsExactly(
        CardDetailScreen(abra, deckId = "deck"),
        CardDetailScreen(zubat, deckId = "deck"),
        CardDetailScreen(unreadable, deckId = "deck"),
      )
      assertThat(page.initialIndex).isEqualTo(0)
    }
  }

  @Test
  fun aDeckWithoutCardsShowsTheInitialCard() {
    deckRepository.contents.value = DeckContents(Game.Pokemon, format = null, cards = emptyMap())

    testSettled(asDeck) { page -> assertThat(page.screens).containsExactly(asDeck.initialCard) }
  }

  @Test
  fun boosterPackShowsItsCardsInDeckOrder() {
    cardRepository.boosterPackCards.value = Result.success(listOf(energy, potion, zubat, abra).map { it.stack(1) })

    testSettled(asBoosterPack) { page ->
      assertThat(page.screens).containsExactly(
        CardDetailScreen(abra, packId = "pack"),
        CardDetailScreen(zubat, packId = "pack"),
        CardDetailScreen(potion, packId = "pack"),
        CardDetailScreen(energy, packId = "pack"),
      )
    }
  }

  @Test
  fun keepsTheInitialCardWhenTheExpansionFailsToLoad() = testKeepsTheInitialCard(asExpansion) {
    expansionsRepository.expansion.value = Result.failure(IllegalStateException("failed to load"))
  }

  @Test
  fun keepsTheInitialCardWhenTheCardsOfTheExpansionFailToLoad() = testKeepsTheInitialCard(asExpansion) {
    expansionsRepository.expansion.value = Result.success(expansion)
    expansionCardRepository.cards.value = Result.failure(IllegalStateException("failed to load"))
  }

  @Test
  fun keepsTheInitialCardWhenTheDeckFailsToLoad() {
    val broken = object : UserDeckRepository by deckRepository {
      override fun observeContents(deckId: String): Flow<DeckContents?> = flow { error("failed to load") }
    }
    testSettled(asDeck, broken) { page -> assertThat(page.screens).containsExactly(asDeck.initialCard) }
  }

  @Test
  fun keepsTheInitialCardWhenTheBoosterPackFailsToLoad() = testKeepsTheInitialCard(asBoosterPack) {
    cardRepository.boosterPackCards.value = Result.failure(IllegalStateException("failed to load"))
  }

  @Test
  fun navigateBackPops() = runTest {
    val screen = CardDetailPagerScreen(PagedCards.AsList(initial, listOf(initial)))
    val navigator = FakeNavigator(screen)

    presenter(screen.pagedCards, navigator).test {
      val state = awaitItem()
      assertThat(state.navigator).isSameInstanceAs(navigator)

      state.eventSink(CardDetailPagerUiEvent.NavigateBack)

      navigator.awaitPop()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun presenter(
    pagedCards: PagedCards,
    navigator: FakeNavigator = FakeNavigator(CardDetailPagerScreen(pagedCards)),
    decks: UserDeckRepository = deckRepository,
  ) = CardDetailPagerPresenter(
    navigator = navigator,
    screen = CardDetailPagerScreen(pagedCards),
    cardRepository = cardRepository,
    expansionRepository = expansionsRepository,
    expansionCardRepository = expansionCardRepository,
    deckRepository = decks,
    games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
  )

  private fun loadExpansion(vararg cards: Card) {
    expansionsRepository.expansion.value = Result.success(expansion)
    expansionCardRepository.cards.value = Result.success(cards.toList())
  }

  private fun testSettled(
    pagedCards: PagedCards,
    decks: UserDeckRepository = deckRepository,
    assertions: (CardDetailPage) -> Unit,
  ) = runTest {
    presenter(pagedCards, decks = decks).test {
      assertions(awaitSettledItem(this@runTest).detailPage)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testKeepsTheInitialCard(pagedCards: PagedCards, fail: () -> Unit) = runTest {
    presenter(pagedCards).test {
      assertThat(awaitSettledItem(this@runTest).detailPage.size).isEqualTo(1)

      fail()

      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }
}
