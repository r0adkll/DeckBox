package app.deckbox.ui.collection.cardeditor

import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.model.Card
import app.deckbox.core.model.Card.Variant
import app.deckbox.core.model.CollectionCount
import app.deckbox.features.cards.test.FakeCardRepository
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.collection.test.FakeCollectionRepository
import app.deckbox.features.collection.test.FakeCollectionRepository.Increment
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class CardCollectionEditorPresenterTest {

  private val screen = CardCollectionEditorScreen(CardKey.of(Game.Pokemon, "en", "base1-4"))
  private val navigator = FakeNavigator(screen)
  private val cardRepository = FakeCardRepository()
  private val collectionRepository = FakeCollectionRepository()

  private val presenter = CardCollectionEditorPresenter(
    navigator = navigator,
    screen = screen,
    cardRepository = cardRepository,
    collectionRepository = collectionRepository,
  )

  private val noPrices = Card.TcgPlayer.Prices(
    normal = null,
    holofoil = null,
    reverseHolofoil = null,
    firstEditionHolofoil = null,
    firstEditionNormal = null,
  )
  private val price = Card.TcgPlayer.Price(market = 1.0)

  @Test
  fun showsLoadingUntilTheCardArrives() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.card).isNull()
      assertThat(state.variants).isEqualTo(LoadState.Loading)
      assertThat(state.collectionCount).isEqualTo(CollectionCount("base1-4"))
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }

    assertThat(cardRepository.requestedCardIds).containsExactly("base1-4")
    assertThat(collectionRepository.observedCardIds).containsExactly("base1-4")
  }

  @Test
  fun showsAnErrorWhenTheCardDoesNotExist() = testState(card = null) { state ->
    assertThat(state.card).isNull()
    assertThat(state.variants).isEqualTo(LoadState.Error)
  }

  @Test
  fun showsTheCardOnceItIsLoaded() {
    val card = card(tcgPlayer(noPrices))

    testState(card) { state -> assertThat(state.card).isEqualTo(card) }
  }

  @Test
  fun offersTheVariantsThatHaveAPrice() = testState(
    card(tcgPlayer(noPrices.copy(holofoil = price, firstEditionHolofoil = price))),
  ) { state ->
    assertThat(state.variants.dataOrNull).isEqualTo(listOf(Variant.Holofoil, Variant.FirstEditionHolofoil))
  }

  @Test
  fun offersCollectedVariantsThatHaveNoPrice() {
    collectionRepository.cardCount.value = CollectionCount("base1-4", reverseHolofoilCount = 1)

    testState(card(tcgPlayer(noPrices.copy(normal = price)))) { state ->
      assertThat(state.variants.dataOrNull).isEqualTo(listOf(Variant.Normal, Variant.ReverseHolofoil))
    }
  }

  @Test
  fun offersTheNormalVariantWhenThereAreNoPrices() = testState(card(tcgPlayer(noPrices))) { state ->
    assertThat(state.variants.dataOrNull).isEqualTo(listOf(Variant.Normal))
  }

  // The fallback to the normal variant needs a price block, so these cards cannot be collected here
  @Test
  fun currentBehaviour_offersNoVariantsWithoutTcgPlayerData() = testState(card(tcgPlayer = null)) { state ->
    assertThat(state.variants.dataOrNull).isEqualTo(emptyList())
  }

  @Test
  fun currentBehaviour_offersNoVariantsWithoutATcgPlayerPriceBlock() =
    testState(card(tcgPlayer(prices = null))) { state ->
      assertThat(state.variants.dataOrNull).isEqualTo(emptyList())
    }

  @Test
  fun updatesWhenTheCollectionChanges() = runTest {
    cardRepository.card.value = Result.success(card(tcgPlayer(noPrices.copy(normal = price))))

    presenter.test {
      assertThat(awaitSettledItem(this@runTest).variants.dataOrNull).isEqualTo(listOf(Variant.Normal))

      val count = CollectionCount("base1-4", holofoilCount = 2)
      collectionRepository.cardCount.value = count

      val state = awaitSettledItem(this@runTest)
      assertThat(state.collectionCount).isEqualTo(count)
      assertThat(state.variants.dataOrNull).isEqualTo(listOf(Variant.Normal, Variant.Holofoil))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsAnErrorWhenTheCardFailsToLoad() = runTest {
    presenter.test {
      assertThat(awaitSettledItem(this@runTest).variants).isEqualTo(LoadState.Loading)

      cardRepository.card.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(awaitSettledItem(this@runTest).variants).isEqualTo(LoadState.Error)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun closePops() = runTest {
    presenter.test {
      awaitItem().eventSink(CardCollectionEditorUiEvent.Close)

      navigator.awaitPop()
      navigator.expectNoGoToEvents()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun incrementAddsOneOfTheVariant() = testIncrements(CardCollectionEditorUiEvent::Increment, amount = 1)

  @Test
  fun decrementRemovesOneOfTheVariant() = testIncrements(CardCollectionEditorUiEvent::Decrement, amount = -1)

  private fun testState(
    card: Card?,
    assertions: (CardCollectionEditorUiState) -> Unit,
  ) = runTest {
    cardRepository.card.value = Result.success(card)

    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testIncrements(
    event: (Variant) -> CardCollectionEditorUiEvent,
    amount: Int,
  ) = runTest {
    presenter.test {
      val state = awaitItem()
      Variant.entries.forEach { state.eventSink(event(it)) }
      advanceUntilIdle()

      assertThat(collectionRepository.increments).containsExactly(
        Increment("base1-4", normal = amount),
        Increment("base1-4", holofoil = amount),
        Increment("base1-4", reverseHolofoil = amount),
        Increment("base1-4", firstEditionNormal = amount),
        Increment("base1-4", firstEditionHolofoil = amount),
      )
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun card(tcgPlayer: Card.TcgPlayer?) = testCard("base1-4").copy(tcgPlayer = tcgPlayer)

  private fun tcgPlayer(prices: Card.TcgPlayer.Prices?) = Card.TcgPlayer(
    url = "",
    updatedAt = LocalDate(2024, 1, 1),
    prices = prices,
  )
}
