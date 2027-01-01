package app.deckbox.features.cards.ui.pager

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.deckbox.core.cards.Card
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.core.model.Expansion
import app.deckbox.core.util.sortCards
import app.deckbox.expansions.ExpansionsRepository
import app.deckbox.features.cards.api.CardRepository
import app.deckbox.features.cards.api.ExpansionCardRepository
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.key
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.games.api.GameDefinitions
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow

@CircuitInject(CardDetailPagerScreen::class, UiScope::class)
@Inject
class CardDetailPagerPresenter(
  private val navigator: Navigator,
  private val screen: CardDetailPagerScreen,
  private val cardRepository: CardRepository,
  private val expansionRepository: ExpansionsRepository,
  private val expansionCardRepository: ExpansionCardRepository,
  private val deckRepository: UserDeckRepository,
  private val games: GameDefinitions,
) : Presenter<CardDetailPagerUiState> {

  @Composable
  override fun present(): CardDetailPagerUiState {
    val detailPage = cardDetailPageForScreen(screen.pagedCards)

    return CardDetailPagerUiState(
      navigator = navigator,
      detailPage = detailPage,
    ) { event ->
      when (event) {
        CardDetailPagerUiEvent.NavigateBack -> navigator.pop()
      }
    }
  }

  @Composable
  private fun cardDetailPageForScreen(
    pagedCards: PagedCards,
  ): CardDetailPage {
    return when (pagedCards) {
      is PagedCards.AsList -> detailPageFromList(pagedCards)
      is PagedCards.AsDeck -> detailPageFromDeck(pagedCards)
      is PagedCards.AsBoosterPack -> detailPageFromBoosterPack(pagedCards)
      is PagedCards.AsExpansion -> detailPageFromExpansion(pagedCards)
    }
  }

  @Composable
  private fun detailPageFromList(asList: PagedCards.AsList): CardDetailPage {
    return CardDetailPage(
      initialScreen = asList.initialCard,
      screens = asList.cards,
    )
  }

  @Composable
  private fun detailPageFromExpansion(asExpansion: PagedCards.AsExpansion): CardDetailPage {
    val cardScreens by remember {
      flow {
        val cards = if (asExpansion.expansionKey == Expansion.Favorites.key) {
          cardRepository.observeCardsForFavorites()
            .firstOrNull()
            ?.map { CardDetailScreen(it) }
            ?: listOf(asExpansion.initialCard)
        } else {
          val expansion = expansionRepository.getExpansion(asExpansion.expansionKey.id)
          expansionCardRepository.getCards(expansion)
            .sortedBy { it.number.toIntOrNull() ?: 1 }
            .map { CardDetailScreen(it) }
        }
        emit(cards)
      }.catch { e ->
        // Keep showing the initial card
        bark(throwable = e) { "Error loading the cards of the pager" }
      }
    }.collectAsState(listOf(asExpansion.initialCard))

    return CardDetailPage(
      initialScreen = asExpansion.initialCard,
      screens = cardScreens,
    ).apply {
      bark { "CardDetailPage(initial=${asExpansion.initialCard.key.value}, index=${this.initialIndex})" }
    }
  }

  @Composable
  private fun detailPageFromDeck(asDeck: PagedCards.AsDeck): CardDetailPage {
    val cardScreens by remember {
      flow {
        val cards = deckRepository.observeContents(asDeck.deckId)
          .firstOrNull()
          ?.let { cardsInBuilderOrder(it) }
          ?.map { CardDetailScreen(it, deckId = asDeck.deckId) }
          .orEmpty()

        emit(cards.ifEmpty { listOf(asDeck.initialCard) })
      }.catch { e ->
        // Keep showing the initial card
        bark(throwable = e) { "Error loading the cards of the pager" }
      }
    }.collectAsState(listOf(asDeck.initialCard))

    return CardDetailPage(
      initialScreen = asDeck.initialCard,
      screens = cardScreens,
    )
  }

  /** The cards of the main board as the deck builder shows them. */
  private fun cardsInBuilderOrder(contents: DeckContents): List<Card> {
    val cards = contents.cards[MAIN_BOARD].orEmpty()
    val definition = games[contents.game] ?: return cards.map { it.card }
    val board = definition.boards.first { it.id == MAIN_BOARD }
    return definition.sections(board, cards).flatMap { it.items }.flatMap { it.cards }.map { it.card }
  }

  @Composable
  private fun detailPageFromBoosterPack(asBoosterPack: PagedCards.AsBoosterPack): CardDetailPage {
    val cardScreens by remember {
      flow {
        val cards = cardRepository.observeCardsForBoosterPack(asBoosterPack.packId)
          .firstOrNull()
          ?.sortCards()
          ?.map {
            CardDetailScreen(
              card = it.card,
              packId = asBoosterPack.packId,
            )
          }
          ?: listOf(asBoosterPack.initialCard)

        emit(cards)
      }.catch { e ->
        // Keep showing the initial card
        bark(throwable = e) { "Error loading the cards of the pager" }
      }
    }.collectAsState(listOf(asBoosterPack.initialCard))

    return CardDetailPage(
      initialScreen = asBoosterPack.initialCard,
      screens = cardScreens,
    )
  }
}
