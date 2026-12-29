package app.deckbox.core.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class SearchFilterTest {

  @Test
  fun `attack damage with + returns raw number`() {
    // given
    val attack = Card.Attack(
      cost = null,
      name = "",
      text = null,
      damage = "40+",
      convertedEnergyCost = 0,
    )

    // when
    val result = attack.damageAmount

    // then
    assertThat(result).isEqualTo(40)
  }
}
