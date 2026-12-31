package app.deckbox.ui.pricing

import kotlin.test.Test

/** Draws every state, to compare with `docs/design/assets/0004/value-summary.svg`. */
class ValueSummaryRenderTest {

  @Test
  fun everyState() = ValueStates.forEach { (name, state) ->
    render("value-summary-$name") { Events().ValueSummary(state) }
  }
}
