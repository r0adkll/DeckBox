package app.deckbox.games.pokemon.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.GenericSymbol
import app.deckbox.core.model.stack
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PokemonSymbolsTest {

  private val types = PokemonSearchSchema.fields.single { it.id == PokemonFieldIds.TYPES }.options

  @Test
  fun `every type of the schema has its own symbol with a text name`() {
    assertThat(types).isNotEmpty()
    types.forEach { type ->
      assertThat(PokemonGameUi.knows(type), type).isTrue()
      runComposeUiTest {
        setSymbols(type)

        onNodeWithContentDescription(type).assertIsDisplayed()
        assertThat(pixels(SYMBOL).toList(), type).isNotEqualTo(pixels(GENERIC).toList())
      }
    }
  }

  @Test
  fun `every symbol the definition names is known`() {
    val sections = PokemonGameDefinition.sections(PokemonGameDefinition.boards.single(), listOf(EnglishCard.stack()))

    assertThat(sections.mapNotNull { it.symbol }.filterNot { PokemonGameUi.knows(it) }).isEqualTo(emptyList())
  }

  @Test
  fun `an unknown token is drawn as a generic symbol`() = runComposeUiTest {
    assertThat(PokemonGameUi.knows("Cosmic")).isFalse()

    setSymbols("Cosmic")

    onNodeWithContentDescription("Cosmic").assertIsDisplayed()
    assertThat(pixels(SYMBOL).toList()).isEqualTo(pixels(GENERIC).toList())
  }

  /** The game's symbol for [token] above the generic one, whose description differs. */
  private fun ComposeUiTest.setSymbols(token: String) = setContent {
    DeckBoxTheme(useDarkColors = false) {
      Column {
        PokemonGameUi.Symbol(token, Modifier.size(48.dp).testTag(SYMBOL))
        GenericSymbol("$token ", Modifier.size(48.dp).testTag(GENERIC))
      }
    }
  }

  private fun ComposeUiTest.pixels(tag: String): IntArray = onNodeWithTag(tag).captureToImage().toPixelMap().buffer

  private companion object {
    const val SYMBOL = "symbol"
    const val GENERIC = "generic"
  }
}
