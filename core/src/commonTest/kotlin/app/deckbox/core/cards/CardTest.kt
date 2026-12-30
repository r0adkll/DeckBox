package app.deckbox.core.cards

import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.datetime.Instant

class CardTest {

  private val variant = CardVariant(name = "normal", images = emptyList(), attributes = VariantAttributes())
  private val fetchedAt = Instant.fromEpochSeconds(1)
  private val graded = Price.Graded("PSA", "10", market = 9.0, low = null, mid = null, high = null, currency = "USD")

  @Test
  fun `a card reads its game and language from its key`() {
    val card = JapaneseCard.copy(key = CardKey("lorcana:de:ROJ-6"))
    assertThat(card.game).isEqualTo(Game.Lorcana)
    assertThat(card.language).isEqualTo("de")
  }

  @Test
  fun `an expansion reads its game and language from its key`() {
    val expansion = Expansion(
      key = ExpansionKey("pokemon:ja:sv10_ja"),
      name = "ロケット団の栄光",
      nameEn = null,
      code = null,
      series = null,
      type = null,
      total = null,
      printedTotal = null,
      releaseDate = null,
      logo = null,
      symbol = null,
    )
    assertThat(expansion.game).isEqualTo(Game.Pokemon)
    assertThat(expansion.language).isEqualTo("ja")
  }

  @Test
  fun `raw prices and their fetch time are set together`() {
    assertFailure { variant.copy(rawPrices = emptyList()) }.isInstanceOf<IllegalArgumentException>()
    assertFailure { variant.copy(pricesFetchedAt = fetchedAt) }.isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun `graded prices are never set without raw prices`() {
    assertFailure { variant.copy(gradedPrices = emptyList()) }.isInstanceOf<IllegalArgumentException>()
    assertFailure { variant.copy(gradedPrices = listOf(graded)) }.isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun `raw prices do not require graded prices`() {
    val fetched = variant.copy(rawPrices = emptyList(), pricesFetchedAt = fetchedAt)
    assertThat(fetched.gradedPrices).isNull()
    assertThat(fetched.copy(gradedPrices = emptyList()).gradedPrices).isEqualTo(emptyList())
    assertThat(fetched.copy(gradedPrices = listOf(graded)).gradedPrices).isEqualTo(listOf(graded))
  }

  @Test
  fun `fetched and empty is not never fetched`() {
    val fetched = variant.copy(rawPrices = emptyList(), pricesFetchedAt = fetchedAt)
    assertThat(fetched.rawPrices).isEqualTo(emptyList())
    assertThat(fetched.gradedPrices).isEqualTo(null)
  }
}
