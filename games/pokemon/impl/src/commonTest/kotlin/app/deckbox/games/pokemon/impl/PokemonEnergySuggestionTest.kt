package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.games.api.CardSuggestion
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class PokemonEnergySuggestionTest {

  private val charmander = pokemon("Charmander", "sv3pt5-4", types = listOf("Fire"))
  private val squirtle = pokemon("Squirtle", "sv3pt5-7", types = listOf("Water"))

  @Test
  fun `the empty energy section suggests the leading type and opens the basic energy picker`() {
    assertThat(energyTip(squirtle.stack(1), charmander.stack(4), trainer("Arven").stack(4))).isEqualTo(
      DeckTip(
        label = Label(PokemonLabels.TIP_ENERGY),
        pickerId = "basic-energy",
        suggestion = CardSuggestion(
          label = Label(PokemonLabels.SUGGESTION_BASIC_ENERGY, listOf("14", "Fire")),
          count = 14,
          card = CardKey("pokemon:en:sve-2"),
        ),
      ),
    )
  }

  @Test
  fun `the count is the space left on the board`() {
    val filler = trainer("Arven")

    assertThat(suggestion(charmander.stack(4), filler.stack(41))?.count).isEqualTo(14)
    assertThat(suggestion(charmander.stack(4), filler.stack(44))?.count).isEqualTo(12)
    assertThat(suggestion(charmander.stack(4), filler.stack(44))?.label?.args).isEqualTo(listOf("12", "Fire"))
    assertThat(suggestion(charmander.stack(4), filler.stack(55))?.count).isEqualTo(1)
    assertNoSuggestion(charmander.stack(4), filler.stack(56))
    assertNoSuggestion(charmander.stack(4), filler.stack(60))
  }

  @Test
  fun `each type with a basic energy has its own card`() {
    val types = listOf("Grass", "Fire", "Water", "Lightning", "Psychic", "Fighting", "Darkness", "Metal")

    types.forEachIndexed { index, type ->
      assertThat(suggestion(pokemon("Mew", types = listOf(type)).stack())?.card, type)
        .isEqualTo(CardKey("pokemon:en:sve-${index + 1}"))
    }
  }

  @Test
  fun `a leading type without a basic energy has no suggestion`() {
    listOf("Colorless", "Dragon", "Fairy", "Cosmic").forEach { type ->
      assertNoSuggestion(pokemon("Eevee", types = listOf(type)).stack(2), charmander.stack())
    }
  }

  @Test
  fun `a pokemon with two types counts for both and the first type wins a tie`() {
    val volcanion = pokemon("Volcanion", "xy11-25", types = listOf("Fire", "Water"))

    assertThat(typeOf(volcanion.stack(2), squirtle.stack(1))).isEqualTo("Water")
    assertThat(typeOf(volcanion.stack(2))).isEqualTo("Fire")
    assertThat(typeOf(squirtle.stack(3), charmander.stack(3))).isEqualTo("Water")
  }

  @Test
  fun `only known types of pokemon count`() {
    val typedTrainer = card("Fossil", "x-1", "Trainer", listOf("Item"), types = listOf("Water"))
    val unknownType = pokemon("ミュウ", types = listOf(null))

    assertNoSuggestion()
    assertNoSuggestion(typedTrainer.stack(4))
    assertNoSuggestion(unknownType.stack(4), charmander.unreadable().stack())
    assertThat(typeOf(typedTrainer.stack(4), unknownType.stack(4), charmander.stack(1))).isEqualTo("Fire")
  }

  @Test
  fun `a deck with energy has no tip`() {
    val special = energy("Double Turbo Energy", subtypes = listOf("Special"))

    assertThat(energyTip(charmander.stack(), special.stack())).isNull()
  }

  private fun energyTip(vararg cards: Stacked<Card>): DeckTip? =
    PokemonGameDefinition.sections(MainBoard, cards.toList()).single { it.id == "energy" }.tip

  private fun suggestion(vararg cards: Stacked<Card>) = energyTip(*cards)?.suggestion

  private fun typeOf(vararg cards: Stacked<Card>) = suggestion(*cards)?.label?.args?.last()

  private fun assertNoSuggestion(vararg cards: Stacked<Card>) {
    assertThat(energyTip(*cards)).isEqualTo(DeckTip(Label(PokemonLabels.TIP_ENERGY), "energy", suggestion = null))
  }
}
