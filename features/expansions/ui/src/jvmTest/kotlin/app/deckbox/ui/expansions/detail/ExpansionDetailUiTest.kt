package app.deckbox.ui.expansions.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.ui.expansions.blockedTitles
import app.deckbox.ui.expansions.catalogExpansion
import app.deckbox.ui.expansions.expansionKey
import app.deckbox.ui.expansions.isAnnounced
import app.deckbox.ui.expansions.japaneseExpansion
import app.deckbox.ui.expansions.japaneseText
import app.deckbox.ui.expansions.render
import app.deckbox.ui.expansions.setScene
import app.deckbox.ui.filter.sheet.FilterPresenter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** The screen with the real filter sheet and Pokémon's wording. Also writes what it draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ExpansionDetailUiTest {

  private val expansion = LoadState.Loaded(catalogExpansion("base1", "Base Set"))
  private val cards = listOf("base1-4" to "Charizard", "base1-94" to "Potion")
    .map { (id, name) -> testPokemonCard(id, name = name).copy(images = emptyList()) }
  private val loaded = flowOf(PagingData.from(cards))
  private val events = mutableListOf<ExpansionDetailUiEvent>()

  // Paging uses it, and a desktop test has none
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun `cards show their counts under the progress of the collection`() = runComposeUiTest {
    setScreen()

    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    onNodeWithText("Base Set").assertExists()
    onNodeWithText("23 of 100").assertExists()
    onNodeWithText("23%").assertExists()
    onNodeWithContentDescription("Potion").assertTextEquals()
    onNodeWithContentDescription("Charizard").assertTextEquals("2").performClick()

    assertThat(events).containsExactly(ExpansionDetailUiEvent.CardSelected(cards[0]))
  }

  @Test
  fun `a long press opens the card while editing`() = runComposeUiTest {
    setScreen()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))

    onNodeWithContentDescription("Edit collection").performClick()
    onNodeWithText("Editing collection").assertExists()
    onNodeWithContentDescription("Charizard").performTouchInput { longClick() }
    assertThat(events).containsExactly(ExpansionDetailUiEvent.CardSelected(cards[0]))

    onNodeWithContentDescription("Stop editing collection").performClick()
    onNodeWithText("Base Set").assertExists()
  }

  @Test
  fun `an expansion that failed can be retried`() = runComposeUiTest {
    setScreen(expansion = LoadState.Error)

    onNodeWithText("Uh-oh! Unable to load this expansion").assertExists()
    onNodeWithContentDescription("Edit collection").assertDoesNotExist()
    onNodeWithText("Retry").performClick()

    assertThat(events).containsExactly(ExpansionDetailUiEvent.Retry)
  }

  @Test
  fun `trying again names what the list costs`() {
    val buttons = mapOf(
      RetryOption.Free to "Retry",
      RetryOption.Costs(3, RetryOption.Precision.About) to "Retry · about 3 credits",
      RetryOption.Costs(1, RetryOption.Precision.AtLeast) to "Retry · at least 1 credit",
      RetryOption.None to null,
    )
    for ((retry, button) in buttons) {
      events.clear()
      runComposeUiTest {
        setScreen(expansion = LoadState.Error, retry = retry)
        onNodeWithText("Uh-oh! Unable to load this expansion").assertExists()
        onAllNodesWithText("Retry", substring = true).assertCountEquals(if (button == null) 0 else 1)
        render("detail-retry-${button ?: "none"}")
        if (button != null) onNode(hasText(button) and hasClickAction()).performClick()
      }
      assertThat(events).isEqualTo(listOfNotNull(ExpansionDetailUiEvent.Retry.takeIf { button != null }))
    }
  }

  @Test
  fun `cards that failed can be retried`() = runComposeUiTest {
    var loads = 0
    val pages = Pager(PagingConfig(pageSize = 100)) {
      object : PagingSource<Int, Card>() {
        override fun getRefreshKey(state: PagingState<Int, Card>): Int? = null
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Card> = if (loads++ == 0) {
          LoadResult.Error(IllegalStateException("offline"))
        } else {
          LoadResult.Page(cards, prevKey = null, nextKey = null)
        }
      }
    }.flow
    setScreen(pages = pages)

    waitUntilExactlyOneExists(hasText("Uh-oh! Unable to load these cards"))
    onNodeWithText("23 of 100").assertExists()
    onNodeWithText("Retry").performClick()

    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    onNodeWithText("Retry").assertDoesNotExist()
    assertThat(loads).isEqualTo(2)
  }

  @Test
  fun `an expansion that cannot be asked for says why`() {
    for ((catalog, title) in blockedTitles) {
      runComposeUiTest {
        setScreen(expansion = LoadState.Error, catalog = catalog)
        onNodeWithText(title).assert(isAnnounced)
        onNodeWithText("Retry").assertDoesNotExist()
        render("detail-blocked-${catalog.blocked}")
      }
    }
  }

  @Test
  fun `a later page that failed is tried again`() = runComposeUiTest {
    var loads = 0
    val pages = Pager(PagingConfig(pageSize = 2, initialLoadSize = 2)) {
      object : PagingSource<Int, Card>() {
        override fun getRefreshKey(state: PagingState<Int, Card>): Int? = null
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Card> = when {
          params.key == null -> LoadResult.Page(cards, prevKey = null, nextKey = 1)
          loads++ == 0 -> LoadResult.Error(IllegalStateException("offline"))
          else -> LoadResult.Page(listOf(testPokemonCard("base1-2", "Blastoise")), prevKey = null, nextKey = null)
        }
      }
    }.flow
    setScreen(pages = pages)

    waitUntilExactlyOneExists(hasText("Uh-oh! Unable to load more cards"))
    onNodeWithContentDescription("Charizard").assertExists()
    render("detail-later-page-failed")
    onNodeWithText("Retry").performClick()

    waitUntilExactlyOneExists(hasContentDescription("Blastoise"))
    onNodeWithText("Retry").assertDoesNotExist()
    assertThat(loads).isEqualTo(2)
  }

  @Test
  fun `the filter says that the expansion is fixed`() = runComposeUiTest {
    setScreen()
    waitUntilExactlyOneExists(hasContentDescription("Charizard"))

    onNodeWithContentDescription("Filter the list of cards").performClick()

    onNodeWithContentDescription("Fixed filter: Base Set").assertExists()
    onNodeWithText("Expansion").assertDoesNotExist()
  }

  @Test
  fun `a Japanese expansion has both names and no badges`() = runComposeUiTest {
    val card = testPokemonCard("sv3_ja-11", name = "ヒトカゲ", language = "ja").copy(images = emptyList())
    setScreen(LoadState.Loaded(japaneseExpansion), flowOf(PagingData.from(listOf(card))))

    waitUntilExactlyOneExists(hasText("ヒトカゲ"))
    assertThat(onNodeWithText("黒炎の支配者").japaneseText()).containsExactly("黒炎の支配者")
    onNodeWithText("Ruler of the Black Flame").assertExists()
    onNodeWithText("JA").assertDoesNotExist()
    onNodeWithText("Japanese", substring = true).assertDoesNotExist()
    render("detail-japanese")

    onNodeWithContentDescription("Filter the list of cards").performClick()
    assertThat(onNodeWithText("Fixed filter: 黒炎の支配者").japaneseText()).containsExactly("黒炎の支配者")
  }

  @Test
  fun `a total the catalog does not have shows as unknown`() = runComposeUiTest {
    setScreen(LoadState.Loaded(catalogExpansion("base1").copy(total = null, printedTotal = null)))

    waitUntilExactlyOneExists(hasText("23 of ?"))
  }

  @Test
  fun `renders in light and dark`() {
    for (isDark in listOf(false, true)) {
      for (isEditing in listOf(false, true)) {
        runComposeUiTest {
          setScreen(isDark = isDark)
          waitUntilExactlyOneExists(hasContentDescription("Charizard"))
          if (isEditing) onNodeWithContentDescription("Edit collection").performClick()
          waitForIdle()
          render("detail-${if (isEditing) "editing" else "cards"}-${if (isDark) "dark" else "light"}")
        }
      }
    }
  }

  private fun ComposeUiTest.setScreen(
    expansion: LoadState<out Expansion> = this@ExpansionDetailUiTest.expansion,
    pages: Flow<PagingData<Card>> = loaded,
    isDark: Boolean = false,
    catalog: CatalogStatus = CatalogStatus(),
    retry: RetryOption = RetryOption.Free,
  ) = setScene(isDark) { ExpansionDetail(state(expansion, pages, catalog).copy(retry = retry)) }

  @Composable
  private fun state(
    expansion: LoadState<out Expansion>,
    pages: Flow<PagingData<Card>>,
    catalog: CatalogStatus,
  ): ExpansionDetailUiState {
    val presentation = PokemonGameDefinition.filterPresentation
    val schema = checkNotNull(ExpansionFilter.of(expansionKey("base1"), presentation)).schema
    check(schema.fields.size == PokemonSearchSchema.fields.size - 1)
    return ExpansionDetailUiState(
      game = Game.Pokemon,
      expansion = expansion,
      cards = pages,
      catalog = catalog,
      collected = mapOf(cards[0].key to 2),
      collectedCards = 23,
      filterUiState = FilterPresenter(CatalogMode.Backend)
        .present(schema, presentation, "en", expansions = emptyList()),
      cardGridStyle = CardGridStyle.Small,
      eventSink = { events += it },
    )
  }
}
