package app.deckbox.ui.collection.cardeditor

import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CollectionEntry
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.coroutines.LoadState
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository.Invocation
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class CardCollectionEditorPresenterTest {

  private val card = testPokemonCard("base1-4", variants = listOf("unlimitedHolofoil", "holofoil"))
  private val screen = CardCollectionEditorScreen(card.key)
  private val navigator = FakeNavigator(screen)
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()
  private val collection = FakeUserCollectionRepository()

  private val presenter = presenter()

  private fun presenter(
    userCards: UserCardRepository = this.userCards,
    collectionRepository: UserCollectionRepository = collection,
  ) = CardCollectionEditorPresenter(
    navigator = navigator,
    screen = screen,
    catalogCardRepository = catalog,
    userCardRepository = userCards,
    collectionRepository = collectionRepository,
  )

  @Test
  fun showsTheUsersSnapshotWithoutARequest() {
    userCards.cards.value = listOf(card)

    testState { state ->
      assertThat(state.card).isEqualTo(card)
      assertThat(catalog.observedCards).isEmpty()
      assertThat(catalog.refreshes).isEmpty()
    }
  }

  @Test
  fun showsAStoredCatalogCardWithoutARequest() {
    catalog.storedCards.value = listOf(card.stored())

    testState { state ->
      assertThat(state.card).isEqualTo(card)
      assertThat(catalog.observedCards).isEmpty()
      assertThat(catalog.refreshes).isEmpty()
    }
  }

  @Test
  fun fetchesACardThatIsNotStoredOnce() = runTest {
    presenter.test {
      val loading = awaitSettledItem(this@runTest)
      assertThat(loading.card).isNull()
      assertThat(loading.variants).isEqualTo(LoadState.Loading)

      catalog.storedCards.value = listOf(card.stored())
      catalog.card.value = Result.success(card.stored())

      assertThat(awaitSettledItem(this@runTest).card).isEqualTo(card)
      assertThat(catalog.observedCards).containsExactly(card.key)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsAnErrorWhenTheCardCannotBeFetched() {
    catalog.card.value = Result.failure(IllegalStateException("offline"))

    testState { state ->
      assertThat(state.card).isNull()
      assertThat(state.variants).isEqualTo(LoadState.Error)
    }
  }

  @Test
  fun retryLoadsTheCardAgain() = runTest {
    var isBroken = true
    val flaky = object : UserCardRepository by userCards {
      override fun observeCard(key: CardKey): Flow<Card?> =
        if (isBroken) flow { error("broken") } else userCards.observeCard(key)
    }
    userCards.cards.value = listOf(card)

    presenter(userCards = flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.variants).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(CardCollectionEditorUiEvent.Retry)

      assertThat(awaitSettledItem(this@runTest).card).isEqualTo(card)
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(catalog.observedCards).isEmpty()
  }

  @Test
  fun aCollectionThatCannotBeReadIsAnErrorAndRetryReadsItAgain() = runTest {
    userCards.cards.value = listOf(card)
    collect(variant("holofoil", plain = 2))
    var isBroken = true
    val flaky = object : UserCollectionRepository by collection {
      override fun observeCard(card: CardKey): Flow<List<CollectedVariant>> =
        if (isBroken) flow { error("broken") } else collection.observeCard(card)
    }

    presenter(collectionRepository = flaky).test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.variants).isEqualTo(LoadState.Error)

      isBroken = false
      failed.eventSink(CardCollectionEditorUiEvent.Retry)

      assertThat(awaitSettledItem(this@runTest).totalCount).isEqualTo(2)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsTheCatalogsCardWhenTheSnapshotCannotBeRead() {
    userCards.cards.value = listOf(card.unreadable())
    catalog.storedCards.value = listOf(card.stored())

    testState { state -> assertThat(state.card).isEqualTo(card) }
  }

  @Test
  fun showsWhatIsKnownOfAnUnreadableSnapshotWithoutARequest() {
    userCards.cards.value = listOf(card.unreadable())
    collect(variant("holofoil", plain = 2, isRecognized = false))

    testState { state ->
      assertThat(state.card).isEqualTo(card.unreadable())
      assertThat(state.variants.dataOrNull).isEqualTo(listOf(VariantCount("holofoil", 2, 2, isOffered = false)))
      assertThat(catalog.observedCards).isEmpty()
    }
  }

  @Test
  fun offersEveryVariantOfTheCardInItsOrder() {
    userCards.cards.value = listOf(card)
    collect(variant("holofoil", plain = 2))

    testState { state ->
      assertThat(state.variants.dataOrNull).isEqualTo(
        listOf(
          VariantCount("unlimitedHolofoil", 0, 0, isOffered = true),
          VariantCount("holofoil", 2, 2, isOffered = true),
        ),
      )
      assertThat(state.totalCount).isEqualTo(2)
    }
  }

  @Test
  fun keepsAVariantTheCardNoLongerHasAfterItsOwn() {
    userCards.cards.value = listOf(card)
    collect(variant("holofoil", plain = 1), variant("oldName", plain = 3, isRecognized = false))

    testState { state ->
      assertThat(state.variants.dataOrNull?.map { it.name to it.isOffered })
        .isEqualTo(listOf("unlimitedHolofoil" to true, "holofoil" to true, "oldName" to false))
      assertThat(state.totalCount).isEqualTo(4)
    }
  }

  @Test
  fun countsCopiesWithAConditionOrAGradeApartFromThePlainOnes() {
    userCards.cards.value = listOf(card)
    collect(
      CollectedVariant(
        name = "holofoil",
        isRecognized = true,
        entries = listOf(
          entry("holofoil", count = 1),
          entry("holofoil", count = 2) { it.copy(condition = "NM") },
          entry("holofoil", count = 4) { it.copy(gradeCompany = "PSA", grade = "10") },
        ),
      ),
    )

    testState { state ->
      assertThat(state.variants.dataOrNull?.last())
        .isEqualTo(VariantCount("holofoil", count = 7, plainCount = 1, isOffered = true))
      assertThat(state.totalCount).isEqualTo(7)
    }
  }

  @Test
  fun updatesWhenTheCollectionChanges() = runTest {
    userCards.cards.value = listOf(card)

    presenter.test {
      assertThat(awaitSettledItem(this@runTest).totalCount).isEqualTo(0)

      collect(variant("holofoil", plain = 2))

      assertThat(awaitSettledItem(this@runTest).totalCount).isEqualTo(2)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun incrementAndDecrementChangeTheNamedVariantByOne() {
    userCards.cards.value = listOf(card)

    testWrites(CardCollectionEditorUiEvent.Increment("holofoil"), CardCollectionEditorUiEvent.Decrement("oldName"))

    assertThat(collection.invocations).containsExactly(
      Invocation.QuickAdd(card.key, "holofoil", count = 1),
      Invocation.QuickRemove(card.key, "oldName", count = 1),
    )
  }

  @Test
  fun nothingIsAddedWithoutACard() {
    testWrites(CardCollectionEditorUiEvent.Increment("holofoil"))

    assertThat(collection.invocations).isEmpty()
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

  private fun testState(assertions: (CardCollectionEditorUiState) -> Unit) = runTest {
    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testWrites(vararg events: CardCollectionEditorUiEvent) = runTest {
    presenter.test {
      val state = awaitSettledItem(this@runTest)
      events.forEach(state.eventSink)
      advanceUntilIdle()
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun collect(vararg variants: CollectedVariant) {
    collection.variants.value = mapOf(card.key to variants.toList())
  }

  private fun variant(name: String, plain: Int, isRecognized: Boolean = true) =
    CollectedVariant(name, isRecognized, listOf(entry(name, plain)))

  private fun entry(
    variant: String,
    count: Int,
    refine: (CollectionEntry.Identity) -> CollectionEntry.Identity = { it },
  ): CollectionEntry {
    val identity = refine(CollectionEntry.Identity(card.key, variant))
    return CollectionEntry(identity.toString(), identity, count, createdAt = Now, updatedAt = Now)
  }

  private fun Card.stored() = StoredCard(this, details = Freshness(Now, 1.days), prices = null)

  private fun Card.unreadable() = copy(variants = emptyList(), attributes = CardAttributes.Unreadable)

  private companion object {
    val Now = Instant.fromEpochSeconds(0)
  }
}
