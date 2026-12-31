package app.deckbox.ui.pricing

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import kotlin.test.Test

class PriceLabelsTest {

  @Test
  fun anUnknownVariantIsSplitAtItsCapitals() {
    mapOf(
      "reverseHolofoil" to "Reverse Holofoil",
      "foil" to "Foil",
      "redMangaAltArt" to "Red Manga Alt Art",
      "promo2024Stamp" to "Promo2024 Stamp",
      "someVIPFoil" to "Some VIP Foil",
      "Already Titled" to "Already Titled",
      "snake_case" to "Snake Case",
      "_" to "_",
      "" to "",
    ).forEach { (name, label) -> assertThat(titleCased(name), name).isEqualTo(label) }
  }

  @Test
  fun conditionsAreInAFixedOrderWithUnknownOnesLast() {
    assertThat(listOf("X", "DM", "HP", "MP", "LP", "NM", "A").sortedBy(::conditionRank))
      .containsExactly("NM", "LP", "MP", "HP", "DM", "X", "A")
  }
}
