package app.deckbox.features.cards.ui

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.cards.CollectionEntry
import app.deckbox.core.cards.PokemonTranslation
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.TranslatedText
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.Freshness
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.PriceRefresh
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository
import app.deckbox.features.boosterpacks.test.user.FakeUserBoosterPackRepository.Invocation as PackWrite
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository.Invocation.QuickAdd
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository.Invocation.QuickRemove
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository.Invocation as DeckWrite
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.impl.PokemonLabels
import app.deckbox.network.test.FakeDirectModeUsage
import app.deckbox.network.test.FakeScrydexCredentialStore
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class CardDetailPresenterTest {

  private val charizard = testPokemonCard("base1-4", "Charizard", variants = listOf("holofoil", "normal")).run {
    copy(attributes = (attributes as CardAttributes.Pokemon).copy(evolvesFrom = listOf("Charmeleon")))
  }

  /** With a translation of its one attack. */
  private val japanese = testPokemonCard("sv3_ja-66", "リザードンex", language = "ja").run {
    val attack = CardAttributes.Pokemon.Attack(
      name = "バーニングダーク",
      text = null,
      damage = "180+",
      cost = listOf("Fire", "Fire"),
      convertedEnergyCost = null,
    )
    copy(
      nameEn = "Charizard ex",
      attributes = (attributes as CardAttributes.Pokemon).copy(
        attacks = listOf(attack),
        translation = PokemonTranslation(attacks = listOf(TranslatedText(name = "Burning Darkness"))),
      ),
    )
  }
  private val other = testPokemonCard("sv3-26", "Charmeleon")
  private val key = charizard.key

  private val navigator = FakeNavigator(CardDetailScreen(charizard))
  private val catalog = FakeCatalogCardRepository()
  private val userCards = FakeUserCardRepository()
  private val favorites = FakeFavoriteRepository()
  private val decks = FakeUserDeckRepository()
  private val boosterPacks = FakeUserBoosterPackRepository()
  private val collection = FakeUserCollectionRepository()
  private val settings = FakeGameSettings()

  private fun presenter(
    cardImageLarge: String? = null,
    deckId: String? = null,
    packId: String? = null,
    catalog: CatalogCardRepository = this.catalog,
    decks: UserDeckRepository = this.decks,
    mode: CatalogMode = CatalogMode.Backend,
    card: Card = charizard,
  ) = CardDetailPresenter(
    navigator = navigator,
    screen = CardDetailScreen(card.key, card.name, cardImageLarge, deckId, packId),
    catalogCardRepository = catalog,
    userCardRepository = userCards,
    favoriteRepository = favorites,
    deckRepository = decks,
    boosterPackRepository = boosterPacks,
    collectionRepository = collection,
    gameDefinitions = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
    gameSettings = settings,
    catalogMode = mode,
    pricesPresenter = CardPricesPresenter(
      catalogCardRepository = catalog,
      catalogMode = mode,
      catalogStatusPresenter = catalogStatusPresenter(
        mode,
        FakeScrydexCredentialStore(),
        FakeDirectModeUsage(),
        FakeFatherTime(),
      ),
      fatherTime = FakeFatherTime(),
    ),
  )

  // region Loading the card

  @Test
  fun showsLoadingUntilTheCardArrives() = runTest {
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { awaitCancellation() }

    presenter().test {
      val state = awaitItem()

      assertThat(state.cardName).isEqualTo("Charizard")
      assertThat(state.cardImageUrl).isNull()
      assertThat(state.card).isEqualTo(LoadState.Loading)
      assertThat(state.related).isEmpty()
      assertThat(state.deckState).isNull()
      assertThat(state.collection).isEmpty()
      assertThat(state.isFavorite).isFalse()
      assertThat(state.uiMessage).isNull()
      cancelAndConsumeSettledItems(this@runTest).forEach { assertThat(it.card).isEqualTo(LoadState.Loading) }
    }

    assertThat(catalog.priceRefreshes).containsExactly(listOf(key))
    assertThat(catalog.pagedListings).isEmpty()
  }

  @Test
  fun aCardTheUserDoesNotHaveComesFromTheCatalog() = testSettled { state ->
    assertThat(state.card.dataOrNull).isEqualTo(charizard)
    assertThat(state.cardImageUrl).isEqualTo("base1-4-l")
  }

  @Test
  fun aCardTheUserHasOpensFromItsSnapshotWithoutARequest() {
    userCards.cards.value = listOf(charizard)

    testSettled(card = null) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertThat(state.cardImageUrl).isEqualTo("base1-4-l")
      assertNoRequestForTheCard()
    }
  }

  @Test
  fun aCardTheUserHasShowsWhatTheCatalogStoresOfIt() {
    userCards.cards.value = listOf(charizard.copy(attributes = CardAttributes.Unreadable))
    catalog.storedCards.value = listOf(charizard.stored())

    testSettled(card = null) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertNoRequestForTheCard()
    }
  }

  @Test
  fun aSnapshotIsShownOverACatalogCardThatCannotBeRead() {
    userCards.cards.value = listOf(charizard)
    catalog.storedCards.value = listOf(charizard.copy(attributes = CardAttributes.Unreadable).stored())

    testSettled(card = null) { state -> assertThat(state.card.dataOrNull).isEqualTo(charizard) }
  }

  @Test
  fun aSnapshotIsShownWhenTheCatalogCannotBeRead() {
    userCards.cards.value = listOf(charizard)
    val broken = object : CatalogCardRepository by catalog {
      override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> =
        flow { error("broken") }
    }

    testSettled(presenter(catalog = broken), card = null) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
    }
  }

  @Test
  fun prefersTheImageOfTheScreen() = testSettled(presenter(cardImageLarge = "from-screen")) { state ->
    assertThat(state.cardImageUrl).isEqualTo("from-screen")
  }

  @Test
  fun showsAnErrorWhenTheCardFailsToLoad() = runTest {
    val answer = CompletableDeferred<Result<Unit>>()
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = { answer.await() }

    presenter().test {
      assertThat(awaitSettledItem(this@runTest).card).isEqualTo(LoadState.Loading)

      answer.complete(Result.failure(IllegalStateException("failed to load")))

      val state = awaitSettledItem(this@runTest)
      assertThat(state.card).isEqualTo(LoadState.Error)
      assertThat(state.related).isEmpty()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun aCardThatIsNotStoredIsFetchedOnce() = runTest {
    catalog.priceRefresh.value = PriceRefresh.Automatic
    catalog.onRefreshPrices = {
      catalog.storedCards.value = listOf(charizard.stored())
      Result.success(Unit)
    }

    presenter().test {
      assertThat(awaitSettledItem(this@runTest).card.dataOrNull).isEqualTo(charizard)
      assertThat(catalog.priceRefreshes).containsExactly(listOf(key))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun followsTheCardTextSetting() {
    settings.cardTextMode = CardTextMode.Printed

    testSettled { state -> assertThat(state.textMode).isEqualTo(CardTextMode.Printed) }
  }

  // endregion

  // region Names and text in two languages

  @Test
  fun offersBothTextsOfATranslatedCard() = testSettled(presenter(card = japanese), japanese) { state ->
    assertThat(state.cardName).isEqualTo("リザードンex")
    assertThat(state.language).isEqualTo("ja")
    assertThat(state.textMode).isEqualTo(CardTextMode.English)
    assertThat(state.canSwitchText).isTrue()
    assertThat(state.isUntranslated).isFalse()
  }

  @Test
  fun offersBothTextsWhenOnlySomeAreTranslated() {
    val card = japanese.withAttributes {
      copy(
        attacks = attacks + attacks,
        translation = PokemonTranslation(attacks = listOf(null, TranslatedText(name = "Burning Darkness"))),
      )
    }

    testSettled(presenter(card = card), card) { state ->
      assertThat(state.canSwitchText).isTrue()
      assertThat(state.isUntranslated).isFalse()
    }
  }

  @Test
  fun saysThatACardHasNoTranslationInsteadOfOfferingOne() {
    val card = japanese.withAttributes { copy(translation = null) }

    testSettled(presenter(card = card), card) { state ->
      assertThat(state.canSwitchText).isFalse()
      assertThat(state.isUntranslated).isTrue()
    }
  }

  @Test
  fun anEnglishCardHasNothingToTranslate() = testSettled { state ->
    assertThat(state.canSwitchText).isFalse()
    assertThat(state.isUntranslated).isFalse()
  }

  @Test
  fun saysNothingAboutTheTranslationOfACardThatIsNotThereOrCannotBeRead() {
    val unreadable = japanese.copy(attributes = CardAttributes.Unreadable)

    listOf(null, unreadable).forEach { card ->
      testSettled(presenter(card = japanese), card) { state ->
        assertThat(state.canSwitchText).isFalse()
        assertThat(state.isUntranslated).isFalse()
      }
    }
  }

  @Test
  fun theChosenTextIsKept() {
    testEvents(
      CardDetailUiEvent.SwitchText(CardTextMode.Printed),
      presenter = presenter(card = japanese),
      card = japanese,
    ) { state ->
      assertThat(state.textMode).isEqualTo(CardTextMode.Printed)
      assertThat(state.canSwitchText).isTrue()
    }
    assertThat(settings.cardTextMode).isEqualTo(CardTextMode.Printed)

    testSettled(presenter(card = japanese), japanese) { state ->
      assertThat(state.textMode).isEqualTo(CardTextMode.Printed)
    }
  }

  /** Nothing here follows the languages that are switched on, because the card is the user's. */
  @Test
  fun aJapaneseCardInADeckOpensFromItsSnapshotWithoutTheCatalogAndWithJapaneseOff() {
    val noCatalog = object : CatalogCardRepository by catalog {
      override fun observeCards(keys: List<CardKey>): Flow<List<StoredCard>> = flow { error("no catalog") }
    }
    userCards.cards.value = listOf(japanese)
    decks.contents.value = contents(japanese.stack(2))
    settings.setLanguageEnabled(Game.Pokemon, "ja", true)
    settings.setLanguageEnabled(Game.Pokemon, "ja", false)

    testSettled(presenter(deckId = "deck", catalog = noCatalog, card = japanese), card = null) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(japanese)
      assertThat(state.deckState).isEqualTo(DeckState(2))
      assertThat(state.canSwitchText).isTrue()
      assertNoRequestForTheCard()
    }
  }

  // endregion

  // region Related cards

  @Test
  fun relatedRowsComeFromTheGame() = testSettled { state ->
    assertThat(state.related.map { it.label.key })
      .containsExactly(PokemonLabels.RELATED_SIMILAR, PokemonLabels.RELATED_EVOLVES_FROM)
    assertThat(catalog.pagedListings).containsExactly(
      search("Charizard", TextMatch.Mode.Contains),
      search("Charmeleon", TextMatch.Mode.Exact),
    )
  }

  @Test
  fun inDirectModeACardTheUserHasMakesNoRequestAtAll() {
    userCards.cards.value = listOf(charizard)

    testSettled(presenter(mode = CatalogMode.Direct), card = null) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertThat(state.related).isEmpty()
      assertNoRequestForTheCard()
      assertNoListingIsFetched()
    }
  }

  @Test
  fun inBackendModeACardTheUserHasFetchesOnlyItsTwoRows() {
    userCards.cards.value = listOf(charizard)

    testSettled(presenter(mode = CatalogMode.Backend), card = null) { state ->
      assertThat(state.related.size).isEqualTo(2)
      assertThat(catalog.pagedListings.size).isEqualTo(2)
      assertNoRequestForTheCard()
    }
  }

  @Test
  fun inDirectModeRowsShowWhatIsStored() {
    catalog.storedListedCards.value = listOf(charizard, other)

    testSettled(presenter(mode = CatalogMode.Direct)) { state ->
      assertThat(state.related.map { it.label.key })
        .containsExactly(PokemonLabels.RELATED_SIMILAR, PokemonLabels.RELATED_EVOLVES_FROM)
      assertNoListingIsFetched()
    }
  }

  @Test
  fun inDirectModeACatalogThatCannotBeReadHasNoRows() {
    val broken = object : CatalogCardRepository by catalog {
      override fun observeListedCards(listing: CardListing): Flow<List<Card>?> = flow { error("broken") }
    }

    testSettled(presenter(catalog = broken, mode = CatalogMode.Direct)) { state ->
      assertThat(state.card.dataOrNull).isEqualTo(charizard)
      assertThat(state.related).isEmpty()
    }
  }

  @Test
  fun aChangeToTheCardKeepsItsRows() = runTest {
    catalog.storedCards.value = listOf(charizard.stored())

    presenter().test {
      val before = awaitSettledItem(this@runTest).related

      catalog.storedCards.value = listOf(charizard.copy(rarity = "Rare").stored())

      assertThat(awaitSettledItem(this@runTest).related).isEqualTo(before)
      assertThat(catalog.pagedListings.size).isEqualTo(2)
      cancelAndIgnoreRemainingEvents()
    }
  }

  // endregion

  // region Deck, booster pack, collection and favorite state

  @Test
  fun showsTheCountInTheDeck() {
    decks.contents.value = contents(other.stack(1), charizard.stack(3))

    testSettled(presenter(deckId = "deck")) { state -> assertThat(state.deckState).isEqualTo(DeckState(3)) }
  }

  @Test
  fun showsZeroWhenTheCardIsNotInTheDeck() {
    decks.contents.value = contents(other.stack(1))

    testSettled(presenter(deckId = "deck")) { state -> assertThat(state.deckState).isEqualTo(DeckState(0)) }
  }

  @Test
  fun showsTheCountInTheBoosterPack() {
    boosterPacks.cards.value = listOf(charizard.stack(2))

    testSettled(presenter(packId = "pack")) { state -> assertThat(state.deckState).isEqualTo(DeckState(2)) }
  }

  @Test
  fun showsZeroWhenTheCardIsNotInTheBoosterPack() = testSettled(presenter(packId = "pack")) { state ->
    assertThat(state.deckState).isEqualTo(DeckState(0))
  }

  @Test
  fun offersEveryVariantOfTheCardAndKeepsOwnedOnesItNoLongerHas() {
    collection.variants.value = mapOf(key to listOf(owned("normal", 2), owned("shadowless", 1)))

    testSettled { state ->
      assertThat(state.collection).containsExactly(
        VariantCount("holofoil", 0, plainCount = 0, isOffered = true),
        VariantCount("normal", 2, plainCount = 2, isOffered = true),
        VariantCount("shadowless", 1, plainCount = 1, isOffered = false),
      )
    }
  }

  @Test
  fun countsGradedCopiesButDoesNotOfferToRemoveThem() {
    val time = Instant.fromEpochSeconds(0)
    val graded = CollectionEntry.Identity(key, "normal", gradeCompany = "PSA", grade = "10")
    val plain = owned("normal", 2)
    collection.variants.value = mapOf(
      key to listOf(plain.copy(entries = plain.entries + CollectionEntry("graded", graded, 1, time, time))),
    )

    testSettled { state ->
      assertThat(state.collection).containsExactly(
        VariantCount("holofoil", 0, plainCount = 0, isOffered = true),
        VariantCount("normal", 3, plainCount = 2, isOffered = true),
      )
    }
  }

  @Test
  fun showsOwnedCopiesWithoutTheCard() {
    collection.variants.value = mapOf(key to listOf(owned("normal", 2)))

    testSettled(card = null) { state ->
      assertThat(state.collection).containsExactly(VariantCount("normal", 2, plainCount = 2, isOffered = false))
    }
  }

  @Test
  fun showsWhetherTheCardIsAFavorite() {
    favorites.favorites.value = listOf(charizard)

    testSettled { state -> assertThat(state.isFavorite).isTrue() }
  }

  // endregion

  // region Events

  @Test
  fun theExpansionOfTheCardCanBeOpened() = testEvents(CardDetailUiEvent.OpenExpansion) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(ExpansionDetailScreen(charizard.expansion.key))
    assertNoRequestForTheCard()
  }

  /** Design 0006, section 2: a Japanese card's link to its expansion always opens. */
  @Test
  fun aJapaneseCardOpensItsJapaneseExpansionWithJapaneseOffInDirectModeWithoutARequest() = runTest {
    catalog.storedCards.value = listOf(japanese.stored())

    presenter(mode = CatalogMode.Direct, card = japanese).test {
      awaitSettledItem(this@runTest).eventSink(CardDetailUiEvent.OpenExpansion)

      val screen = navigator.awaitNextScreen() as ExpansionDetailScreen
      assertThat(screen.key).isEqualTo(japanese.expansion.key)
      assertThat(screen.key.language).isEqualTo("ja")
      cancelAndIgnoreRemainingEvents()
    }
    assertNoRequestForTheCard()
    assertNoListingIsFetched()
  }

  @Test
  fun thereIsNoExpansionToOpenBeforeTheCardIsThere() = testEvents(
    CardDetailUiEvent.OpenExpansion,
    card = null,
  ) {
    navigator.expectNoGoToEvents()
  }

  @Test
  fun navigateBackPops() = testEvents(CardDetailUiEvent.NavigateBack) {
    navigator.awaitPop()
    navigator.expectNoGoToEvents()
  }

  @Test
  fun clickingARelatedCardKeepsTheDeck() = testEvents(
    CardDetailUiEvent.CardClick(other),
    presenter = presenter(deckId = "deck"),
  ) {
    assertThat(navigator.awaitNextScreen()).isEqualTo(CardDetailScreen(other, deckId = "deck"))
  }

  @Test
  fun changingTheCountUpdatesTheDeck() = testEvents(
    CardDetailUiEvent.IncrementCount,
    CardDetailUiEvent.DecrementCount,
    presenter = presenter(deckId = "deck"),
  ) {
    assertThat(decks.invocations).containsExactly(
      DeckWrite.AddCards("deck", listOf(charizard.stack(1)), MAIN_BOARD),
      DeckWrite.RemoveCopies("deck", key, 1, MAIN_BOARD),
    )
    assertThat(boosterPacks.invocations).isEmpty()
  }

  @Test
  fun changingTheCountUpdatesTheBoosterPack() = testEvents(
    CardDetailUiEvent.IncrementCount,
    CardDetailUiEvent.DecrementCount,
    presenter = presenter(packId = "pack"),
  ) {
    assertThat(boosterPacks.invocations).containsExactly(
      PackWrite.AddCards("pack", listOf(charizard.stack(1))),
      PackWrite.RemoveCopies("pack", key, 1),
    )
    assertThat(decks.invocations).isEmpty()
  }

  @Test
  fun changingTheCollectionCountUpdatesTheVariant() = testEvents(
    CardDetailUiEvent.IncrementCollectionCount("holofoil"),
    CardDetailUiEvent.DecrementCollectionCount("normal"),
  ) {
    assertThat(collection.invocations).containsExactly(QuickAdd(key, "holofoil", 1), QuickRemove(key, "normal", 1))
  }

  @Test
  fun favoriteMarksAndUnmarksTheCard() {
    testEvents(CardDetailUiEvent.Favorite(true)) {
      assertThat(favorites.favorites.value).containsExactly(charizard)
    }
    testEvents(CardDetailUiEvent.Favorite(false)) {
      assertThat(favorites.favorites.value).isEmpty()
    }
  }

  @Test
  fun newDeckIsADraftWithTheCard() = testEvents(CardDetailUiEvent.NewDeck) {
    assertThat(decks.invocations).containsExactly(
      DeckWrite.CreateDraft(Game.Pokemon),
      DeckWrite.AddCards("draft-deck", listOf(charizard.stack(1)), MAIN_BOARD),
    )
    assertThat(navigator.awaitNextScreen()).isEqualTo(DeckBuilderScreen("draft-deck"))
  }

  @Test
  fun newBoosterPackIsADraftWithTheCard() = testEvents(CardDetailUiEvent.NewBoosterPack) {
    assertThat(boosterPacks.invocations).containsExactly(
      PackWrite.CreateDraft(Game.Pokemon),
      PackWrite.AddCards("draft-pack", listOf(charizard.stack(1))),
    )
    assertThat(navigator.awaitNextScreen()).isEqualTo(BoosterPackBuilderScreen("draft-pack"))
  }

  @Test
  fun addToDeckAddsTheCardAndShowsAMessage() = listOf("Deck", "", null).forEach { name ->
    decks.invocations.clear()
    testMessage(CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", name))) {
      assertThat(decks.invocations).containsExactly(
        DeckWrite.AddCards("deck", listOf(charizard.stack(1)), MAIN_BOARD),
      )
    }
  }

  @Test
  fun addToBoosterPackAddsTheCardAndShowsAMessage() = testMessage(
    CardDetailUiEvent.AddToBoosterPack(BoosterPackPickerScreen.Response.Pack("pack", "Pack")),
  ) {
    assertThat(boosterPacks.invocations).containsExactly(PackWrite.AddCards("pack", listOf(charizard.stack(1))))
  }

  @Test
  fun aShownMessageIsCleared() = runTest {
    catalog.storedCards.value = listOf(charizard.stored())

    presenter().test {
      awaitSettledItem(this@runTest).eventSink(
        CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck")),
      )
      val state = awaitSettledItem(this@runTest)
      state.eventSink(CardDetailUiEvent.ClearUiMessage(state.uiMessage!!.id))

      assertThat(awaitSettledItem(this@runTest).uiMessage).isNull()
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun doesNotSayThatTheCardWasAddedWhenItWasNot() {
    decks.exists = false
    boosterPacks.exists = false

    testEvents(
      CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("gone", "Deck")),
      CardDetailUiEvent.AddToBoosterPack(BoosterPackPickerScreen.Response.Pack("gone", "Pack")),
    ) { state -> assertThat(state.uiMessage).isNull() }
  }

  @Test
  fun aRefusedWriteDoesNotEndTheApp() {
    val refusing = object : UserDeckRepository by decks {
      override suspend fun addCards(
        deckId: String,
        cards: List<Stacked<Card>>,
        board: String,
      ): Boolean = error("The user's data is being deleted")
    }

    testEvents(
      CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck")),
      CardDetailUiEvent.NewDeck,
      presenter = presenter(decks = refusing),
    ) { state ->
      assertThat(state.uiMessage).isNull()
      navigator.expectNoGoToEvents()
    }
  }

  @Test
  fun nothingIsAddedBeforeTheCardHasLoaded() = testEvents(
    CardDetailUiEvent.Favorite(true),
    CardDetailUiEvent.IncrementCount,
    CardDetailUiEvent.IncrementCollectionCount("holofoil"),
    CardDetailUiEvent.AddToDeck(DeckPickerScreen.Response.Deck("deck", "Deck")),
    CardDetailUiEvent.AddToBoosterPack(BoosterPackPickerScreen.Response.Pack("pack", "Pack")),
    CardDetailUiEvent.NewDeck,
    CardDetailUiEvent.NewBoosterPack,
    presenter = presenter(deckId = "deck"),
    card = null,
  ) {
    assertThat(favorites.favorites.value).isEmpty()
    assertThat(decks.invocations).isEmpty()
    assertThat(boosterPacks.invocations).isEmpty()
    assertThat(collection.invocations).isEmpty()
    navigator.expectNoGoToEvents()
  }

  // endregion

  private fun Card.withAttributes(change: CardAttributes.Pokemon.() -> CardAttributes.Pokemon) =
    copy(attributes = (attributes as CardAttributes.Pokemon).change())

  private fun Card.stored() = StoredCard(this, Freshness(Instant.fromEpochSeconds(0), 1.days), prices = null)

  private fun contents(vararg cards: Stacked<Card>) =
    DeckContents(Game.Pokemon, format = null, cards = mapOf(MAIN_BOARD to cards.toList()))

  private fun owned(variant: String, count: Int): CollectedVariant {
    val time = Instant.fromEpochSeconds(0)
    val entry = CollectionEntry(variant, CollectionEntry.Identity(key, variant), count, time, time)
    return CollectedVariant(variant, isRecognized = true, entries = listOf(entry))
  }

  private fun search(text: String, mode: TextMatch.Mode): CardListing =
    CardListing.Search(Game.Pokemon, "en", CardQuery(text = TextMatch(text, mode)))

  private fun assertNoRequestForTheCard() {
    assertThat(catalog.priceRefreshes).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
  }

  private fun assertNoListingIsFetched() {
    assertThat(catalog.pagedListings).isEmpty()
    assertThat(catalog.nextPages).isEmpty()
  }

  /** Passes [assertions] the state that [presenter] settles on, with [card] in the catalog. */
  private fun testSettled(
    presenter: CardDetailPresenter = presenter(),
    card: Card? = charizard,
    assertions: (CardDetailUiState) -> Unit,
  ) = runTest {
    card?.let { catalog.storedCards.value = listOf(it.stored()) }

    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  /** Sends [events] to the settled state, then passes [assertions] the state after them. */
  private fun testEvents(
    vararg events: CardDetailUiEvent,
    presenter: CardDetailPresenter = presenter(),
    card: Card? = charizard,
    assertions: suspend (CardDetailUiState) -> Unit,
  ) = runTest {
    card?.let { catalog.storedCards.value = listOf(it.stored()) }

    presenter.test {
      val state = awaitSettledItem(this@runTest)
      events.forEach { event ->
        state.eventSink(event)
        advanceUntilIdle()
      }
      assertions(cancelAndConsumeSettledItems(this@runTest).lastOrNull() ?: state)
    }
  }

  private fun testMessage(event: CardDetailUiEvent, assertions: () -> Unit) = testEvents(event) { state ->
    assertions()
    navigator.expectNoGoToEvents()
    assertThat(state.card).isInstanceOf<LoadState.Loaded<*>>()
    assertThat(state.uiMessage).isNotNull()
  }
}
