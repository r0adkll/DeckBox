package app.deckbox.ui.collection.cardeditor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CollectionEntry
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.collection.api.user.CollectedVariant
import app.deckbox.features.collection.api.user.UserCollectionRepository
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Close
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Decrement
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Increment
import app.deckbox.ui.collection.cardeditor.CardCollectionEditorUiEvent.Retry
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@CircuitInject(CardCollectionEditorScreen::class, UiScope::class)
@Inject
class CardCollectionEditorPresenter(
  private val navigator: Navigator,
  private val screen: CardCollectionEditorScreen,
  private val catalogCardRepository: CatalogCardRepository,
  private val userCardRepository: UserCardRepository,
  private val collectionRepository: UserCollectionRepository,
) : Presenter<CardCollectionEditorUiState> {

  @Composable
  override fun present(): CardCollectionEditorUiState {
    val coroutineScope = rememberCoroutineScope()

    var attempt by rememberRetained { mutableIntStateOf(0) }
    val (cardLoadState, collected) = key(attempt) {
      val card by rememberRetained { loadCard() }.collectAsRetainedState(LoadState.Loading)
      // Loading until it is read, so that the counts never show as zero first
      val collected by rememberRetained { loadCollected() }.collectAsRetainedState(LoadState.Loading)
      card to collected
    }

    val card = cardLoadState.dataOrNull

    return CardCollectionEditorUiState(
      card = card,
      variants = variantsOf(cardLoadState, collected),
      totalCount = collected.dataOrNull.orEmpty().sumOf { it.count },
    ) { event ->
      when (event) {
        Close -> navigator.pop()
        Retry -> attempt++
        is Increment -> if (card != null) {
          coroutineScope.launch { collectionRepository.quickAdd(card, event.variant) }
        }
        is Decrement -> coroutineScope.launch { collectionRepository.quickRemove(screen.key, event.variant) }
      }
    }
  }

  private fun variantsOf(
    card: LoadState<out Card>,
    collected: LoadState<out List<CollectedVariant>>,
  ): LoadState<out List<VariantCount>> = when {
    card is LoadState.Error || collected is LoadState.Error -> LoadState.Error
    card is LoadState.Loaded && collected is LoadState.Loaded -> LoadState.Loaded(card.data.counts(collected.data))
    else -> LoadState.Loading
  }

  private fun loadCollected(): Flow<LoadState<out List<CollectedVariant>>> = collectionRepository.observeCard(
    screen.key,
  )
    .map<List<CollectedVariant>, LoadState<out List<CollectedVariant>>> { LoadState.Loaded(it) }
    .catch { e ->
      bark("CardCollectionEditor", LogPriority.ERROR, throwable = e) { "Could not read the collection" }
      emit(LoadState.Error)
    }

  /** The card, from what is stored. It makes a request only if nothing is. */
  private fun loadCard(): Flow<LoadState<out Card>> = flow<LoadState<out Card>> {
    val stored = observeStoredCard()
    // The editor shows no prices, so it must not use this for a stored card, whose prices it may refresh
    if (stored.first() == null) catalogCardRepository.observeCard(screen.key).first()
    emitAll(stored.filterNotNull().map { LoadState.Loaded(it) })
  }.catch { e ->
    bark("CardCollectionEditor", LogPriority.ERROR, throwable = e) { "Could not load the card" }
    emit(LoadState.Error)
  }

  /** The user's snapshot, or the catalog's card if there is none or this build cannot read it. */
  private fun observeStoredCard(): Flow<Card?> = combine(
    userCardRepository.observeCard(screen.key),
    catalogCardRepository.observeCards(listOf(screen.key)),
  ) { snapshot, stored ->
    val cards = listOfNotNull(snapshot, stored.firstOrNull()?.card)
    cards.firstOrNull { it.attributes != CardAttributes.Unreadable } ?: cards.firstOrNull()
  }
}

/**
 * The card's variants, whether or not the user owns them, then the unrecognized ones that the user does. Design 0004,
 * section 5.
 */
private fun Card.counts(collected: List<CollectedVariant>): List<VariantCount> {
  val offered = variants.map { it.name }
  val byName = collected.associateBy { it.name }
  return (offered + byName.keys).distinct().map { name ->
    val entries = byName[name]?.entries.orEmpty()
    VariantCount(
      name = name,
      count = entries.sumOf { it.count },
      plainCount = entries.filter { it.identity.isPlain }.sumOf { it.count },
      isOffered = name in offered,
    )
  }
}

private val CollectionEntry.Identity.isPlain: Boolean get() = condition == null && grade == null
