package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.PokemonNativeText
import app.deckbox.games.api.Label
import app.deckbox.games.api.RelatedCards
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

class PokemonRelatedCardsTest {

  @Test
  fun `an evolved pokemon has similar cards and the cards it evolves from`() {
    assertThat(related(pokemon("Charmeleon", evolvesFrom = "Charmander")))
      .containsExactly(similar("Charmeleon"), evolvesFrom("Charmander"))
  }

  @Test
  fun `a card that evolves from nothing known has only similar cards`() {
    val unknown = card("リザード", "sv1_ja-2", "Pokémon", listOf("Stage 1"), listOf(null), language = "ja")

    assertThat(related(trainer("Ultra Ball"))).containsExactly(similar("Ultra Ball"))
    assertThat(related(unknown)).containsExactly(similar("リザード"))
    assertThat(related(pokemon("Mew").unreadable())).containsExactly(similar("Mew"))
  }

  @Test
  fun `a note in the name is not searched for`() {
    assertThat(related(trainer("Professor's Research (Professor Oak)")))
      .containsExactly(similar("Professor's Research"))
    assertThat(related(trainer("(Unnamed)"))).isEmpty()
  }

  @Test
  fun `each name it evolves from has a row`() {
    val card = card("Fused", "x-1", "Pokémon", listOf("Stage 1"), listOf("First", null, "Second", "First"))

    assertThat(related(card)).containsExactly(similar("Fused"), evolvesFrom("First"), evolvesFrom("Second"))
  }

  @Test
  fun `a japanese card is searched by its printed names`() {
    assertThat(related(charmeleonJa(printed = listOf("ヒトカゲ"))))
      .containsExactly(similar("リザード"), evolvesFrom("ヒトカゲ"))
  }

  @Test
  fun `printed names that do not line up are not used`() {
    assertThat(related(charmeleonJa(printed = emptyList())))
      .containsExactly(similar("リザード"), evolvesFrom("Charmander"))
  }

  @Test
  fun `every query is one the backend accepts`() {
    related(pokemon("Charmeleon", evolvesFrom = "Charmander")).forEach { row ->
      row.query.clauses.forEach(::assertAllowedBySchema)
      assertThat(row.query.sort).isEqualTo(Sort.Release)
      assertThat(row.query.isDescending).isTrue()
    }
  }

  private fun related(card: Card) = PokemonGameDefinition.related(card)

  private fun charmeleonJa(printed: List<String>): Card {
    val card =
      card("リザード", "sv1_ja-2", "Pokémon", listOf("Stage 1"), listOf("Charmander"), "Charmeleon", language = "ja")
    val attributes = card.attributes as CardAttributes.Pokemon
    return card.copy(attributes = attributes.copy(native = PokemonNativeText(evolvesFrom = printed)))
  }

  private fun similar(name: String) =
    RelatedCards(Label(PokemonLabels.RELATED_SIMILAR), CardQuery(TextMatch(name, TextMatch.Mode.Contains)))

  private fun evolvesFrom(name: String) =
    RelatedCards(Label(PokemonLabels.RELATED_EVOLVES_FROM), CardQuery(TextMatch(name, TextMatch.Mode.Exact)))
}
