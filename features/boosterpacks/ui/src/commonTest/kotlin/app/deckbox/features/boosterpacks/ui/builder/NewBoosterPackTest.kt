package app.deckbox.features.boosterpacks.ui.builder

import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.common.test.turbine.awaitSettledItem
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.features.boosterpacks.impl.user.DatabaseUserBoosterPackRepository
import app.deckbox.features.boosterpacks.ui.card
import app.deckbox.features.cards.test.catalog.FakeCatalogCardRepository
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.catalog.NoChargedFailures
import app.deckbox.ui.pricing.ValuePresenter
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.flow.first

/** The builder over the real repository and user database. */
class NewBoosterPackTest {

  private val catalog = FakeCatalogCardRepository()
  private val potion = card("sv3-190", "Potion", "Trainer")

  /** Issue #511: a new pack stayed on loading, and did not follow its first change. */
  @Test
  fun aNewPackLoadsAndFollowsItsChangesWithoutARequest() = testDatabases { databases ->
    val repository =
      DatabaseUserBoosterPackRepository(databases.userReader, databases.userWriter, catalog, FakeFatherTime())
    val screen = BoosterPackBuilderScreen(repository.createDraft(Game.Pokemon))
    val presenter = BoosterPackBuilderPresenter(
      navigator = FakeNavigator(screen),
      screen = screen,
      repository = repository,
      deckRepository = FakeUserDeckRepository(),
      games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition)),
      dispatcherProvider = databases.dispatchers,
      valuePresenter = ValuePresenter(
        CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Backend, FakeFatherTime(), NoChargedFailures),
      ),
    )

    presenter.test {
      val draft = awaitSettledItem(this@testDatabases)
      assertThat(draft.pack.dataOrNull).isNotNull()
      assertThat(draft.pack.dataOrNull?.boosterPack?.name).isNull()
      assertThat(repository.observeBoosterPacks().first()).isEmpty()

      draft.eventSink(BoosterPackBuilderUiEvent.EditName("Starters"))
      assertThat(awaitSettledItem(this@testDatabases).pack.dataOrNull?.boosterPack?.name).isEqualTo("Starters")

      // As Browse and card detail do
      repository.addCards(screen.id, listOf(potion.stack()))
      val withCard = awaitSettledItem(this@testDatabases)
      assertThat(withCard.pack.dataOrNull!!.sections.flatMap { it.items })
        .containsExactly(DeckItem.Single(potion.stack()))

      withCard.eventSink(BoosterPackBuilderUiEvent.IncrementCard(potion))
      assertThat(awaitSettledItem(this@testDatabases).pack.dataOrNull!!.sections.flatMap { it.items })
        .containsExactly(DeckItem.Single(potion.stack(2)))
    }

    assertThat(catalog.observedCards).isEmpty()
    assertThat(catalog.refreshes).isEmpty()
    assertThat(catalog.priceRefreshes).isEmpty()
    assertThat(catalog.pagedListings).isEmpty()
  }
}
