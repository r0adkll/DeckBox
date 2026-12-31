package app.deckbox.games.api

import app.deckbox.core.games.Game
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isNull
import assertk.assertions.isSameInstanceAs
import kotlin.test.Test

class GameDefinitionsTest {

  private val lorcana = FakeGameDefinition(Game.Lorcana)
  private val pokemon = FakeGameDefinition(Game.Pokemon)

  @Test
  fun `a game in the build has its own definition`() {
    val definitions = GameDefinitions(mapOf(Game.Lorcana to lorcana, Game.Pokemon to pokemon))

    assertThat(definitions[Game.Pokemon]).isSameInstanceAs(pokemon)
    assertThat(definitions[Game.Lorcana]).isSameInstanceAs(lorcana)
  }

  @Test
  fun `a game without a definition has none`() {
    val definitions = GameDefinitions(mapOf(Game.Pokemon to pokemon))

    assertThat(definitions[Game.Lorcana]).isNull()
    assertThat(GameDefinitions(emptyMap()).all).isEmpty()
  }

  @Test
  fun `all definitions are in the order of the games whatever order they are contributed in`() {
    val inOrder = listOf(lorcana, pokemon).sortedBy { it.game.ordinal }

    for (contributed in listOf(inOrder, inOrder.reversed())) {
      assertThat(GameDefinitions(contributed.associateBy { it.game }).all)
        .containsExactly(*inOrder.toTypedArray())
    }
  }
}
