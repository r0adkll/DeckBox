package app.deckbox.features.cards.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.deckbox.common.compose.message.UiMessageManager
import app.deckbox.common.compose.message.showUiMessage
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.model.Card
import app.deckbox.core.model.CollectionCount
import app.deckbox.core.model.SearchFilter
import app.deckbox.core.model.SuperType
import app.deckbox.features.boosterpacks.api.BoosterPackRepository
import app.deckbox.features.cards.api.CardRepository
import app.deckbox.features.cards.api.model.CardQuery
import app.deckbox.features.cards.api.model.OrderByReleaseDate
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.collection.api.CollectionRepository
import app.deckbox.features.decks.api.builder.DeckBuilderRepository
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val DefaultIncrementAmount = 1
private const val DefaultDecrementAmount = -1

@CircuitInject(CardDetailScreen::class, UiScope::class)
@Inject
class CardDetailPresenter(
  private val navigator: Navigator,
  private val screen: CardDetailScreen,
  private val repository: CardRepository,
  private val deckBuilderRepository: DeckBuilderRepository,
  private val boosterPackRepository: BoosterPackRepository,
  private val collectionRepository: CollectionRepository,
) : Presenter<CardDetailUiState> {

  /** The old repositories know only the bare id. #440 removes this. */
  private val cardId: String get() = screen.key.id

  @Composable
  override fun present(): CardDetailUiState {
    val coroutineScope = rememberCoroutineScope()

    val uiMessageManager = remember { UiMessageManager() }
    val message by uiMessageManager.message.collectAsState(null)

    val cardLoadState by loadCard(cardId)

    // If we have passed a deck session id, then we should observe
    // this card in that deck to monitor its count
    val deckState by rememberRetained {
      observeCountForCard()
    }.collectAsRetainedState(null)

    val collectionCount by rememberRetained {
      collectionRepository.observeCollectionForCard(cardId)
    }.collectAsRetainedState(CollectionCount(cardId))

    val similarCards by loadSimilarCards(cardLoadState)
    val evolvesFrom by loadEvolvesFrom(cardLoadState)
    val evolvesTo by loadEvolvesTo(cardLoadState)

    val isFavorite by rememberRetained {
      repository.observeFavorite(cardId)
    }.collectAsRetainedState(false)

    return CardDetailUiState(
      game = screen.key.game,
      cardName = screen.cardName,
      cardImageUrl = screen.cardImageLarge ?: cardLoadState.dataOrNull?.image?.large,
      card = cardLoadState,
      similar = similarCards,
      evolvesFrom = evolvesFrom,
      evolvesTo = evolvesTo,
      deckState = deckState,
      collectionCount = collectionCount,
      isFavorite = isFavorite,
      uiMessage = message,
    ) { event ->
      when (event) {
        CardDetailUiEvent.NavigateBack -> navigator.pop()
        is CardDetailUiEvent.OpenUrl -> navigator.goTo(UrlScreen(event.url))
        CardDetailUiEvent.DecrementCount -> {
          screen.deckId?.let { deckId ->
            deckBuilderRepository.decrementCard(deckId, cardId)
          }
          screen.packId?.let { packId ->
            boosterPackRepository.decrementCard(packId, cardId)
          }
        }
        CardDetailUiEvent.IncrementCount -> {
          screen.deckId?.let { deckId ->
            deckBuilderRepository.incrementCard(deckId, cardId)
          }
          screen.packId?.let { packId ->
            boosterPackRepository.incrementCard(packId, cardId)
          }
        }

        is CardDetailUiEvent.IncrementCollectionCount -> {
          coroutineScope.launch {
            incrementCountFor(event.variant, DefaultIncrementAmount)
          }
        }
        is CardDetailUiEvent.DecrementCollectionCount -> {
          coroutineScope.launch {
            incrementCountFor(event.variant, DefaultDecrementAmount)
          }
        }

        is CardDetailUiEvent.Favorite -> {
          coroutineScope.launch {
            repository.favorite(cardId, event.value)
          }
        }

        is CardDetailUiEvent.CardClick -> {
          navigator.goTo(
            CardDetailScreen(
              card = event.card,
              deckId = screen.deckId,
              packId = screen.packId,
            ),
          )
        }

        is CardDetailUiEvent.AddToDeck -> {
          deckBuilderRepository.incrementCard(event.deck.id, cardId)
          uiMessageManager.showUiMessage(coroutineScope) {
            event.deck.name?.takeIf { it.isNotBlank() }
              ?.let { name -> stringResource(Res.string.card_detail_added_to_deck, name) }
              ?: stringResource(Res.string.card_detail_added_to_deck_no_name)
          }
        }

        is CardDetailUiEvent.AddToBoosterPack -> {
          boosterPackRepository.incrementCard(event.boosterPack.id, cardId)
          uiMessageManager.showUiMessage(coroutineScope) {
            event.boosterPack.name?.takeIf { it.isNotBlank() }
              ?.let { name -> stringResource(Res.string.card_detail_added_to_booster_pack, name) }
              ?: stringResource(Res.string.card_detail_added_to_booster_pack_no_name)
          }
        }

        CardDetailUiEvent.NewDeck -> {
          val sessionId = deckBuilderRepository.createSession()
          deckBuilderRepository.incrementCard(sessionId, cardId)
          navigator.goTo(DeckBuilderScreen(sessionId))
        }
        CardDetailUiEvent.NewBoosterPack -> {
          val sessionId = boosterPackRepository.createSession()
          boosterPackRepository.incrementCard(sessionId, cardId)
          navigator.goTo(BoosterPackBuilderScreen(sessionId))
        }

        is CardDetailUiEvent.ClearUiMessage -> {
          coroutineScope.launch {
            uiMessageManager.clearMessage(event.id)
          }
        }
      }
    }
  }

  @Composable
  private fun loadCard(id: String): State<LoadState<out Card>> {
    return rememberRetained {
      flow<LoadState<out Card>> {
        val card = repository.getCard(id)
        emit(
          card?.let { LoadState.Loaded(card) }
            ?: LoadState.Error,
        )
      }.catch {
        emit(LoadState.Error)
      }
    }.collectAsRetainedState(LoadState.Loading)
  }

  @Composable
  private fun loadSimilarCards(loadState: LoadState<out Card>): State<LoadState<out List<Card>>> {
    return loadQueryState(loadState) { card ->
      val cleanName = card.name.replace(CleanNameRegex, "")
      CardQuery(
        orderBy = OrderByReleaseDate,
        queryOverride = "name:\"$cleanName\" -id:${card.id}",
      )
    }
  }

  @Composable
  private fun loadEvolvesFrom(loadState: LoadState<out Card>): State<LoadState<out List<Card>>> {
    return loadQueryState(
      loadState = loadState,
      predicate = { it.evolvesFrom != null },
    ) { card ->
      CardQuery(
        query = "\"${card.evolvesFrom!!}\"",
        orderBy = OrderByReleaseDate,
      )
    }
  }

  @Composable
  private fun loadEvolvesTo(loadState: LoadState<out Card>): State<LoadState<out List<Card>>> {
    return loadQueryState(
      loadState = loadState,
      predicate = { it.supertype == SuperType.POKEMON },
    ) { card ->
      CardQuery(
        orderBy = OrderByReleaseDate,
        filter = SearchFilter(
          evolvesFrom = card.name,
        ),
      )
    }
  }

  @Composable
  private fun loadQueryState(
    loadState: LoadState<out Card>,
    predicate: (Card) -> Boolean = { true },
    queryBuilder: (Card) -> CardQuery,
  ): State<LoadState<out List<Card>>> {
    return rememberRetained(loadState) {
      loadState.dataOrNull?.let { card ->
        if (predicate(card)) {
          val query = queryBuilder(card)
          flow<LoadState<out List<Card>>> {
            val cards = repository.getCards(query)
              .sortedByDescending { it.expansion.releaseDate }
            emit(LoadState.Loaded(cards))
          }.catch {
            emit(LoadState.Error)
          }
        } else {
          flowOf(LoadState.Loaded(emptyList()))
        }
      } ?: if (loadState is LoadState.Error) flowOf(LoadState.Error) else emptyFlow()
    }.collectAsRetainedState(LoadState.Loading)
  }

  private fun observeCountForCard(): Flow<DeckState?> {
    return when {
      screen.deckId != null -> repository.observeCardsForDeck(screen.deckId!!)
        .map {
          it.find { it.card.id == cardId }
            ?.let { DeckState(it.count) }
            ?: DeckState(0)
        }
      screen.packId != null -> repository.observeCardsForBoosterPack(screen.packId!!)
        .map {
          it.find { it.card.id == cardId }
            ?.let { DeckState(it.count) }
            ?: DeckState(0)
        }
      else -> flowOf(null)
    }
  }

  private suspend fun incrementCountFor(variant: Card.Variant, amount: Int) {
    collectionRepository.incrementCounts(
      cardId = cardId,
      normal = variant.amountIf(Card.Variant.Normal, amount),
      holofoil = variant.amountIf(Card.Variant.Holofoil, amount),
      reverseHolofoil = variant.amountIf(Card.Variant.ReverseHolofoil, amount),
      firstEditionNormal = variant.amountIf(Card.Variant.FirstEditionNormal, amount),
      firstEditionHolofoil = variant.amountIf(Card.Variant.FirstEditionHolofoil, amount),
    )
  }
}

private val CleanNameRegex by lazy {
  "\\s*\\(.*\\)".toRegex()
}
