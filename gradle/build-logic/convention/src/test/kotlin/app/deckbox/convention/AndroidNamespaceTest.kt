package app.deckbox.convention

import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidNamespaceTest {

  @Test
  fun `a top level module`() {
    assertEquals("app.deckbox.core", androidNamespace(":core"))
  }

  @Test
  fun `a nested module`() {
    assertEquals("app.deckbox.features.sharing.impl", androidNamespace(":features:sharing:impl"))
  }

  @Test
  fun `a dash becomes an underscore`() {
    assertEquals("app.deckbox.features.decks.public_ui", androidNamespace(":features:decks:public-ui"))
  }
}
