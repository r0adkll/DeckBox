package app.deckbox.features.cards.ui.favorites

import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.settings.CardGridStyle
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.cards.api.user.FavoriteRepository
import app.deckbox.features.cards.test.user.FakeFavoriteRepository
import app.deckbox.features.collection.test.user.FakeUserCollectionRepository
import app.deckbox.features.settings.test.FakeDisplaySettings
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest

/** The presenter takes no catalog repository, so every test here is one without the catalog. */
class FavoritesPresenterTest {

  private val screen = FavoritesScreen(Game.Pokemon)
  private val navigator = FakeNavigator(screen)
  private val favorites = FakeFavoriteRepository()
  private val collection = FakeUserCollectionRepository()
  private val settings = FakeDisplaySettings()

  private val charizard = testPokemonCard("base1-4")
  private val japanese = testPokemonCard("sv3_ja-1", language = "ja")
  private val lorcana = charizard.copy(key = CardKey.of(Game.Lorcana, "en", "1-1"))

  @Test
  fun listsTheFavoritesOfTheGameInEveryLanguage() {
    favorites.favorites.value = listOf(japanese, lorcana, charizard)

    testSettled { state -> assertThat(state.cards.dataOrNull).isEqualTo(listOf(japanese, charizard)) }
  }

  @Test
  fun startsLoadingAndHasNoCardsWhenNothingIsMarked() = runTest {
    presenter().test {
      assertThat(awaitItem().cards).isEqualTo(LoadState.Loading)
      assertThat(awaitSettledItem(this@runTest).cards.dataOrNull).isEqualTo(emptyList())
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun followsWhatIsMarked() = runTest {
    favorites.favorites.value = listOf(charizard)

    presenter().test {
      awaitSettledItem(this@runTest)

      favorites.add(japanese)
      assertThat(awaitSettledItem(this@runTest).cards.dataOrNull).isEqualTo(listOf(japanese, charizard))

      favorites.remove(charizard.key)
      assertThat(awaitSettledItem(this@runTest).cards.dataOrNull).isEqualTo(listOf(japanese))
      cancelAndIgnoreRemainingEvents()
    }
  }

  @Test
  fun favoritesThatCannotBeReadAreAnError() {
    val broken = object : FavoriteRepository by favorites {
      override fun observeFavorites(game: Game): Flow<List<Card>> = flow { error("broken") }
    }

    testSettled(presenter(broken)) { state -> assertThat(state.cards).isEqualTo(LoadState.Error) }
  }

  @Test
  fun showsWhatTheUserOwnsInTheGridStyleOfExpansions() {
    collection.counts.value = mapOf(charizard.key to 2)
    settings.expansionCardGridStyle = CardGridStyle.Large

    testSettled { state ->
      assertThat(state.collected).isEqualTo(mapOf(charizard.key to 2))
      assertThat(state.cardGridStyle).isEqualTo(CardGridStyle.Large)
    }
  }

  @Test
  fun aCardOpensInThePagerOfFavorites() = testSettled { state ->
    state.eventSink(FavoritesUiEvent.CardClick(charizard))

    assertThat(navigator.awaitNextScreen())
      .isEqualTo(CardDetailPagerScreen(PagedCards.AsFavorites(CardDetailScreen(charizard), Game.Pokemon)))
  }

  @Test
  fun navigateBackPops() = testSettled { state ->
    state.eventSink(FavoritesUiEvent.NavigateBack)

    navigator.awaitPop()
  }

  private fun presenter(favorites: FavoriteRepository = this.favorites) = FavoritesPresenter(
    navigator = navigator,
    screen = screen,
    favoriteRepository = favorites,
    collectionRepository = collection,
    settings = settings,
  )

  private fun testSettled(
    presenter: FavoritesPresenter = presenter(),
    assertions: suspend (FavoritesUiState) -> Unit,
  ) = runTest {
    presenter.test {
      assertions(awaitSettledItem(this@runTest))
      cancelAndIgnoreRemainingEvents()
    }
  }
}
