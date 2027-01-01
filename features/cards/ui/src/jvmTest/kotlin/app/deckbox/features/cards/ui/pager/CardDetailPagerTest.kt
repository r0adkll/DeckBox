package app.deckbox.features.cards.ui.pager

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.CardKey
import app.deckbox.core.games.Game
import app.deckbox.features.cards.api.screen.CardDetailScreen
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.presenterOf
import com.slack.circuit.runtime.ui.ui
import kotlin.test.Test

/** The pager with a stand-in for card detail, which shows the card's name. */
@OptIn(ExperimentalTestApi::class)
class CardDetailPagerTest {

  /** Without images, which a card of the multi-game model can lack. */
  private val cards = (1..40).map { CardDetailScreen(CardKey.of(Game.Pokemon, "en", "base1-$it"), "Card $it") }
  private val events = mutableListOf<CardDetailPagerUiEvent>()

  private data class Shown(val name: String) : CircuitUiState

  private val circuit = Circuit.Builder()
    .addPresenterFactory { screen, _, _ -> presenterOf { Shown((screen as CardDetailScreen).cardName) } }
    .addUiFactory { _, _ -> ui<Shown> { state, modifier -> Text(state.name, modifier) } }
    .build()

  @Test
  fun startsAtTheTappedCardAndStaysThereAsMoreLoad() = runComposeUiTest {
    var page by mutableStateOf(CardDetailPage(cards[29], listOf(cards[29])))
    setContent {
      CircuitCompositionLocals(circuit) {
        DeckBoxTheme(useDarkColors = false) {
          Surface(Modifier.size(400.dp, 800.dp)) {
            CardDetailPager(CardDetailPagerUiState(Navigator.NoOp, page, events::add))
          }
        }
      }
    }
    onNodeWithText("Card 30").assertIsDisplayed()

    page = page.copy(screens = cards.take(31))
    waitForIdle()
    onNodeWithText("Card 30").assertIsDisplayed()
    assertThat(events.last()).isEqualTo(CardDetailPagerUiEvent.PageShown(29))

    onNodeWithContentDescription("Card 31").performClick()
    waitForIdle()
    page = page.copy(screens = cards)
    waitForIdle()
    onNodeWithText("Card 31").assertIsDisplayed()
    assertThat(events.last()).isEqualTo(CardDetailPagerUiEvent.PageShown(30))
  }

  @Test
  fun aCardWithoutAnImageIsInTheIndicatorByItsName() = runComposeUiTest {
    val cards = listOf(
      testPokemonCard("base1-4", "Charizard"),
      testPokemonCard("base1-58", "Pikachu").copy(images = emptyList()),
    ).map { CardDetailScreen(it) }

    setContent {
      CircuitCompositionLocals(circuit) {
        DeckBoxTheme {
          CardDetailPager(CardDetailPagerUiState(Navigator.NoOp, CardDetailPage(cards.last(), cards)) {})
        }
      }
    }

    onNodeWithText("Pikachu").assertIsDisplayed()
    onNodeWithContentDescription("Pikachu").assertIsDisplayed()
  }
}
