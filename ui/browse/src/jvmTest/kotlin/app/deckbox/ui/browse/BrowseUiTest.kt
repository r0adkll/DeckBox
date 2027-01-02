package app.deckbox.ui.browse

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.games.api.Label
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.ui.PokemonGameUi
import app.deckbox.network.catalog.UnsearchableTextException
import app.deckbox.network.catalog.UnsupportedSearchException
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.FilterPresenter
import app.deckbox.ui.filter.sheet.FilterUiEvent
import app.deckbox.ui.filter.sheet.FilterUiState
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/** The screen with the real filter sheet and Pokémon's wording. Also writes what it draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class BrowseUiTest {

  private val cards = listOf("base1-4" to "Charizard", "base1-94" to "Potion")
    .map { (id, name) -> testPokemonCard(id, name = name).copy(images = emptyList()) }
  private val pages = flowOf(PagingData.from(cards))
  private var language by mutableStateOf("en")
  private val events = mutableListOf<BrowseUiEvent>()
  private lateinit var filter: FilterUiState

  // Paging uses it, and a desktop test has none
  @BeforeTest
  fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  @Test
  fun `cards show their counts and can be tapped and held`() = runComposeUiTest {
    setBrowse()

    waitUntilExactlyOneExists(hasContentDescription("Charizard"))
    onNodeWithContentDescription("Charizard").assertTextEquals("2").performClick()
    onNodeWithContentDescription("Potion").assertTextEquals().performTouchInput { longClick() }

    assertThat(events)
      .containsExactly(BrowseUiEvent.CardClicked(cards[0]), BrowseUiEvent.CardLongClicked(cards[1]))
  }

  @Test
  fun `a search in Japanese has no badges`() = runComposeUiTest {
    val card = testPokemonCard("sv3_ja-11", "ヒトカゲ", language = "ja").copy(nameEn = "Charmander", images = emptyList())
    setBrowse(pages = flowOf(PagingData.from(listOf(card))))

    waitUntilExactlyOneExists(hasText("ヒトカゲ", substring = true))
    onNodeWithText("ヒトカゲ", substring = true).assertTextEquals("ヒトカゲ, Charmander")
  }

  @Test
  fun `the way back from picking cards is named`() = runComposeUiTest {
    setBrowse(isEditing = true)

    onNodeWithContentDescription("Back").performClick()

    assertThat(events).containsExactly(BrowseUiEvent.NavigateBack)
  }

  @Test
  fun `the language switch is shown in Browse and in the card picker when there is a choice`() {
    runComposeUiTest {
      setBrowse()
      onNodeWithText("English").assertDoesNotExist()
    }
    for (picker in listOf(null, Label("picker_trainer"))) {
      events.clear()
      language = "ja"
      runComposeUiTest {
        setBrowse(picker, hasLanguages = true)
        waitUntilExactlyOneExists(hasContentDescription("Charizard"))
        onNodeWithText("日本語").assertIsSelected()
        render("browse-scope-${picker?.key ?: "root"}")
        onNodeWithText("English").performClick()
      }
      assertThat(events).containsExactly(BrowseUiEvent.LanguageChanged("en"))
    }
  }

  @Test
  fun `another language starts at the top and says that it cleared the expansion`() = runComposeUiTest {
    fun cards(language: String) = flowOf(
      PagingData.from(List(80) { testPokemonCard("$language-$it", "$language $it") }),
    )
    val english = cards("en")
    val other = cards("fr")
    setContent {
      App { Browse(state(null, isEditing = false, if (language == "en") english else other, hasLanguages = true)) }
    }
    waitUntilExactlyOneExists(hasContentDescription("en 0"))
    filter.eventSink(FilterUiEvent.Select(PokemonFieldIds.EXPANSION, FieldSelection.Values(setOf("base1"))))
    onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("en 79"))
    onNodeWithContentDescription("en 0").assertDoesNotExist()

    language = "ja"

    waitUntilExactlyOneExists(hasContentDescription("fr 0"))
    onNodeWithContentDescription("fr 0").assertIsDisplayed()
    waitUntilExactlyOneExists(hasText("Expansion filter cleared: expansions differ by language"))
  }

  @Test
  fun `the tip can be used and dismissed with and without cards`() {
    for (pages in listOf(pages, flowOf(PagingData.from(emptyList<Card>(), Loaded)))) {
      for (fontScale in listOf(1f, 2f)) {
        events.clear()
        runComposeUiTest {
          setBrowse(pages = pages, showTip = true, fontScale = fontScale)
          waitUntilExactlyOneExists(hasText("DeckBox has Japanese cards too."))
          render("browse-tip-${if (pages === this@BrowseUiTest.pages) "cards" else "empty"}-$fontScale")
          onNodeWithText("Open settings").performClick()
          onNodeWithText("Dismiss").performClick()
        }
        assertThat(events)
          .containsExactly(BrowseUiEvent.OpenLanguageSettings, BrowseUiEvent.JapaneseTipDismissed)
      }
    }
  }

  @Test
  fun `the picker is announced as fixed and cannot be removed`() = runComposeUiTest {
    setBrowse(picker = Label("picker_evolves_from", listOf("Charmander")))

    onNodeWithContentDescription("Fixed filter: evolves from Charmander")
      .assertHasNoClickAction()
      .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.Dismiss))
  }

  @Test
  fun `the picker stays above the user's filters when they are cleared`() = runComposeUiTest {
    setBrowse(picker = Label("picker_trainer"))
    onNodeWithContentDescription("Filter the list of cards").performClick()
    filter.eventSink(FilterUiEvent.Select(PokemonFieldIds.RARITY, FieldSelection.Values(setOf("Common"))))
    waitForIdle()

    // On the screen and in the sheet
    onAllNodesWithContentDescription("Fixed filter: Trainer").assertCountEquals(2)
    onNodeWithText("Clear all").performClick()
    waitForIdle()

    assertThat(filter.filter.selections).isEmpty()
    onAllNodesWithContentDescription("Fixed filter: Trainer").assertCountEquals(2)
  }

  @Test
  fun `the button of the sheet closes it`() = runComposeUiTest {
    setBrowse()
    onNodeWithContentDescription("Filter the list of cards").performClick()
    onNodeWithText("Show results").performClick()
    waitForIdle()

    assertThat(filter.isOpen).isFalse()
    onAllNodesWithContentDescription("Fixed filter", substring = true).assertCountEquals(0)
  }

  @Test
  fun `renders with and without a picker in light and dark`() {
    for (isDark in listOf(false, true)) {
      for (picker in listOf(null, Label("picker_trainer"))) {
        runComposeUiTest {
          setBrowse(picker, isDark)
          waitUntilExactlyOneExists(hasContentDescription("Charizard"))
          render("browse-${picker?.key ?: "root"}-${if (isDark) "dark" else "light"}")
        }
      }
    }
  }

  @Test
  fun `cards that failed to load say why and not that there are none`() {
    val messages = mapOf(
      CatalogStatus(CatalogNotice.NotInBuild) to "The card catalog is not available in this build.",
      CatalogStatus(CatalogNotice.NoKey) to "Connect Scrydex to browse cards.",
      CatalogStatus(CatalogNotice.LimitReached) to "Today's credit limit is reached.",
      CatalogStatus() to "Uh-oh! Unable to load these cards",
    )
    for ((catalog, message) in messages) {
      for (isDark in listOf(false, true)) {
        runComposeUiTest {
          setBrowse(
            pages = flowOf(PagingData.from(emptyList<Card>(), FirstPageFailed)),
            catalog = catalog,
            isDark = isDark,
          )
          waitUntilExactlyOneExists(hasText(message))
          onNodeWithText(message).assert(isAnnounced)
          onNodeWithText("Open settings").assertDoesNotExist()
          onNodeWithText("Retry").run { if (catalog.blocked == null) assertExists() else assertDoesNotExist() }
          onNodeWithText("No cards found").assertDoesNotExist()
          render("browse-blocked-${catalog.blocked ?: "failed"}-${if (isDark) "dark" else "light"}")
        }
      }
    }
  }

  @Test
  fun `the notice leads to settings that are listed`() = runComposeUiTest {
    setBrowse(
      pages = flowOf(PagingData.from(emptyList<Card>(), FirstPageFailed)),
      catalog = CatalogStatus(CatalogNotice.NoKey, canOpenSettings = true),
    )
    waitUntilExactlyOneExists(hasText("Open settings"))
    onNodeWithText("Open settings").performClick()

    assertThat(events).containsExactly(BrowseUiEvent.OpenDirectModeSettings)
  }

  @Test
  fun `cards that are stored stay when the catalog cannot be asked`() {
    for (notice in listOf(CatalogNotice.NotInBuild, CatalogNotice.NoKey, CatalogNotice.LimitReached)) {
      runComposeUiTest {
        setBrowse(pages = flowOf(PagingData.from(cards, FirstPageFailed)), catalog = CatalogStatus(notice))
        waitUntilExactlyOneExists(hasContentDescription("Charizard"))
        onNodeWithText("Connect Scrydex to browse cards.").assertDoesNotExist()
      }
    }
  }

  @Test
  fun `a later page that failed says so after the cards`() {
    val messages = mapOf(
      CatalogStatus(CatalogNotice.LimitReached) to "Today's credit limit is reached.",
      CatalogStatus() to "Uh-oh! Unable to load more cards",
    )
    for ((catalog, message) in messages) {
      runComposeUiTest {
        setBrowse(pages = flowOf(PagingData.from(cards, LaterPageFailed)), catalog = catalog)
        waitUntilExactlyOneExists(hasText(message))
        onNodeWithText(message).assert(isAnnounced)
        onNodeWithContentDescription("Charizard").assertIsDisplayed()
        onNodeWithText("Retry").run { if (catalog.blocked == null) assertExists() else assertDoesNotExist() }
        render("browse-later-page-${catalog.blocked ?: "failed"}")
      }
    }
  }

  @Test
  fun `in direct mode trying a page again names its cost`() {
    val modes = mapOf(
      CatalogStatus() to "Retry",
      CatalogStatus(userUnblocks = 0) to "Retry · 1 credit",
    )
    for ((catalog, button) in modes) {
      for ((shown, states) in listOf(emptyList<Card>() to FirstPageFailed, cards to LaterPageFailed)) {
        runComposeUiTest {
          setBrowse(pages = flowOf(PagingData.from(shown, states)), catalog = catalog)
          waitUntilExactlyOneExists(hasText(button) and hasClickAction())
          onAllNodesWithText("Retry", substring = true).assertCountEquals(1)
          render("browse-retry-${if (shown.isEmpty()) "first" else "later"}-${catalog.userUnblocks ?: "backend"}")
        }
      }
    }
  }

  @Test
  fun `a search that cannot succeed has no retry`() {
    val messages = mapOf(
      UnsearchableTextException() to
        "DeckBox cannot search for the characters \" * \\ here. Leave them out.",
      UnsupportedSearchException() to
        "DeckBox cannot make this search. Change the text or the filters.",
    )
    for ((failure, message) in messages) {
      val failed = LoadState.Error(failure)
      val pages = mapOf(
        "first" to PagingData.from(emptyList<Card>(), Loaded.copy(refresh = failed)),
        "later" to PagingData.from(cards, Loaded.copy(append = failed)),
      )
      for ((page, data) in pages) {
        runComposeUiTest {
          setBrowse(pages = flowOf(data), catalog = CatalogStatus(userUnblocks = 0))
          waitUntilExactlyOneExists(hasText(message))
          onNodeWithText(message).assert(isAnnounced)
          onAllNodesWithText("Retry", substring = true).assertCountEquals(0)
          onAllNodesWithText("Uh-oh!", substring = true).assertCountEquals(0)
          render("browse-refused-$page-${failure::class.simpleName}")
        }
      }
    }
  }

  /** Paging asks for the next page only after the refresh of the first one worked. */
  @Test
  fun `cards that end early because the refresh failed say so`() {
    for ((total, isEarly) in mapOf(cards.size to false, 250 to true)) {
      runComposeUiTest {
        setBrowse(
          pages = flowOf(PagingData.from(cards, FirstPageFailed)),
          catalog = CatalogStatus(totalCount = total),
        )
        waitUntilExactlyOneExists(hasContentDescription("Charizard"))
        waitForIdle()
        onNodeWithText("Uh-oh! Unable to load more cards")
          .run { if (isEarly) assertExists() else assertDoesNotExist() }
      }
    }
  }

  /** Another try repeats the refresh, so it has to say what that costs. */
  @Test
  fun `a refresh that failed in direct mode is offered again with its cost`() {
    val offer = CatalogNotice.RefreshOffered(Instant.parse("2026-12-21T09:30:00Z"), credits = 3)
    for ((total, offers) in mapOf(cards.size to 1, 250 to 2)) {
      runComposeUiTest {
        setBrowse(
          pages = flowOf(PagingData.from(cards, FirstPageFailed)),
          catalog = CatalogStatus(offer = offer, totalCount = total),
        )
        waitUntilExactlyOneExists(hasContentDescription("Charizard"))
        waitForIdle()
        onAllNodesWithText("Could not refresh. Try again later.").assertCountEquals(offers)
        onAllNodesWithText("Refresh · 3 credits").assertCountEquals(offers)
        onNodeWithText("Retry").assertDoesNotExist()
        render("browse-refresh-failed-$offers")
      }
    }
  }

  @Test
  fun `old cards can be refreshed in direct mode`() = runComposeUiTest {
    setBrowse(
      pages = flowOf(PagingData.from(cards, Loaded)),
      catalog = CatalogStatus(offer = CatalogNotice.RefreshOffered(Instant.parse("2026-12-21T09:30:00Z"), credits = 1)),
    )

    waitUntilExactlyOneExists(hasText("Refresh · 1 credit"))
    onNodeWithContentDescription("Charizard").assertIsDisplayed()
    render("browse-refresh-offered")
  }

  @Test
  fun `a search by filters alone that finds nothing has no query to show`() {
    for ((query, message) in mapOf(null to "No cards found", "xyz" to "\"xyz\"")) {
      runComposeUiTest {
        setBrowse(pages = flowOf(PagingData.from(emptyList<Card>(), Loaded)), query = query)
        filter.eventSink(FilterUiEvent.Select(PokemonFieldIds.RARITY, FieldSelection.Values(setOf("Common"))))
        waitUntilExactlyOneExists(hasText(message, substring = true))
        onNodeWithText("???", substring = true).assertDoesNotExist()
        render("browse-empty-${query ?: "filters"}")
      }
    }
  }

  @Test
  fun `applied filters have a row under the language and the picker`() {
    for (isDark in listOf(false, true)) {
      for (fontScale in listOf(1f, 2f)) {
        runComposeUiTest {
          setBrowse(Label("picker_trainer"), isDark, hasLanguages = true, fontScale = fontScale)
          filter.eventSink(FilterUiEvent.Select(PokemonFieldIds.HP, FieldSelection.Range(min = 100.0)))
          filter.eventSink(FilterUiEvent.Select(PokemonFieldIds.EVOLVES_FROM, FieldSelection.Text("char")))
          waitUntilExactlyOneExists(hasContentDescription("Charizard"))

          val picker = onNodeWithContentDescription("Fixed filter: Trainer").getBoundsInRoot()
          val chip = onNodeWithContentDescription("Remove filter: HP: 100 or more").getBoundsInRoot()
          val card = onNodeWithContentDescription("Charizard").getBoundsInRoot()
          assertThat(chip.top).isGreaterThan(picker.bottom)
          assertThat(card.top).isGreaterThan(chip.bottom)
          render("browse-filters-${if (isDark) "dark" else "light"}-$fontScale")
        }
      }
    }
  }

  private fun ComposeUiTest.setBrowse(
    picker: Label? = null,
    isDark: Boolean = false,
    isEditing: Boolean = picker != null,
    pages: Flow<PagingData<Card>> = this@BrowseUiTest.pages,
    hasLanguages: Boolean = false,
    showTip: Boolean = false,
    fontScale: Float = 1f,
    catalog: CatalogStatus = CatalogStatus(),
    query: String? = null,
  ) = setContent {
    App(isDark) {
      CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
        Browse(
          state(picker, isEditing, pages, hasLanguages, showTip, catalog, query),
          Modifier.requiredSize(400.dp, 700.dp).testTag(SCREEN),
        )
      }
    }
  }

  @Composable
  private fun App(isDark: Boolean = false, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
      DeckBoxTheme(useDarkColors = isDark, content = content)
    }

  private fun ComposeUiTest.render(name: String) {
    val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
    ImageIO.write(image, "png", File("build/renders/$name.png").apply { parentFile.mkdirs() })
  }

  @Composable
  private fun state(
    picker: Label?,
    isEditing: Boolean,
    pages: Flow<PagingData<Card>>,
    hasLanguages: Boolean,
    showTip: Boolean = false,
    catalog: CatalogStatus = CatalogStatus(),
    query: String? = null,
  ): BrowseUiState {
    val current = FilterPresenter(CatalogMode.Backend)
      .present(PokemonSearchSchema, PokemonGameDefinition.filterPresentation, language, expansions = emptyList())
    SideEffect { filter = current }
    return BrowseUiState(
      game = Game.Pokemon,
      isEditing = isEditing,
      typedQuery = query,
      query = query,
      isFiltered = current.appliedFilters.isNotEmpty(),
      isSearchPending = false,
      languageScope = if (hasLanguages) LanguageScope(persistentListOf("en", "ja"), language) else null,
      showJapaneseTip = showTip,
      picker = picker,
      filterUiState = current,
      cards = pages,
      catalog = catalog,
      counts = mapOf(cards[0].key to 2),
      cardGridStyle = CardGridStyle.Small,
      eventSink = { events += it },
    )
  }

  private companion object {
    const val SCREEN = "screen"

    val Loaded = LoadStates(
      refresh = LoadState.NotLoading(endOfPaginationReached = true),
      prepend = LoadState.NotLoading(endOfPaginationReached = true),
      append = LoadState.NotLoading(endOfPaginationReached = true),
    )
    val FirstPageFailed = Loaded.copy(refresh = LoadState.Error(IllegalStateException("offline")))
    val LaterPageFailed = Loaded.copy(append = LoadState.Error(IllegalStateException("offline")))

    val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
  }
}
