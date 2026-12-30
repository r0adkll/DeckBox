package app.deckbox.core.games

import app.deckbox.core.cards.StoredJson
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.serialization.encodeToString

class GameTest {

  @Test
  fun `slugs are the ones Scrydex uses`() {
    assertThat(Game.entries.map { it.slug })
      .containsExactly("pokemon", "lorcana", "magicthegathering", "gundam", "onepiece", "riftbound")
  }

  @Test
  fun `every game is found by its slug and stored as its slug`() {
    Game.entries.forEach { game ->
      assertThat(Game.fromSlug(game.slug)).isEqualTo(game)
      assertThat(StoredJson.encodeToString(game)).isEqualTo("\"${game.slug}\"")
    }
  }

  @Test
  fun `an unknown slug has no game`() {
    listOf("", "Pokemon", "magic", "pokemon ").forEach { slug ->
      assertThat(Game.fromSlug(slug), name = slug).isNull()
    }
  }
}
