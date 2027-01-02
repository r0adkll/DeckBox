package app.deckbox.features.cards.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.paging.LoadState as PagingLoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.filter
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.common.compose.message.UiMessageManager
import app.deckbox.common.compose.message.showUiMessage
import app.deckbox.common.compose.rememberRetainedCoroutineScope
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.Stacked
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Label
import app.deckbox.network.direct.CreditCosts
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import deckbox.features.cards.ui.generated.resources.Res
import deckbox.features.cards.ui.generated.resources.card_detail_added_to_booster_pack
import deckbox.features.cards.ui.generated.resources.card_detail_added_to_booster_pack_no_name
import deckbox.features.cards.ui.generated.resources.card_detail_added_to_deck
import deckbox.features.cards.ui.generated.resources.card_detail_added_to_deck_no_name
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@CircuitInject(CardDetailScreen::class, UiScope::class)
@Inject
class CardDetailPresenter(
  private val navigator: Navigator,
  private val screen: CardDetailScreen,
  private val catalogCardRepository: CatalogCardRepository,
  private val userCardRepository: UserCardRepository,
  private val favoriteRepository: FavoriteRepository,
  private val deckRepository: UserDeckRepository,
  private val boosterPackRepository: UserBoosterPackRepository,
  private val collectionRepository: UserCollectionRepository,
  private val gameDefinitions: GameDefinitions,
  private val gameSettings: GameSettings,
  private val catalogMode: CatalogMode,
  private val pricesPresenter: CardPricesPresenter,
) : Presenter<CardDetailUiState> {

  private val cardKey get() = screen.key

  @Composable
  override fun present(): CardDetailUiState {
    val coroutineScope = rememberCoroutineScope()

    val uiMessageManager = remember { UiMessageManager() }
    val message by uiMessageManager.message.collectAsState(null)

    val knownCard by rememberRetained { observeKnownCard() }.collectAsRetainedState(null)
    val prices = pricesPresenter.present(cardKey, knownCard, isOpened = !screen.isSwipedTo)
    val card = knownCard?.card
    val cardLoadState = remember(card, prices.isFetching) {
      when {
        card != null -> LoadState.Loaded(card)
        prices.isFetching -> LoadState.Loading
        else -> LoadState.Error
      }
    }

    // If we have passed a deck or booster pack id, then we should observe this card in it to monitor its count
    val deckState by rememberRetained { observeCountForCard() }.collectAsRetainedState(null)

    val collected by rememberRetained {
      collectionRepository.observeCard(cardKey)
    }.collectAsRetainedState(emptyList())

    val isFavorite by rememberRetained {
      favoriteRepository.observeIsFavorite(cardKey)
    }.collectAsRetainedState(false)

    val textMode by remember { gameSettings.observeCardTextMode() }.collectAsState()

    val related = relatedRows(
      card = card,
      isStoredOnly = catalogMode == CatalogMode.Direct || prices.catalog.blocked != null,
      catalog = prices.catalog,
    )

    return CardDetailUiState(
      game = cardKey.game,
      cardName = screen.cardName,
      language = cardKey.language,
      cardImageUrl = screen.cardImageLarge ?: card?.frontImage?.large,
      card = cardLoadState,
      textMode = textMode,
      canSwitchText = card.canSwitchText,
      isUntranslated = card.isUntranslated,
      prices = prices.state,
      catalog = prices.catalog,
      deckState = deckState,
      collection = remember(card, collected) { variantCounts(card, collected) },
      isFavorite = isFavorite,
      related = related.rows,
      relatedBlocked = related.blocked.takeUnless { prices.state.saysWhyBlocked },
      uiMessage = message,
    ) { event ->
      when (event) {
        CardDetailUiEvent.NavigateBack -> navigator.pop()

        // In every language, whatever is switched on (design 0006, section 2). Nothing is fetched for it until it opens
        CardDetailUiEvent.OpenExpansion -> if (card != null) {
          navigator.goTo(ExpansionDetailScreen(card.expansion.key))
        }

        CardDetailUiEvent.DecrementCount -> coroutineScope.launchWrite {
          screen.deckId?.let { deckRepository.removeCopies(it, cardKey) }
          screen.packId?.let { boosterPackRepository.removeCopies(it, cardKey) }
        }

        CardDetailUiEvent.IncrementCount -> coroutineScope.launchWrite {
          if (card == null) return@launchWrite
          screen.deckId?.let { deckRepository.addCards(it, listOf(Stacked(card))) }
          screen.packId?.let { boosterPackRepository.addCards(it, listOf(Stacked(card))) }
        }

        is CardDetailUiEvent.IncrementCollectionCount -> coroutineScope.launchWrite {
          if (card != null) collectionRepository.quickAdd(card, event.variant)
        }

        is CardDetailUiEvent.DecrementCollectionCount -> coroutineScope.launchWrite {
          collectionRepository.quickRemove(cardKey, event.variant)
        }

        is CardDetailUiEvent.SelectVariant -> prices.onSelectVariant(event.name)

        CardDetailUiEvent.RetryPrices, CardDetailUiEvent.RefreshPrices -> prices.onFetch()

        CardDetailUiEvent.OpenDirectModeSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))

        is CardDetailUiEvent.LoadRelated -> related.onLoad(event.query)

        is CardDetailUiEvent.SwitchText -> gameSettings.cardTextMode = event.mode

        is CardDetailUiEvent.Favorite -> coroutineScope.launchWrite {
          if (!event.value) {
            favoriteRepository.remove(cardKey)
          } else if (card != null) {
            favoriteRepository.add(card)
          }
        }

        is CardDetailUiEvent.CardClick -> navigator.goTo(
          CardDetailScreen(
            card = event.card,
            deckId = screen.deckId,
            packId = screen.packId,
          ),
        )

        is CardDetailUiEvent.AddToDeck -> coroutineScope.launchWrite {
          if (card == null) return@launchWrite
          if (!deckRepository.addCards(event.deck.id, listOf(Stacked(card)))) {
            bark(LogPriority.WARN) { "There is no deck ${event.deck.id} to add ${cardKey.value} to" }
            return@launchWrite
          }
          uiMessageManager.showUiMessage(coroutineScope) {
            event.deck.name?.takeIf { it.isNotBlank() }
              ?.let { name -> stringResource(Res.string.card_detail_added_to_deck, name) }
              ?: stringResource(Res.string.card_detail_added_to_deck_no_name)
          }
        }

        is CardDetailUiEvent.AddToBoosterPack -> coroutineScope.launchWrite {
          if (card == null) return@launchWrite
          if (!boosterPackRepository.addCards(event.boosterPack.id, listOf(Stacked(card)))) {
            bark(LogPriority.WARN) { "There is no booster pack ${event.boosterPack.id} to add ${cardKey.value} to" }
            return@launchWrite
          }
          uiMessageManager.showUiMessage(coroutineScope) {
            event.boosterPack.name?.takeIf { it.isNotBlank() }
              ?.let { name -> stringResource(Res.string.card_detail_added_to_booster_pack, name) }
              ?: stringResource(Res.string.card_detail_added_to_booster_pack_no_name)
          }
        }

        CardDetailUiEvent.NewDeck -> coroutineScope.launchWrite {
          if (card == null) return@launchWrite
          val deckId = deckRepository.createDraft(cardKey.game)
          deckRepository.addCards(deckId, listOf(Stacked(card)))
          navigator.goTo(DeckBuilderScreen(deckId))
        }

        CardDetailUiEvent.NewBoosterPack -> coroutineScope.launchWrite {
          if (card == null) return@launchWrite
          val packId = boosterPackRepository.createDraft(cardKey.game)
          boosterPackRepository.addCards(packId, listOf(Stacked(card)))
          navigator.goTo(BoosterPackBuilderScreen(packId))
        }

        is CardDetailUiEvent.ClearUiMessage -> {
          coroutineScope.launch {
            uiMessageManager.clearMessage(event.id)
          }
        }
      }
    }
  }

  /**
   * What is stored of the card. Never makes a request: [CardPricesPresenter] does, when there is a reason to.
   *
   * The user's snapshot has to show even if the catalog is wiped or broken. Design 0001, section 5.2.
   */
  private fun observeKnownCard(): Flow<KnownCard> = combine(
    userCardRepository.observeCard(cardKey).orNullOnFailure("the user's cards"),
    catalogCardRepository.observeCards(listOf(cardKey))
      .map<List<StoredCard>, StoredCard?> { it.singleOrNull() }
      .orNullOnFailure("the catalog"),
    ::KnownCard,
  )

  private fun <T> Flow<T?>.orNullOnFailure(source: String): Flow<T?> = catch { e ->
    bark(LogPriority.WARN, throwable = e) { "Could not read ${cardKey.value} from $source" }
    emit(null)
  }

  private fun observeCountForCard(): Flow<DeckState?> {
    val cards = when {
      screen.deckId != null -> deckRepository.observeContents(screen.deckId!!)
        .map { it?.cards?.get(MAIN_BOARD).orEmpty() }
      screen.packId != null -> boosterPackRepository.observeCards(screen.packId!!)
      else -> return flowOf(null)
    }
    return cards.map { stacks -> DeckState(stacks.find { it.card.key == cardKey }?.count ?: 0) }
  }

  /**
   * The related rows of [card], and what a tap on the offer of one does.
   *
   * @param isStoredOnly whether the rows show only what is stored, because fetching them would spend credits that the
   * user did not ask for, or nothing can be fetched
   * @param catalog why nothing can be fetched, and where a tap forgets what failed
   */
  @Composable
  private fun relatedRows(card: Card?, isStoredOnly: Boolean, catalog: CatalogStatus): RelatedRows {
    val blocked = catalog.blocked
    val isBlocked = blocked != null
    val related = remember(card) { card?.let { gameDefinitions[it.game]?.related(it) }.orEmpty() }

    // Retained with its scope, so that a search goes on while another screen is shown and is never sent twice
    val scope = rememberRetainedCoroutineScope()
    var searches by rememberRetained { mutableStateOf(emptyMap<CardQuery, Search>()) }
    // After a block the offer starts over: what failed before it says nothing about the next try
    LaunchedEffect(isBlocked) {
      if (isBlocked) searches = searches.filterValues { it == Search.Running }
    }

    var isLeftOut = false
    val rows = related.mapNotNull { row ->
      key(row) {
        val listing = CardListing.Search(cardKey.game, cardKey.language, row.query)
        if (isStoredOnly) {
          val stored = rememberRetained { observeStoredRow(row.label, listing) }.collectAsRetainedState(null).value
          val search = searches[row.query]
          when {
            // Not read yet, or it cannot be read. Nothing is offered that may be stored
            stored == null -> null
            stored.cards != null -> stored.cards
            catalogMode == CatalogMode.Backend -> null
            // A running search can itself reach the limit, and still shows its progress
            isBlocked && search != Search.Running -> {
              isLeftOut = true
              null
            }
            else -> RelatedRow.NotLoaded(
              label = row.label,
              query = row.query,
              subject = row.query.text?.text,
              language = cardKey.language,
              credits = CreditCosts.SEARCH_PAGE,
              isLoading = search == Search.Running,
              hasFailed = search is Search.Failed,
            )
          }
        } else {
          rememberRetained {
            // A query cannot leave out the card it is about
            val cards = catalogCardRepository.pageCards(listing).map { page -> page.filter { it.key != cardKey } }
            RelatedRow.Cards(row.label, row.query, cards)
          }
        }
      }
    }

    return RelatedRows(rows, blocked.takeIf { isLeftOut }) { query ->
      val last = searches[query]
      if (last == Search.Running) return@RelatedRows
      (last as? Search.Failed)?.let { catalog.forget(it.failure) }
      searches = searches + (query to Search.Running)
      scope.launch {
        // Carried out even if the screen is closed, and not sent if the row is stored by now
        val listing = CardListing.Search(cardKey.game, cardKey.language, query)
        askedByUser { catalogCardRepository.fetchNextPage(listing, after = null) }
          .onSuccess { searches = searches - query }
          .onFailure { e ->
            bark(LogPriority.WARN, throwable = e) { "Could not load the cards related to ${cardKey.value}" }
            searches = searches + (query to Search.Failed(e))
          }
      }
    }
  }

  /** What is stored of the row of [listing]. Never makes a request. */
  private fun observeStoredRow(label: Label, listing: CardListing.Search): Flow<StoredRow?> =
    catalogCardRepository.observeListedCards(listing)
      .map<List<Card>?, StoredRow?> { cards ->
        StoredRow(
          cards?.let { stored ->
            RelatedRow.Cards(label, listing.query, flowOf(loadedPage(stored.filter { it.key != cardKey })))
          },
        )
      }
      .catch { e ->
        bark(LogPriority.WARN, throwable = e) { "Could not read the cards related to ${cardKey.value}" }
        emit(null)
      }

  /** A write can be refused, such as while the user's data is being deleted. That must not end the app. */
  private fun CoroutineScope.launchWrite(write: suspend () -> Unit) {
    launch {
      try {
        write()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        bark("CardDetail", LogPriority.WARN, throwable = e) { "Could not change the user's ${cardKey.value}" }
      }
    }
  }
}

/** A list that has loaded whole. Without the states Paging would leave it loading when it is empty. */
private fun loadedPage(cards: List<Card>): PagingData<Card> {
  val loaded = PagingLoadState.NotLoading(endOfPaginationReached = true)
  return PagingData.from(cards, sourceLoadStates = LoadStates(loaded, loaded, loaded))
}

private val Card?.isForeign: Boolean get() = this != null && language != GameSettings.ENGLISH

private val Card?.canSwitchText: Boolean get() = isForeign && this?.attributes?.hasTranslation == true

/** False for a card this build cannot read, because nothing is known about its translation. */
private val Card?.isUntranslated: Boolean
  get() = isForeign && !canSwitchText && this?.attributes != CardAttributes.Unreadable

/** The variants of [card] in its order, whether owned or not, then those owned that it does not have. */
private fun variantCounts(card: Card?, collected: List<CollectedVariant>): List<VariantCount> {
  val offered = card?.variants.orEmpty().map { it.name }
  val byName = collected.associateBy { it.name }
  return (offered + byName.keys).distinct().map { name ->
    val entries = byName[name]?.entries.orEmpty()
    VariantCount(
      name = name,
      count = entries.sumOf { it.count },
      plainCount = entries.filter { it.identity.condition == null && it.identity.grade == null }.sumOf { it.count },
      isOffered = name in offered,
    )
  }
}

private class RelatedRows(
  val rows: List<RelatedRow>,
  val blocked: CatalogNotice.Blocked?,
  val onLoad: (CardQuery) -> Unit,
)

/** @property cards null while the row is not stored */
private class StoredRow(val cards: RelatedRow.Cards?)

/** A search that the user asked for, until it succeeds. */
private sealed interface Search {
  data object Running : Search
  class Failed(val failure: Throwable) : Search
}
