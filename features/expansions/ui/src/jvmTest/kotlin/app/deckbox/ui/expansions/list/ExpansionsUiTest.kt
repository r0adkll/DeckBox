package app.deckbox.ui.expansions.list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.ui.expansions.blockedTitles
import app.deckbox.ui.expansions.catalogExpansion
import app.deckbox.ui.expansions.isAnnounced
import app.deckbox.ui.expansions.japaneseExpansion
import app.deckbox.ui.expansions.japaneseText
import app.deckbox.ui.expansions.render
import app.deckbox.ui.expansions.setScene
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf

/** The list with Pokémon's wording. Also writes what it draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class)
class ExpansionsUiTest {

  private val obsidianFlames = catalogExpansion("sv3", "Obsidian Flames", series = "Scarlet & Violet", year = 2023)
    .copy(code = "OBF")
  private val bare = catalogExpansion("x1", "Promo")
    .copy(total = null, printedTotal = null, releaseDate = null)
  private val groups = LoadState.Loaded(PokemonGameDefinition.groupExpansions(listOf(bare, obsidianFlames)))
  private val events = mutableListOf<ExpansionsUiEvent>()

  @Test
  fun `expansions are under their headings with the progress of the collection`() = runComposeUiTest {
    setScreen(style = ExpansionCardStyle.Small)

    onAllNodesWithText("Scarlet & Violet").onFirst().assertExists()
    onNodeWithText("Other").assertExists()
    onNodeWithText("23 of 100").assertExists()
    onNodeWithText("0 of ?").assertExists()
    // It has no logo
    onNodeWithText("OBF").assertExists()
    onNodeWithText("Obsidian Flames").performClick()

    assertThat(events).containsExactly(ExpansionsUiEvent.ExpansionClicked(obsidianFlames))
  }

  @Test
  fun `a failed list can be retried`() = runComposeUiTest {
    setScreen(groups = LoadState.Error)

    onNodeWithText("Uh-oh! Looks like the expansions failed to load.").assertExists()
    onNodeWithText("Retry").performClick()

    assertThat(events).containsExactly(ExpansionsUiEvent.Retry)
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
        setScreen(groups = LoadState.Error, retry = retry)
        onNodeWithText("Uh-oh! Looks like the expansions failed to load.").assertExists()
        onAllNodesWithText("Retry", substring = true).assertCountEquals(if (button == null) 0 else 1)
        render("expansions-retry-${button ?: "none"}")
        if (button != null) onNode(hasText(button) and hasClickAction()).performClick()
      }
      assertThat(events).isEqualTo(listOfNotNull(ExpansionsUiEvent.Retry.takeIf { button != null }))
    }
  }

  @Test
  fun `a list that cannot be asked for says why under the favorites`() {
    for ((catalog, title) in blockedTitles) {
      for (isDark in listOf(false, true)) {
        runComposeUiTest {
          setScreen(groups = LoadState.Error, catalog = catalog, isDark = isDark)
          onNodeWithText(title).assertIsDisplayed().assert(isAnnounced)
          onNodeWithText("Favorites").assertIsDisplayed()
          onNodeWithText("Retry").assertDoesNotExist()
          onNodeWithText("Open settings").assertDoesNotExist()
          render("expansions-blocked-${catalog.blocked}-${if (isDark) "dark" else "light"}")
        }
      }
    }
  }

  @Test
  fun `an old list can be refreshed`() = runComposeUiTest {
    setScreen(
      catalog = CatalogStatus(
        offer = CatalogNotice.RefreshOffered(Instant.parse("2026-12-21T09:30:00Z"), credits = 1),
        canOpenSettings = true,
      ),
    )
    render("expansions-refresh-offered")
    onNodeWithText("Refresh · 1 credit").performClick()

    assertThat(events).containsExactly(ExpansionsUiEvent.Refresh)
  }

  @Test
  fun `a list without expansions does not mention a search`() = runComposeUiTest {
    setScreen(groups = LoadState.Loaded(emptyList()))

    onNodeWithText("???", substring = true).assertDoesNotExist()
    onNodeWithText("No cards found").assertDoesNotExist()
  }

  @Test
  fun `favorites are above the expansions`() = runComposeUiTest {
    setScreen()

    onNodeWithText("Favorites").performClick()

    assertThat(events).containsExactly(ExpansionsUiEvent.FavoritesClick)
  }

  /** They are stored apart from the catalog. */
  @Test
  fun `favorites open while the expansions load and when they failed`() {
    for (groups in listOf(LoadState.Loading, LoadState.Error)) {
      runComposeUiTest {
        // The loading animation never ends
        mainClock.autoAdvance = false
        setScreen(groups = groups)
        mainClock.advanceTimeBy(1_000)
        onNodeWithText("Favorites").performClick()
        render("expansions-favorites-$groups")
      }
      runComposeUiTest {
        mainClock.autoAdvance = false
        setScreen(groups = groups, hasFavorites = false)
        mainClock.advanceTimeBy(1_000)
        onNodeWithText("Favorites").assertDoesNotExist()
      }
    }

    assertThat(events).containsExactly(ExpansionsUiEvent.FavoritesClick, ExpansionsUiEvent.FavoritesClick)
  }

  @Test
  fun `the language switch is shown only when there is a choice`() {
    runComposeUiTest {
      setScreen()
      onNodeWithText("English").assertDoesNotExist()
    }
    runComposeUiTest {
      setScreen(
        groups = LoadState.Loaded(PokemonGameDefinition.groupExpansions(listOf(japaneseExpansion))),
        style = ExpansionCardStyle.Small,
        languageScope = LanguageScope(persistentListOf("en", "ja"), selected = "ja"),
      )
      onNodeWithText("日本語").assertIsSelected()
      render("expansions-scope")
      onNodeWithText("English").performClick()
    }

    assertThat(events).containsExactly(ExpansionsUiEvent.LanguageChanged("en"))
  }

  @Test
  fun `another language starts at the top`() = runComposeUiTest {
    var language by mutableStateOf("en")
    setScene {
      val groups = PokemonGameDefinition.groupExpansions(List(30) { catalogExpansion("$language$it") })
      Expansions(
        state(
          groups = LoadState.Loaded(groups),
          languageScope = LanguageScope(persistentListOf("en", "ja"), selected = language),
        ),
      )
    }
    onNode(hasScrollToNodeAction()).performScrollToNode(hasText("en25"))
    onNodeWithText("Favorites").assertDoesNotExist()

    language = "ja"

    onNodeWithText("Favorites").assertIsDisplayed()
  }

  @Test
  fun `a Japanese expansion has its printed name with the English one under it`() {
    val groups = PokemonGameDefinition.groupExpansions(listOf(japaneseExpansion.copy(logo = "logo"), obsidianFlames))
    for (style in ExpansionCardStyle.entries) {
      runComposeUiTest {
        setScreen(groups = LoadState.Loaded(groups), style = style)
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("黒炎の支配者"))

        assertThat(onNodeWithText("黒炎の支配者", substring = false).japaneseText()).contains("黒炎の支配者")
        onNode(hasText("Ruler of the Black Flame")).assertExists()
        render("expansions-${style.name.lowercase()}-japanese")
      }
    }
  }

  @Test
  fun `renders in each style in light and dark`() {
    for (isDark in listOf(false, true)) {
      for (style in ExpansionCardStyle.entries) {
        runComposeUiTest {
          setScreen(style = style, isDark = isDark)
          waitForIdle()
          render("expansions-${style.name.lowercase()}-${if (isDark) "dark" else "light"}")
        }
      }
    }
  }

  private fun ComposeUiTest.setScreen(
    groups: LoadState<out List<ExpansionGroup>> = this@ExpansionsUiTest.groups,
    style: ExpansionCardStyle = ExpansionCardStyle.Large,
    isDark: Boolean = false,
    hasFavorites: Boolean = true,
    languageScope: LanguageScope? = null,
    catalog: CatalogStatus = CatalogStatus(),
    retry: RetryOption = RetryOption.Free,
  ) = setScene(isDark) { Expansions(state(groups, style, hasFavorites, languageScope, catalog).copy(retry = retry)) }

  private fun state(
    groups: LoadState<out List<ExpansionGroup>>,
    style: ExpansionCardStyle = ExpansionCardStyle.Small,
    hasFavorites: Boolean = true,
    languageScope: LanguageScope? = null,
    catalog: CatalogStatus = CatalogStatus(),
  ) = ExpansionsUiState(
    game = Game.Pokemon,
    languageScope = languageScope,
    groups = groups,
    catalog = catalog,
    collectedCards = mapOf(obsidianFlames.key to 23),
    expansionCardStyle = style,
    query = null,
    hasFavorites = hasFavorites,
    eventSink = { events += it },
  )
}
