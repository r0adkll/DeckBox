package app.deckbox.ui.expansions.list

import app.deckbox.common.test.fixtures.testExpansion
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.common.test.turbine.cancelAndConsumeSettledItems
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.core.model.Collected
import app.deckbox.core.model.Collection
import app.deckbox.core.model.Expansion
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.expansions.test.FakeExpansionsRepository
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.collection.test.FakeCollectionRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ExpansionsPresenterTest {

  private val navigator = FakeNavigator(ExpansionsScreen(Game.Pokemon))
  private val expansionsRepository = FakeExpansionsRepository()
  private val favoriteRepository = FakeFavoriteRepository()
  private val collectionRepository = FakeCollectionRepository()
  private val settings = FakeDisplaySettings()

  private val presenter = ExpansionsPresenter(
    navigator = navigator,
    screen = ExpansionsScreen(Game.Pokemon),
    expansionsRepository = expansionsRepository,
    favoriteRepository = favoriteRepository,
    collectionRepository = collectionRepository,
    settings = settings,
  )

  private val base = expansion("base1", "Base", series = "Base", year = 1999)
  private val jungle = expansion("base2", "Jungle", series = "Base", year = 2000)
  private val obsidianFlames = expansion("sv3", "Obsidian Flames", series = "Scarlet & Violet", year = 2023)
    .copy(ptcgoCode = "OBF")

  @Test
  fun showsLoadingUntilExpansionsArrive() = runTest {
    presenter.test {
      val state = awaitItem()

      assertThat(state.expansionState).isEqualTo(ExpansionState.Loading)
      assertThat(state.query).isNull()
      assertThat(state.hasFavorites).isFalse()
      assertThat(state.expansionCardStyle).isEqualTo(ExpansionCardStyle.Large)
      assertThat(cancelAndConsumeSettledItems(this@runTest)).isEmpty()
    }
  }

  @Test
  fun groupsExpansionsBySeriesNewestFirst() = testLoaded(base, obsidianFlames, jungle) { state ->
    assertThat(state.series()).containsExactly(
      "Scarlet & Violet" to listOf(obsidianFlames),
      "Base" to listOf(jungle, base),
    )
  }

  @Test
  fun ordersSeriesByTheirAverageReleaseDate() {
    val first = expansion("a1", "A1", series = "A", year = 2000)
    val last = expansion("a2", "A2", series = "A", year = 2020)
    val middle = expansion("b1", "B1", series = "B", year = 2015)

    testLoaded(first, last, middle) { state ->
      assertThat(state.series()).containsExactly(
        "B" to listOf(middle),
        "A" to listOf(last, first),
      )
    }
  }

  @Test
  fun showsNoSeriesWhenThereAreNoExpansions() = testLoaded { state ->
    assertThat(state.expansionState).isEqualTo(ExpansionState.Loaded(emptyList()))
  }

  @Test
  fun showsHowMuchOfEachExpansionIsCollected() {
    collectionRepository.collection.value = Collection(mapOf("base1" to 12))

    testLoaded(base, jungle) { state ->
      assertThat((state.expansionState as ExpansionState.Loaded).groupedExpansions.single().expansions)
        .containsExactly(Collected(jungle, 0), Collected(base, 12))
    }
  }

  @Test
  fun updatesWhenTheRepositoryEmitsAgain() = runTest {
    expansionsRepository.expansions.value = Result.success(listOf(base))

    presenter.test {
      assertThat(awaitSettledItem(this@runTest).series()).containsExactly("Base" to listOf(base))

      expansionsRepository.expansions.value = Result.success(listOf(base, jungle))

      assertThat(awaitSettledItem(this@runTest).series()).containsExactly("Base" to listOf(jungle, base))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsAnErrorWhenExpansionsFailToLoad() = runTest {
    presenter.test {
      assertThat(awaitItem().expansionState).isEqualTo(ExpansionState.Loading)

      expansionsRepository.expansions.value = Result.failure(IllegalStateException("failed to load"))

      assertThat(awaitSettledItem(this@runTest).expansionState)
        .isEqualTo(ExpansionState.Error("Unable to load expansions"))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun hasFavoritesWhenAnyCardIsFavorited() {
    favoriteRepository.favorites.value = listOf(testPokemonCard("base1-4"))

    testLoaded(base) { assertThat(it.hasFavorites).isTrue() }
  }

  @Test
  fun favoritesOfAnotherGameDoNotCount() {
    val lorcana = testPokemonCard("1-1").copy(key = CardKey.of(Game.Lorcana, "en", "1-1"))
    favoriteRepository.favorites.value = listOf(lorcana)

    testLoaded(base) { assertThat(it.hasFavorites).isFalse() }
  }

  @Test
  fun searchMatchesTheNameIgnoringCase() = testSearch("jUNg", "Base" to listOf(jungle))

  @Test
  fun searchMatchesTheSeries() = testSearch("violet", "Scarlet & Violet" to listOf(obsidianFlames))

  @Test
  fun searchMatchesThePtcgoCode() = testSearch("obf", "Scarlet & Violet" to listOf(obsidianFlames))

  @Test
  fun searchWithoutAMatchShowsNoSeries() = testSearch("charizard")

  @Test
  fun blankSearchShowsEverything() = testSearch(
    " ",
    "Scarlet & Violet" to listOf(obsidianFlames),
    "Base" to listOf(jungle, base),
  )

  @Test
  fun clearingTheSearchShowsEverythingAgain() = runTest {
    expansionsRepository.expansions.value = Result.success(listOf(base, jungle))

    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.SearchUpdated("jungle"))
      val searched = awaitSettledItem(this@runTest)
      assertThat(searched.series()).containsExactly("Base" to listOf(jungle))

      searched.eventSink(ExpansionsUiEvent.SearchCleared)

      val cleared = awaitSettledItem(this@runTest)
      assertThat(cleared.query).isNull()
      assertThat(cleared.series()).containsExactly("Base" to listOf(jungle, base))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheCardStyleSavesAndShowsIt() = runTest {
    presenter.test {
      awaitItem().eventSink(ExpansionsUiEvent.ChangeCardStyle(ExpansionCardStyle.Compact))

      assertThat(awaitSettledItem(this@runTest).expansionCardStyle).isEqualTo(ExpansionCardStyle.Compact)
      assertThat(settings.expansionCardStyle).isEqualTo(ExpansionCardStyle.Compact)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clickingAnExpansionOpensIt() = testOpensExpansion(ExpansionsUiEvent.ExpansionClicked(jungle), "base2")

  @Test
  fun clickingFavoritesOpensThem() = runTest {
    presenter.test {
      awaitItem().eventSink(ExpansionsUiEvent.FavoritesClick)

      assertThat(navigator.awaitNextScreen()).isEqualTo(FavoritesScreen(Game.Pokemon))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testLoaded(
    vararg expansions: Expansion,
    assertions: (ExpansionsUiState) -> Unit,
  ) = runTest {
    expansionsRepository.expansions.value = Result.success(expansions.toList())

    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testSearch(
    query: String,
    vararg expected: Pair<String, List<Expansion>>,
  ) = runTest {
    expansionsRepository.expansions.value = Result.success(listOf(base, jungle, obsidianFlames))

    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.SearchUpdated(query))

      val state = awaitSettledItem(this@runTest)
      assertThat(state.query).isEqualTo(query)
      assertThat(state.series()).isEqualTo(expected.toList())
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testOpensExpansion(event: ExpansionsUiEvent, expansionId: String) = runTest {
    presenter.test {
      awaitItem().eventSink(event)

      assertThat(navigator.awaitNextScreen())
        .isEqualTo(ExpansionDetailScreen(ExpansionKey.of(Game.Pokemon, "en", expansionId)))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun ExpansionsUiState.series(): List<Pair<String, List<Expansion>>> {
    return (expansionState as ExpansionState.Loaded).groupedExpansions
      .map { group -> group.series to group.expansions.map { it.item } }
  }

  private fun expansion(id: String, name: String, series: String, year: Int): Expansion {
    return testExpansion(id, name).copy(series = series, releaseDate = LocalDate(year, 1, 1))
  }
}
