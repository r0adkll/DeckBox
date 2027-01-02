package app.deckbox.ui.browse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.backend.contract.search.searchSchemaOf
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.di.UiScope
import app.deckbox.core.logging.bark
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.cards.api.catalog.StoredListing
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.features.decks.api.user.UserDeckRepository.Companion.MAIN_BOARD
import app.deckbox.features.settings.api.DisplaySettings
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.GameSettings.Companion.JAPANESE
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.games.api.GameDefinitions
import app.deckbox.network.direct.CreditCosts
import app.deckbox.ui.filter.sheet.AppliedFilter
import app.deckbox.ui.filter.sheet.FilterPresenter
import app.deckbox.ui.filter.sheet.toClauses
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@CircuitInject(BrowseScreen::class, UiScope::class)
@Inject
class BrowsePresenter(
  private val navigator: Navigator,
  private val screen: BrowseScreen,
  private val cardRepository: CatalogCardRepository,
  private val expansionRepository: CatalogExpansionRepository,
  private val deckRepository: UserDeckRepository,
  private val boosterPackRepository: UserBoosterPackRepository,
  private val filterPresenter: FilterPresenter,
  private val displaySettings: DisplaySettings,
  private val gameSettings: GameSettings,
  private val catalogStatusPresenter: CatalogStatusPresenter,
  games: GameDefinitions,
) : Presenter<BrowseUiState> {

  private val definition = games[screen.game]
  private val schema = searchSchemaOf(screen.game.slug) ?: SearchSchema(screen.game.slug, fields = emptyList())

  /** An id that this build does not know, such as a saved one, restricts nothing. */
  private val picker = screen.pickerId?.let { definition?.picker(it) }

  private val isEditing = screen.deckId != null || screen.packId != null
  private val offersJapanese = JAPANESE in definition?.capabilities?.languages.orEmpty()

  @Composable
  override fun present(): BrowseUiState {
    val coroutineScope = rememberCoroutineScope()

    var typedQuery by rememberSaveable { mutableStateOf<String?>(null) }

    var language by remember { mutableStateOf(gameSettings.searchLanguage(screen.game)) }
    LaunchedEffect(Unit) {
      gameSettings.observeSearchLanguage(screen.game).collect { language = it }
    }
    val languages by remember { gameSettings.observeEnabledLanguages(screen.game) }.collectAsState()

    val isJapaneseTipDone by remember { gameSettings.observeJapaneseTipDone() }.collectAsState()

    var expansions by rememberRetained(language) { mutableStateOf(emptyList<Expansion>()) }
    var storedExpansions by rememberRetained(language) { mutableStateOf<List<Expansion>?>(null) }
    val filterUiState = filterPresenter.present(
      schema = schema,
      presentation = definition?.filterPresentation.orEmpty(),
      language = language,
      expansions = expansions,
      storedExpansions = storedExpansions,
    )
    // Only the open sheet lists them, and fetching them can cost a credit that opening Browse should not.
    // Opening the sheet again tries again
    LaunchedEffect(filterUiState.isOpen, language) {
      if (filterUiState.isOpen) {
        expansionRepository.observeExpansions(screen.game, language)
          .catch { bark(throwable = it) { "The filter has no expansions" } }
          .collect { expansions = it.value }
      }
    }

    // To name them, which is not worth a request
    val hasExpansionFilter = filterUiState.appliedFilters.any { it.value is AppliedFilter.Value.OfExpansion }
    LaunchedEffect(hasExpansionFilter, language) {
      if (hasExpansionFilter) {
        expansionRepository.observeStoredExpansions(screen.game, language)
          .catch { e ->
            bark(throwable = e) { "The expansion filters have no names" }
            emit(null)
          }
          .collect { storedExpansions = it?.value.orEmpty() }
      }
    }

    val started = rememberStartedSearch(
      latest = BrowseSearch(typedQuery, filterUiState.applied, language),
      isSheetOpen = filterUiState.isOpen,
    )
    val searched = started.search
    val userClauses = searched.filter.toClauses(schema)
    val listing = CardListing.Search(
      game = screen.game,
      language = searched.language,
      query = CardQuery(
        text = searched.text?.let { TextMatch(it, TextMatch.Mode.Contains) },
        clauses = picker?.clauses.orEmpty() + userClauses,
      ),
    )
    // Another instance would make the request again. See `rememberRetainedPagingItems`
    val cards = rememberRetained(listing) { cardRepository.pageCards(listing) }
    val stored = key(listing) {
      remember { observeStored(listing) }.collectAsState(null).value
    }
    val catalog = catalogStatusPresenter.present(
      freshness = stored?.freshness,
      credits = CreditCosts.searchPages(stored?.storedPages ?: 0),
      totalCount = stored?.totalCount,
    )

    val counts by rememberRetained { observeCounts() }.collectAsRetainedState(emptyMap())

    val gridStyle by remember { displaySettings.observeBrowseCardGridStyle() }.collectAsState()

    return BrowseUiState(
      game = screen.game,
      isEditing = isEditing,
      typedQuery = typedQuery,
      query = searched.text,
      isFiltered = userClauses.isNotEmpty(),
      isSearchPending = started.isPending,
      languageScope = LanguageScope.of(languages, selected = language),
      // Not where nothing can be browsed
      showJapaneseTip = offersJapanese && !isEditing && !isJapaneseTipDone && JAPANESE !in languages &&
        catalog.blocked == null,
      picker = picker?.label,
      filterUiState = filterUiState,
      cards = cards,
      catalog = catalog,
      counts = counts,
      cardGridStyle = gridStyle,
    ) { event ->
      when (event) {
        BrowseUiEvent.NavigateBack -> navigator.pop()

        is BrowseUiEvent.SearchUpdated -> typedQuery = event.query?.trim()?.ifEmpty { null }

        BrowseUiEvent.SearchCleared -> {
          typedQuery = null
          started.startNow()
        }

        is BrowseUiEvent.LanguageChanged -> gameSettings.setSearchLanguage(screen.game, event.language)

        BrowseUiEvent.OpenLanguageSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Games))

        BrowseUiEvent.OpenDirectModeSettings -> navigator.goTo(SettingsScreen(SettingsScreen.Page.Scrydex))

        BrowseUiEvent.JapaneseTipDismissed -> gameSettings.japaneseTipDone = true

        is BrowseUiEvent.CardClicked -> if (isEditing) {
          coroutineScope.launch { add(event.card) }
        } else {
          openCard(event.card, listing)
        }

        is BrowseUiEvent.CardLongClicked -> openCard(event.card, listing)

        is BrowseUiEvent.GridStyleChanged -> displaySettings.browseCardGridStyle = event.style
      }
    }
  }

  private fun observeStored(listing: CardListing): Flow<StoredListing?> = cardRepository.observeListing(listing)
    .catch { e ->
      bark(throwable = e) { "Could not read how old the cards are" }
      emit(null)
    }

  private fun openCard(card: Card, listing: CardListing.Search) {
    val initialCard = CardDetailScreen(card, deckId = screen.deckId, packId = screen.packId)
    navigator.goTo(
      CardDetailPagerScreen(PagedCards.AsSearch(initialCard, listing.game, listing.language, listing.query)),
    )
  }

  /** Adds one copy. What cannot be stored is only logged, because nothing was lost. */
  private suspend fun add(card: Card) {
    val deckId = screen.deckId
    val packId = screen.packId
    try {
      val isAdded = when {
        deckId != null -> deckRepository.addCards(deckId, listOf(card.stack()), screen.board ?: MAIN_BOARD)
        packId != null -> boosterPackRepository.addCards(packId, listOf(card.stack()))
        else -> return
      }
      if (!isAdded) bark { "There is no deck or booster pack to add ${card.key} to" }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark(throwable = e) { "Could not add ${card.key}" }
    }
  }

  private fun observeCounts(): Flow<Map<CardKey, Int>> {
    val deckId = screen.deckId
    val packId = screen.packId
    val cards: Flow<List<Stacked<Card>>> = when {
      deckId != null -> deckRepository.observeContents(deckId)
        .map { it?.cards?.get(screen.board ?: MAIN_BOARD).orEmpty() }
      packId != null -> boosterPackRepository.observeCards(packId)
      else -> flowOf(emptyList())
    }
    return cards.map { stacks -> stacks.associate { it.card.key to it.count } }
  }
}
