package app.deckbox.ui.expansions.list

import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.compose.widgets.LanguageScope
import app.deckbox.common.compose.widgets.RetryOption
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.catalog.CatalogAccess
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.ExpansionCardStyle
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.expansions.test.catalog.FakeCatalogExpansionRepository
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.collection.api.user.CollectedCount
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.test.FakeDisplaySettings
import app.deckbox.features.settings.test.FakeGameSettings
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.api.Label
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.network.catalog.NoScrydexKeyException
import app.deckbox.network.catalog.RequestRejectedException
import app.deckbox.ui.expansions.blockedNotices
import app.deckbox.ui.expansions.catalogExpansion
import app.deckbox.ui.expansions.expansionKey
import app.deckbox.ui.expansions.stored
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
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ExpansionsPresenterTest {

  private val navigator = FakeNavigator(ExpansionsScreen(Game.Pokemon))
  private val expansionRepository = FakeCatalogExpansionRepository()
  private val favoriteRepository = FakeFavoriteRepository()
  private val collectionRepository = FakeUserCollectionRepository()
  private val displaySettings = FakeDisplaySettings()
  private val gameSettings = FakeGameSettings()

  private val connection = FakeCatalogConnection()
  private val presenter = presenter(CatalogMode.Backend)

  private fun presenter(mode: CatalogMode) = ExpansionsPresenter(
    navigator = navigator,
    screen = ExpansionsScreen(Game.Pokemon),
    expansionRepository = expansionRepository,
    favoriteRepository = favoriteRepository,
    collectionRepository = collectionRepository,
    displaySettings = displaySettings,
    gameSettings = gameSettings,
    catalogStatusPresenter = CatalogStatusPresenter(connection, mode, FakeFatherTime(), NoChargedFailures),
    games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
  )

  private val base = catalogExpansion("base1", "Base", series = "Base", year = 1999)
  private val jungle = catalogExpansion("base2", "Jungle", series = "Base", year = 2000)
  private val obsidianFlames = catalogExpansion("sv3", "Obsidian Flames", series = "Scarlet & Violet", year = 2023)
    .copy(code = "OBF")
  private val promo = catalogExpansion("x1", "Promo", year = 2024).copy(nameEn = "English promo")

  @Test
  fun showsLoadingUntilExpansionsArrive() = runTest {
    presenter.test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.game).isEqualTo(Game.Pokemon)
      assertThat(state.groups).isEqualTo(LoadState.Loading)
      assertThat(state.query).isNull()
      assertThat(state.hasFavorites).isFalse()
      assertThat(state.expansionCardStyle).isEqualTo(ExpansionCardStyle.Large)
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun groupsExpansionsAsTheGameDoes() = testLoaded(base, promo, obsidianFlames, jungle) { state ->
    assertThat(state.groups()).containsExactly(
      "expansion_series(Scarlet & Violet)" to listOf(obsidianFlames),
      "expansion_series(Base)" to listOf(jungle, base),
      "expansion_other()" to listOf(promo),
    )
  }

  @Test
  fun listsTheLanguageLastUsed() {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    gameSettings.setSearchLanguage(Game.Pokemon, "ja")

    testLoaded(base) {
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "ja")
    }
  }

  @Test
  fun oneLanguageIsNoScope() = testLoaded(base) { assertThat(it.languageScope).isNull() }

  @Test
  fun changingTheLanguageListsItAndIsRemembered() = runTest {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)

    presenter.test {
      val state = awaitSettledItem(this@runTest)
      assertThat(state.languageScope).isEqualTo(scope("en"))

      state.eventSink(ExpansionsUiEvent.LanguageChanged("ja"))

      assertThat(awaitSettledItem(this@runTest).languageScope).isEqualTo(scope("ja"))
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en", Game.Pokemon to "ja")
      assertThat(gameSettings.searchLanguage(Game.Pokemon)).isEqualTo("ja")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun switchingJapaneseOffReturnsToEnglishWithoutAScope() = runTest {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    gameSettings.setSearchLanguage(Game.Pokemon, "ja")

    presenter.test {
      assertThat(awaitSettledItem(this@runTest).languageScope).isEqualTo(scope("ja"))

      gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = false)

      assertThat(awaitSettledItem(this@runTest).languageScope).isNull()
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "ja", Game.Pokemon to "en")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun startsOverInAnotherLanguage() = runTest {
    gameSettings.setLanguageEnabled(Game.Pokemon, "ja", enabled = true)
    expansionRepository.expansions.value = stored(listOf(base))

    presenter.test {
      awaitSettledItem(this@runTest)
      expansionRepository.expansions.value = null

      gameSettings.setSearchLanguage(Game.Pokemon, "ja")

      assertThat(awaitSettledItem(this@runTest).groups).isEqualTo(LoadState.Loading)
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en", Game.Pokemon to "ja")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun showsHowManyDifferentCardsAreCollected() {
    collectionRepository.expansionCounts.value = mapOf(base.key to CollectedCount(cards = 2, copies = 7))

    testLoaded(base, jungle) { state ->
      assertThat(state.collectedCards).isEqualTo(mapOf(base.key to 2))
    }
  }

  @Test
  fun followsTheCollection() = runTest {
    expansionRepository.expansions.value = stored(listOf(base))

    presenter.test {
      assertThat(awaitSettledItem(this@runTest).collectedCards).isEmpty()

      collectionRepository.expansionCounts.value = mapOf(base.key to CollectedCount(cards = 1, copies = 1))

      assertThat(awaitSettledItem(this@runTest).collectedCards).isEqualTo(mapOf(base.key to 1))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun expansionsThatFailToLoadCanBeRetried() = runTest {
    expansionRepository.expansions.value = Result.failure(IllegalStateException("offline"))

    presenter.test {
      val failed = awaitSettledItem(this@runTest)
      assertThat(failed.groups).isEqualTo(LoadState.Error)

      expansionRepository.expansions.value = stored(listOf(base))
      failed.eventSink(ExpansionsUiEvent.Retry)

      assertThat(awaitSettledItem(this@runTest).groups())
        .containsExactly("expansion_series(Base)" to listOf(base))
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en", Game.Pokemon to "en")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun inDirectModeTryingAgainCostsTheList() {
    for ((mode, failure, retry) in listOf(
      Triple(CatalogMode.Backend, IllegalStateException("offline"), RetryOption.Free),
      // None is stored, so how long it is is not known
      Triple(
        CatalogMode.Direct,
        IllegalStateException("offline"),
        RetryOption.Costs(1, RetryOption.Precision.AtLeast),
      ),
      Triple(CatalogMode.Direct, RequestRejectedException(), RetryOption.None),
    )) runTest {
      expansionRepository.expansions.value = Result.failure(failure)

      presenter(mode).test {
        assertThat(awaitSettledItem(this@runTest).retry).isEqualTo(retry)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  /** Only a request that the block itself stopped cost nothing. */
  @Test
  fun inDirectModeAFailureThatWasChargedIsNotRepeatedAfterABlock() {
    for ((failure, attempts) in mapOf(
      IllegalStateException("500") to 1,
      NoScrydexKeyException() to 2,
    )) runTest {
      expansionRepository.observedLists.clear()
      connection.access = CatalogAccess.NoKey
      expansionRepository.expansions.value = Result.failure(failure)

      presenter(CatalogMode.Direct).test {
        awaitSettledItem(this@runTest)
        connection.access = CatalogAccess.Allowed
        awaitSettledItem(this@runTest)
        assertThat(expansionRepository.observedLists.size).isEqualTo(attempts)
        cancelAndIgnoreRemainingEvents()
      }
    }
  }

  @Test
  fun saysWhyTheCatalogCannotBeAskedAndKeepsFavorites() {
    favoriteRepository.favorites.value = listOf(testPokemonCard("base1-4"))
    for ((access, notice) in blockedNotices) {
      connection.access = access
      expansionRepository.expansions.value = Result.failure(IllegalStateException("$access"))
      runTest {
        presenter.test {
          val state = awaitSettledItem(this@runTest)
          assertThat(state.groups).isEqualTo(LoadState.Error)
          assertThat(state.catalog.blocked).isEqualTo(notice)
          assertThat(state.hasFavorites).isTrue()
          cancelAndIgnoreRemainingEvents()
        }
      }
      testLoaded(base) { assertThat(it.expansions()).containsExactly(base) }
    }
    assertThat(expansionRepository.refreshes).isEmpty()
  }

  @Test
  fun loadsOnceTheKeyIsSaved() = runTest {
    connection.access = CatalogAccess.NoKey
    expansionRepository.expansions.value = Result.failure(IllegalStateException("no key"))

    presenter.test {
      awaitSettledItem(this@runTest)

      expansionRepository.expansions.value = stored(listOf(base))
      connection.access = CatalogAccess.Allowed

      assertThat(awaitSettledItem(this@runTest).expansions()).containsExactly(base)
      assertThat(expansionRepository.observedLists).containsExactly(Game.Pokemon to "en", Game.Pokemon to "en")
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun inDirectModeAnOldListIsRefreshedOnceWhenTheUserAsks() = runTest {
    val answer = CompletableDeferred<Result<Unit>>()
    expansionRepository.onRefresh = { _, _ -> answer.await() }
    expansionRepository.expansions.value = stored(listOf(base, jungle))

    presenter(CatalogMode.Direct).test {
      val state = awaitSettledItem(this@runTest)
      val offer = CatalogNotice.RefreshOffered(Instant.DISTANT_PAST, credits = 1)
      assertThat(state.catalog.offer).isEqualTo(offer)
      assertThat(expansionRepository.refreshes).isEmpty()

      state.eventSink(ExpansionsUiEvent.Refresh)
      val during = awaitSettledItem(this@runTest)
      assertThat(during.catalog.offer).isEqualTo(offer.copy(isRefreshing = true))
      during.eventSink(ExpansionsUiEvent.Refresh)

      answer.complete(Result.failure(IllegalStateException("offline")))
      val after = awaitSettledItem(this@runTest)
      assertThat(after.catalog.offer).isEqualTo(offer.copy(hasFailed = true))
      assertThat(after.expansions()).containsExactly(jungle, base)

      expansionRepository.onRefresh = { _, _ -> Result.success(Unit) }
      after.eventSink(ExpansionsUiEvent.Refresh)
      assertThat(awaitSettledItem(this@runTest).catalog.offer).isEqualTo(offer)
      cancelAndIgnoreRemainingEvents()
    }
    assertThat(expansionRepository.refreshes).containsExactly(Game.Pokemon to "en", Game.Pokemon to "en")
  }

  @Test
  fun theNoticeLeadsToTheKey() = runTest {
    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.OpenDirectModeSettings)

      assertThat(navigator.awaitNextScreen()).isEqualTo(SettingsScreen(SettingsScreen.Page.Scrydex))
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
  fun searchMatchesTheNameIgnoringCase() = testSearch("jUNg", jungle)

  @Test
  fun searchMatchesTheEnglishName() = testSearch("english", promo)

  @Test
  fun searchMatchesTheSeries() = testSearch("violet", obsidianFlames)

  @Test
  fun searchMatchesTheCode() = testSearch("obf", obsidianFlames)

  @Test
  fun searchWithoutAMatchShowsNothing() = testSearch("charizard")

  @Test
  fun blankSearchShowsEverything() = testSearch(" ", obsidianFlames, jungle, base, promo)

  @Test
  fun clearingTheSearchShowsEverythingAgain() = runTest {
    expansionRepository.expansions.value = stored(listOf(base, jungle))

    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.SearchUpdated("jungle"))
      val searched = awaitSettledItem(this@runTest)
      assertThat(searched.expansions()).containsExactly(jungle)

      searched.eventSink(ExpansionsUiEvent.SearchCleared)

      val cleared = awaitSettledItem(this@runTest)
      assertThat(cleared.query).isNull()
      assertThat(cleared.expansions()).containsExactly(jungle, base)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun changingTheCardStyleSavesAndShowsIt() = runTest {
    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.ChangeCardStyle(ExpansionCardStyle.Compact))

      assertThat(awaitSettledItem(this@runTest).expansionCardStyle).isEqualTo(ExpansionCardStyle.Compact)
      assertThat(displaySettings.expansionCardStyle).isEqualTo(ExpansionCardStyle.Compact)
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clickingAnExpansionOpensIt() = runTest {
    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.ExpansionClicked(jungle))

      assertThat(navigator.awaitNextScreen()).isEqualTo(ExpansionDetailScreen(expansionKey("base2")))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun clickingFavoritesOpensThem() = runTest {
    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.FavoritesClick)

      assertThat(navigator.awaitNextScreen()).isEqualTo(FavoritesScreen(Game.Pokemon))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun scope(selected: String) = LanguageScope(persistentListOf("en", "ja"), selected)

  private fun testLoaded(vararg expansions: Expansion, assertions: (ExpansionsUiState) -> Unit) = runTest {
    expansionRepository.expansions.value = stored(expansions.toList())

    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun testSearch(query: String, vararg expected: Expansion) = runTest {
    expansionRepository.expansions.value = stored(listOf(base, promo, jungle, obsidianFlames))

    presenter.test {
      awaitSettledItem(this@runTest).eventSink(ExpansionsUiEvent.SearchUpdated(query))

      val state = awaitSettledItem(this@runTest)
      assertThat(state.query).isEqualTo(query)
      assertThat(state.expansions()).isEqualTo(expected.toList())
      cancelAndIgnoreRemainingEvents()
    }
  }

  private fun ExpansionsUiState.expansions(): List<Expansion> = groups().flatMap { it.second }

  private fun ExpansionsUiState.groups(): List<Pair<String, List<Expansion>>> =
    checkNotNull(groups.dataOrNull).map { it.label.described() to it.expansions }

  private fun Label.described() = "$key(${args.joinToString()})"
}
