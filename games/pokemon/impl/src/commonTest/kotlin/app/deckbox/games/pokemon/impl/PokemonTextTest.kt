package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.games.api.TextPart
import app.deckbox.games.api.TextPart.Plain
import app.deckbox.games.api.TextPart.Symbol
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import kotlin.test.Test

class PokemonTextTest {

  @Test
  fun `symbols are split from the text around them`() {
    assertThat(parse("Discard a {R} Energy, then [W][C]."))
      .containsExactly(
        Plain("Discard a "),
        Symbol("Fire"),
        Plain(" Energy, then "),
        Symbol("Water"),
        Symbol("Colorless"),
        Plain("."),
      )
  }

  @Test
  fun `letters stand for exactly the types of the schema`() {
    val types = PokemonSearchSchema.fields.single { it.id == PokemonFieldIds.TYPES }.options

    assertThat("CDNYFRGLMPW".flatMap { parse("{$it}") })
      .containsExactlyInAnyOrder(*types.map { Symbol(it) }.toTypedArray())
    types.forEach { assertThat(parse("[$it]"), it).containsExactly(Symbol(it)) }
  }

  @Test
  fun `an unknown letter is a symbol with its own token`() {
    assertThat(parse("Attach {Q}")).containsExactly(Plain("Attach "), Symbol("Q"))
  }

  @Test
  fun `other brackets are plain text`() {
    listOf("[Ability] Draw 2 cards.", "{r}", "[R}", "{}", "a [b", "[Once a turn]", "Fire (R)").forEach { text ->
      assertThat(parse(text), text).containsExactly(Plain(text))
    }
  }

  @Test
  fun `text without symbols is one part`() {
    assertThat(parse("山札を切る。\nDraw 3 cards.")).containsExactly(Plain("山札を切る。\nDraw 3 cards."))
    assertThat(parse("")).isEmpty()
  }

  private fun parse(text: String): List<TextPart> = PokemonGameDefinition.parseText(text)
}
