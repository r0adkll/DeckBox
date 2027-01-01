package app.deckbox.features.cards.ui.favorites

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.settings.CardGridStyle
import assertk.assertThat
import assertk.assertions.containsExactly
import com.slack.circuit.overlay.ContentWithOverlays
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class FavoritesTest {

  private val charizard = testPokemonCard("base1-4", "Charizard")
  private val events = mutableListOf<FavoritesUiEvent>()

  @Test
  fun aCardCanBeOpened() = runComposeUiTest {
    setScreen(LoadState.Loaded(listOf(charizard)))

    onNodeWithText("Favorites").assertExists()
    onNodeWithContentDescription("Charizard").performClick()

    assertThat(events).containsExactly(FavoritesUiEvent.CardClick(charizard))
  }

  @Test
  fun onlyTheJapaneseFavoritesHaveABadge() = runComposeUiTest {
    val japanese = testPokemonCard("sv3_ja-11", "ヒトカゲ", language = "ja").copy(nameEn = "Charmander")
    setScreen(LoadState.Loaded(listOf(charizard, japanese)))

    onNodeWithText("ヒトカゲ, Charmander, Japanese").assertExists()
    onNodeWithContentDescription("Charizard").assertTextEquals()
  }

  @Test
  fun anEmptyListSaysSo() = runComposeUiTest {
    setScreen(LoadState.Loaded(emptyList()))

    onNodeWithText("A Snorlax has blocked the path.\nPlease try another way.").assertExists()
  }

  private fun ComposeUiTest.setScreen(cards: LoadState<out List<Card>>) = setContent {
    DeckBoxTheme(useDarkColors = false) {
      ContentWithOverlays {
        Favorites(FavoritesUiState(cards, collected = emptyMap(), CardGridStyle.Small, eventSink = events::add))
      }
    }
  }
}
