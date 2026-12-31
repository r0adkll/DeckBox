package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.Clause
import app.deckbox.core.cards.stack
import app.deckbox.games.api.Label
import app.deckbox.games.api.Picker
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class PokemonPickersTest {

  private val charmander = pokemon("Charmander")

  @Test
  fun `the pickers that are about no card`() {
    assertThat(PokemonGameDefinition.pickers).containsExactly(
      Picker("pokemon", Label(PokemonLabels.PICKER_POKEMON), listOf(Clause.Equals("supertype", "Pokémon"))),
      Picker("trainer", Label(PokemonLabels.PICKER_TRAINER), listOf(Clause.Equals("supertype", "Trainer"))),
      Picker("energy", Label(PokemonLabels.PICKER_ENERGY), listOf(Clause.Equals("supertype", "Energy"))),
      Picker(
        id = "basic-energy",
        label = Label(PokemonLabels.PICKER_BASIC_ENERGY),
        clauses = listOf(Clause.Equals("supertype", "Energy"), Clause.Equals("subtypes", "Basic")),
      ),
    )
  }

  @Test
  fun `a pokemon has a picker for the cards that evolve from it`() {
    assertThat(PokemonGameDefinition.pickers(charmander)).containsExactly(
      Picker(
        id = "evolves-from:Charmander",
        label = Label(PokemonLabels.PICKER_EVOLVES_FROM, listOf("Charmander")),
        clauses = listOf(Clause.Equals("evolvesFrom", "Charmander")),
      ),
    )
  }

  @Test
  fun `evolutions of a japanese card are picked by its english name`() {
    assertThat(PokemonGameDefinition.pickers(japanesePokemon("ヒトカゲ", nameEn = "Charmander")))
      .isEqualTo(PokemonGameDefinition.pickers(charmander))
    assertThat(PokemonGameDefinition.pickers(japanesePokemon("ヒトカゲ", nameEn = null))).isEmpty()
  }

  @Test
  fun `a card that is not a readable pokemon has no picker`() {
    listOf(trainer("Arven"), energy("Basic Fire Energy"), charmander.unreadable()).forEach { card ->
      assertThat(PokemonGameDefinition.pickers(card), card.name).isEmpty()
    }
  }

  @Test
  fun `every picker is found again by its id`() {
    val pickers = PokemonGameDefinition.pickers + PokemonGameDefinition.pickers(charmander) +
      PokemonGameDefinition.pickers(pokemon("Type: Null"))

    assertThat(pickers.map { PokemonGameDefinition.picker(it.id) }).isEqualTo(pickers)
  }

  @Test
  fun `an unknown id has no picker`() {
    listOf("", "leader", "evolves-from", "evolves-from:", "evolves-from: ").forEach { id ->
      assertThat(PokemonGameDefinition.picker(id), "'$id'").isNull()
    }
  }

  @Test
  fun `every picker and board uses what the schema and definition have`() {
    (PokemonGameDefinition.pickers + PokemonGameDefinition.pickers(charmander))
      .flatMap { it.clauses }
      .forEach(::assertAllowedBySchema)
    val decks = listOf(emptyList(), listOf(pokemon("Charmander", types = listOf("Fire")).stack()))
    val tips = decks.flatMap { PokemonGameDefinition.sections(MainBoard, it) }.mapNotNull { it.tip?.pickerId }
    val boards = PokemonGameDefinition.boards.mapNotNull { it.pickerId }
    (tips + boards).forEach { id -> assertThat(PokemonGameDefinition.picker(id)?.id).isEqualTo(id) }
  }

  @Test
  fun `the schema check refuses a wrong field and operator and value`() {
    listOf(
      Clause.Equals("artist", "Ken Sugimori"),
      Clause.Contains("supertype", "Trainer"),
      Clause.Equals("supertype", "Pokemon"),
      Clause.Contains("evolvesFrom", " "),
    ).forEach { clause -> assertFailure { assertAllowedBySchema(clause) } }
  }
}
