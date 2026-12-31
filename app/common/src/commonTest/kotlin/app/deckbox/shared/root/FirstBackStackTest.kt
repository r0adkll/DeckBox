package app.deckbox.shared.root

import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.screen.DecksScreen
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

class FirstBackStackTest {

  @Test
  fun aFreshStartOpensThePokemonDecks() {
    assertThat(firstBackStack()).containsExactly(DecksScreen(Game.Pokemon))
  }
}
