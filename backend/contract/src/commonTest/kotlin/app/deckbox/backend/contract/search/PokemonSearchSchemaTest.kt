package app.deckbox.backend.contract.search

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsAtLeast
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.containsOnly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

class PokemonSearchSchemaTest {

  private val fields = PokemonSearchSchema.fields.associateBy { it.id }

  /** Design 0001, section 7. There is no `evolvesTo`. */
  @Test
  fun `the fields are those the design lists`() {
    assertThat(PokemonSearchSchema.game).isEqualTo("pokemon")
    assertThat(PokemonSearchSchema.fields.map { it.id }).containsExactlyInAnyOrder(
      "types",
      "supertype",
      "subtypes",
      "rarity",
      "expansion",
      "hp",
      "retreatCost",
      "attackCost",
      "attackDamage",
      "weaknesses",
      "resistances",
      "evolvesFrom",
    )
  }

  @Test
  fun `each kind allows its own operators`() {
    val operators = PokemonSearchSchema.fields.groupBy({ it.kind }, { it.operators }).mapValues { it.value.toSet() }
    val choice = setOf(Operator.AnyOf, Operator.Equals, Operator.Not)

    assertThat(operators).containsOnly(
      FieldKind.Choice to setOf(choice),
      FieldKind.MultiChoice to setOf(choice),
      FieldKind.Range to setOf(setOf(Operator.Range, Operator.Not)),
      FieldKind.Text to setOf(setOf(Operator.Equals, Operator.Contains, Operator.Not)),
    )
  }

  @Test
  fun `exactly the ranges are numeric`() {
    assertThat(PokemonSearchSchema.fields.filter { it.numeric }.map { it.id })
      .containsExactlyInAnyOrder("hp", "retreatCost", "attackCost", "attackDamage")
    assertThat(PokemonSearchSchema.fields.all { it.numeric == (it.kind == FieldKind.Range) }).isTrue()
  }

  @Test
  fun `only evolvesFrom allows a contains match`() {
    assertThat(PokemonSearchSchema.fields.filter { Operator.Contains in it.operators }.map { it.id })
      .containsExactly("evolvesFrom")
  }

  @Test
  fun `only the ranges have bounds with these values`() {
    val bounds = PokemonSearchSchema.fields
      .filter { it.min != null || it.max != null }
      .associate { it.id to (it.min to it.max) }

    assertThat(bounds).containsOnly(
      "hp" to (0.0 to 400.0),
      "retreatCost" to (0.0 to 4.0),
      "attackCost" to (0.0 to 6.0),
      "attackDamage" to (0.0 to 300.0),
    )
  }

  @Test
  fun `every choice but the expansion has bundled options`() {
    assertThat(PokemonSearchSchema.fields.filter { it.options.isNotEmpty() }.map { it.id })
      .containsExactlyInAnyOrder("types", "supertype", "subtypes", "rarity", "weaknesses", "resistances")
  }

  @Test
  fun `options have no blanks or duplicates`() {
    PokemonSearchSchema.fields.forEach { field ->
      assertThat(field.options.filter { it.isBlank() || it != it.trim() }, field.id).isEmpty()
      assertThat(field.options.distinct(), field.id).isEqualTo(field.options)
    }
  }

  @Test
  fun `the closed lists are complete`() {
    val types = listOf(
      "Colorless",
      "Darkness",
      "Dragon",
      "Fairy",
      "Fighting",
      "Fire",
      "Grass",
      "Lightning",
      "Metal",
      "Psychic",
      "Water",
    )
    listOf("types", "weaknesses", "resistances").forEach { id ->
      assertThat(fields.getValue(id).options, id).isEqualTo(types)
    }
    assertThat(fields.getValue("supertype").options).containsExactly("Energy", "Pokémon", "Trainer")
  }

  @Test
  fun `the open lists have the values that deck rules and Scrydex's documentation name`() {
    assertThat(fields.getValue("subtypes").options)
      .containsAtLeast("Basic", "Stage 2", "ACE SPEC", "Radiant", "Prism Star", "MEGA", "GX")
    assertThat(fields.getValue("rarity").options).contains("Rare Holo")
  }

  @Test
  fun aSchemaIsFoundByTheSlugOfItsGame() {
    assertThat(searchSchemaOf("pokemon")).isEqualTo(PokemonSearchSchema)
    assertThat(searchSchemaOf("lorcana")).isNull()
  }
}
