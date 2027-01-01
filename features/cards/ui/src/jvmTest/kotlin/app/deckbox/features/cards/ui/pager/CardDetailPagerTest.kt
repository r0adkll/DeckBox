package app.deckbox.features.cards.ui.pager

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.features.cards.api.screen.CardDetailScreen
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.presenterOf
import com.slack.circuit.runtime.ui.ui
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CardDetailPagerTest {

  @Test
  fun aCardWithoutAnImageIsInTheIndicatorByItsName() = runComposeUiTest {
    val cards = listOf(
      testPokemonCard("base1-4", "Charizard"),
      testPokemonCard("base1-58", "Pikachu").copy(images = emptyList()),
    ).map { CardDetailScreen(it) }
    val circuit = Circuit.Builder()
      .addPresenter<CardDetailScreen, CircuitUiState> { _, _, _ -> presenterOf { object : CircuitUiState {} } }
      .addUiFactory { screen, _ ->
        ui<CircuitUiState> { _, modifier -> Text("Page of ${(screen as CardDetailScreen).cardName}", modifier) }
      }
      .build()

    setContent {
      CircuitCompositionLocals(circuit) {
        DeckBoxTheme {
          CardDetailPager(CardDetailPagerUiState(Navigator.NoOp, CardDetailPage(cards.last(), cards)) {})
        }
      }
    }

    onNodeWithText("Page of Pikachu").assertIsDisplayed()
    onNodeWithContentDescription("Pikachu").assertIsDisplayed()
  }
}
