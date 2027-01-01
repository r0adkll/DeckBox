package app.deckbox.decks.impl.export

import androidx.compose.ui.geometry.Offset
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.settings.ImageExportConfig
import app.deckbox.decks.impl.DeckTextTestCase
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import kotlin.test.Test

class ImageLayoutTest : DeckTextTestCase() {

  private val config = ImageExportConfig(maxColumns = 3, widthPx = 100, horizontalSpacing = 10, verticalSpacing = 20)
  private val cardHeight = 100 * CardAspectRatio

  @Test
  fun `the image has every section and Other last`() = deckTextTest { text ->
    fun card(id: String, supertype: String?) = testPokemonCard(id, name = id).let {
      it.copy(attributes = (it.attributes as CardAttributes.Pokemon).copy(supertype = supertype))
    }
    val deck = text.deckOf(
      listOf(
        card("x-1", null) to 1,
        card("x-2", "Energy") to 1,
        card("x-3", "Trainer") to 1,
        card("x-4", "Pokémon") to 1,
      ),
    )

    val drawn = text.sections.of(deck).flatMap { section -> section.items.flatMap { it.cards } }

    assertThat(drawn.map { it.card.key.id }).containsExactly("x-4", "x-3", "x-2", "x-1")
  }

  @Test
  fun `cards are placed row by row with the same space between all of them`() {
    val layout = ImageLayout(config, count = 4)

    assertThat((0..3).map { layout.positionOf(it) }).containsExactly(
      Offset(0f, 0f),
      Offset(110f, 0f),
      Offset(220f, 0f),
      Offset(0f, cardHeight + 20),
    )
    assertThat(layout.size.width).isEqualTo(320f)
    assertThat(layout.size.height).isEqualTo(cardHeight * 2 + 20)
  }

  @Test
  fun `a full row and a few cards leave no empty space`() {
    assertThat(ImageLayout(config, count = 3).size.height).isEqualTo(cardHeight)
    assertThat(ImageLayout(config, count = 2).size.width).isEqualTo(210f)
  }

  @Test
  fun `no cards make no image`() {
    assertFailure { ImageLayout(config, count = 0) }.isInstanceOf<IllegalArgumentException>()
  }
}
