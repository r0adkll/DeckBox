package app.deckbox.network.demo

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import okio.Buffer

class DemoImagesTest {

  @Test
  fun `every image of the demo data can be drawn`() {
    val urls = DemoExpansions.flatMap { expansion ->
      listOfNotNull(expansion.expansion.logo, expansion.expansion.symbol) +
        expansion.cards.flatMap { card -> card.card.images.map { it.small } }
    }

    urls.forEach { url -> assertThat(DemoImages.draw(url), url).isNotNull() }
  }

  @Test
  fun `a card is a BMP file of the size its URL asks for`() {
    val image = DemoImages.card("sv3-125", "Fire", "Charizard ex")
    val file = DemoImages.draw(image.medium)!!

    val header = Buffer().write(file)
    assertThat(header.readUtf8(2)).isEqualTo("BM")
    assertThat(header.readIntLe()).isEqualTo(file.size)
    header.skip(12)
    assertThat(header.readIntLe()).isEqualTo(244)
    assertThat(header.readIntLe()).isEqualTo(340)
  }

  @Test
  fun `cards with other names look different`() {
    val one = DemoImages.draw(DemoImages.card("sv3-26", "Fire", "Charmander").small)!!
    val other = DemoImages.draw(DemoImages.card("sv3-26", "Fire", "Charmeleon").small)!!

    assertThat(one.toList()).isNotEqualTo(other.toList())
  }

  @Test
  fun `another URL is not drawn`() {
    assertThat(DemoImages.draw("https://example.com/card/1/Fire/sv3-125/Charizard")).isNull()
    assertThat(DemoImages.draw("deckbox-demo://nope/x")).isNull()
  }
}
