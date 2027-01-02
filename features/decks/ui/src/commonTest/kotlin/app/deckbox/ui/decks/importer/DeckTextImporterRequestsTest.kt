package app.deckbox.ui.decks.importer

import androidx.compose.ui.text.input.TextFieldValue
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.common.compose.widgets.CatalogStatusPresenter
import app.deckbox.common.test.catalog.FakeCatalogConnection
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.decks.impl.import.DefaultDeckTextParser
import app.deckbox.expansions.catalog.StoreCatalogExpansionRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.test.user.FakeUserDeckRepository
import app.deckbox.network.test.CatalogFixtures
import app.deckbox.network.test.FakeCatalogApi
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle

/** The requests of an import in direct mode, over the real parser, repositories and database. */
@OptIn(ExperimentalCoroutinesApi::class)
class DeckTextImporterRequestsTest {

  private val api = FakeCatalogApi().apply { remembersFailures = true }
  private val time = FakeFatherTime()
  private val decks = FakeUserDeckRepository()

  private val card = CatalogFixtures.CardsPage.value.items.first()
  private val line = "1 ${card.name} ${card.expansion.id} ${card.id.substringAfterLast('-')}"
  private val list = Call.GetExpansions(Game.Pokemon, "en")
  private val cards = Call.GetCards(Game.Pokemon, "en", listOf(card.id))

  @Test
  fun aLookUpThatFailedAndWasPaidForIsSentAgainOnlyByATap() = testDatabases { databases ->
    // Not the background one, whose work `advanceUntilIdle` does not wait for
    val scope = this
    val cardRepository = StoreCatalogCardRepository(api, databases.catalog, CatalogMode.Direct, time, scope)
    val expansions = StoreCatalogExpansionRepository(api, databases.catalog, CatalogMode.Direct, time, scope)

    // Each time the screen is opened it has a parser of its own
    fun presenter() = DeckTextImporterPresenter(
      navigator = FakeNavigator(screen),
      screen = screen,
      deckTextParser = DefaultDeckTextParser(
        cardRepository,
        expansions,
        CatalogMode.Direct,
        time,
        databases.dispatchers,
      ),
      deckRepository = decks,
      catalogStatusPresenter = CatalogStatusPresenter(FakeCatalogConnection(), CatalogMode.Direct, time, api),
    )

    api.onGetExpansions = { Result.failure(IllegalStateException("500")) }
    api.onGetCards = { Result.failure(IllegalStateException("500")) }
    presenter().test {
      val failed = type(scope).tap(DeckTextImporterUiEvent.Import, this, scope)
      assertThat(failed.isLookUpFailed).isTrue()
      assertThat(api.calls).containsExactly(list)
      assertThat(api.forgotten).isEmpty()

      api.onGetExpansions = { Result.success(CatalogFixtures.Expansions.value) }
      failed.tap(DeckTextImporterUiEvent.RetryLookUp, this, scope)
      assertThat(api.calls).containsExactly(list, list, cards)
      assertThat(api.forgotten.size).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }

    api.onGetCards = { Result.success(CardBatchDto(listOf(card))) }
    presenter().test {
      val ready = type(scope)
      assertThat(ready.isLookUpFailed).isFalse()
      assertThat(api.calls.size).isEqualTo(3)

      ready.eventSink(DeckTextImporterUiEvent.Import)
      advanceUntilIdle()
      assertThat(api.calls).containsExactly(list, list, cards, cards)
      assertThat(api.forgotten.size).isEqualTo(1)
      assertThat(decks.invocations.size).isEqualTo(1)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private val screen = DeckTextImporterScreen(Game.Pokemon)

  private suspend fun CircuitReceiveTurbine<DeckTextImporterUiState>.type(scope: TestScope): DeckTextImporterUiState {
    awaitItem().eventSink(DeckTextImporterUiEvent.TextFieldUpdated(TextFieldValue(line)))
    scope.advanceUntilIdle()
    return expectMostRecentItem()
  }

  private fun DeckTextImporterUiState.tap(
    event: DeckTextImporterUiEvent,
    turbine: CircuitReceiveTurbine<DeckTextImporterUiState>,
    scope: TestScope,
  ): DeckTextImporterUiState {
    eventSink(event)
    scope.advanceUntilIdle()
    return turbine.expectMostRecentItem()
  }
}
