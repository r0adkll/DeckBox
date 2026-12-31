package app.deckbox.ui.filter.sheet

import app.deckbox.ui.filter.sheet.FieldSelection.Range
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

class FilterControlsTest {

  private val hp = 0.0..400.0
  private val cost = 0.0..4.0

  @Test
  fun anOpenBoundIsAtTheEndOfTheSlider() {
    assertThat(Range().handles(hp)).isEqualTo(0f..400f)
    assertThat(Range(min = 60.0).handles(hp)).isEqualTo(60f..400f)
    assertThat(Range(max = 60.0).handles(hp)).isEqualTo(0f..60f)
  }

  @Test
  fun aTypedBoundThatTheSliderCannotShowIsAsNearAsItCanBe() {
    assertThat(Range(min = 500.0).handles(hp)).isEqualTo(400f..400f)
    assertThat(Range(min = 200.0, max = 100.0).handles(hp)).isEqualTo(200f..200f)
  }

  @Test
  fun aHandleAtTheEndOfTheSliderIsAnOpenBound() {
    val range = Range(60.0, 340.0)

    assertThat(range.moveHandles(0f..340f, hp)).isEqualTo(Range(max = 340.0))
    assertThat(range.moveHandles(60f..400f, hp)).isEqualTo(Range(min = 60.0))
    assertThat(Range(1.0, 3.0).moveHandles(0f..3f, cost).moveHandles(0f..4f, cost)).isEqualTo(Range())
  }

  @Test
  fun aLongSliderMovesInTensAndAShortOneInOnes() {
    assertThat(Range().moveHandles(63f..400f, hp)).isEqualTo(Range(min = 60.0))
    assertThat(Range().moveHandles(0f..2.6f, cost)).isEqualTo(Range(max = 3.0))
  }

  @Test
  fun aHandleThatDidNotMoveKeepsItsBound() {
    assertThat(Range(65.0, 340.0).moveHandles(65f..200f, hp)).isEqualTo(Range(65.0, 200.0))
    assertThat(Range(60.0, 500.0).moveHandles(100f..400f, hp)).isEqualTo(Range(100.0, 500.0))
  }

  @Test
  fun aSingleChoiceReplacesItsValueAndAnyChoiceCanBeUndone() {
    val single = FilterControl.Chips(listOf("a", "b"), multiple = false)
    val multiple = single.copy(multiple = true)

    assertThat(single.toggle(setOf("a"), "b")).isEqualTo(setOf("b"))
    assertThat(multiple.toggle(setOf("a"), "b")).isEqualTo(setOf("a", "b"))
    listOf(single, multiple).forEach { assertThat(it.toggle(setOf("a"), "a")).isEqualTo(emptySet()) }
  }
}
