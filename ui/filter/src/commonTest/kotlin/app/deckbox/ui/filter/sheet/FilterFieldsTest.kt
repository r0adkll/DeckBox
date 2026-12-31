package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.SearchField
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.games.api.ControlHint
import app.deckbox.games.api.FilterPresentation
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.impl.PokemonLabels
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import assertk.assertions.isNotNull
import kotlin.test.Test

class FilterFieldsTest {

  private val choice = setOf(Operator.AnyOf, Operator.Equals)

  @Test
  fun everyPokemonFieldAppearsOnceWithALabelKey() {
    val groups = filterGroups(PokemonSearchSchema, PokemonGameDefinition.filterPresentation, emptyList())
    val fields = groups.flatMap { it.fields }

    assertThat(fields.map { it.id })
      .containsExactlyInAnyOrder(*PokemonSearchSchema.fields.map { it.id }.toTypedArray())
    (fields.map { it.labelKey } + groups.map { it.labelKey }).forEach { key ->
      assertThat(key).isNotNull().isIn(*PokemonLabels.all.toTypedArray())
    }
  }

  @Test
  fun pokemonFieldsAreInTheOrderOfItsPresentation() {
    val expansions = listOf(expansion("sv3"), expansion("base1"))

    val groups = filterGroups(PokemonSearchSchema, PokemonGameDefinition.filterPresentation, expansions)

    fun options(id: String) = PokemonSearchSchema.fields.single { it.id == id }.options
    assertThat(groups.map { it.labelKey }).containsExactly(
      PokemonLabels.FILTER_GROUP_CARD,
      PokemonLabels.FILTER_GROUP_PRINT,
      PokemonLabels.FILTER_GROUP_BATTLE,
    )
    assertThat(groups.flatMap { it.fields }.map { it.id to it.control }).containsExactly(
      "supertype" to FilterControl.Chips(options("supertype"), multiple = true),
      "types" to FilterControl.Symbols(options("types"), multiple = true),
      "subtypes" to FilterControl.Options(options("subtypes"), multiple = true),
      "hp" to FilterControl.Range(0.0..400.0),
      "evolvesFrom" to FilterControl.Text,
      "expansion" to FilterControl.Expansions(expansions, multiple = true),
      "rarity" to FilterControl.Options(options("rarity"), multiple = true),
      "attackCost" to FilterControl.Range(0.0..6.0),
      "attackDamage" to FilterControl.Range(0.0..300.0),
      "weaknesses" to FilterControl.Symbols(options("weaknesses"), multiple = true),
      "resistances" to FilterControl.Symbols(options("resistances"), multiple = true),
      "retreatCost" to FilterControl.Range(0.0..4.0),
    )
  }

  @Test
  fun aFieldWithNoPresentationIsLastUnderMore() {
    val schema = SearchSchema("test", listOf("new", "b", "newer", "a").map { SearchField(it, FieldKind.Text, choice) })
    val presentation = mapOf(
      "a" to FilterPresentation("label_a", "group", order = 1),
      "b" to FilterPresentation("label_b", "group", order = 2),
      "gone" to FilterPresentation("label_gone", "group", order = 0),
    )

    assertThat(filterGroups(schema, presentation, emptyList())).containsExactly(
      FilterGroup(
        "group",
        listOf(FilterField("a", "label_a", FilterControl.Text), FilterField("b", "label_b", FilterControl.Text)),
      ),
      FilterGroup(
        labelKey = null,
        listOf(FilterField("new", null, FilterControl.Text), FilterField("newer", null, FilterControl.Text)),
      ),
    )
  }

  @Test
  fun aGroupStandsWhereItsFirstFieldDoes() {
    val schema = SearchSchema("test", listOf("a", "b", "c").map { SearchField(it, FieldKind.Text, choice) })
    val presentation = mapOf(
      "a" to FilterPresentation("a", "second", order = 2),
      "b" to FilterPresentation("b", "first", order = 3),
      "c" to FilterPresentation("c", "first", order = 1),
    )

    assertThat(filterGroups(schema, presentation, emptyList()).map { it.labelKey to it.fields.map { f -> f.id } })
      .containsExactly("first" to listOf("c", "b"), "second" to listOf("a"))
  }

  @Test
  fun theKindDecidesTheControlWhenTheHintIsAutoOrDoesNotSuitIt() {
    val few = List(12) { "$it" }
    val many = List(13) { "$it" }

    assertThat(controlOf(SearchField("f", FieldKind.Choice, choice, options = few), ControlHint.Auto))
      .isEqualTo(FilterControl.Chips(few, multiple = true))
    assertThat(controlOf(SearchField("f", FieldKind.MultiChoice, choice, options = many), ControlHint.Auto))
      .isEqualTo(FilterControl.Options(many, multiple = true))
    assertThat(controlOf(SearchField("f", FieldKind.Choice, choice, options = few), ControlHint.Range))
      .isEqualTo(FilterControl.Chips(few, multiple = true))
    assertThat(controlOf(SearchField("f", FieldKind.Text, choice), ControlHint.Symbols)).isEqualTo(FilterControl.Text)
    assertThat(controlOf(SearchField("f", FieldKind.Range, choice, min = 0.0, max = 1.0), ControlHint.Text))
      .isEqualTo(FilterControl.Range(0.0..1.0))
  }

  @Test
  fun aFieldThatAllowsNoAnyOfTakesOneValue() {
    val field = SearchField("f", FieldKind.Choice, setOf(Operator.Equals), options = listOf("a"))

    assertThat(controlOf(field, ControlHint.Symbols)).isEqualTo(FilterControl.Symbols(listOf("a"), multiple = false))
  }

  @Test
  fun aRangeWithoutBothBoundsHasNoSlider() {
    listOf(null to null, 0.0 to null, null to 1.0).forEach { (min, max) ->
      assertThat(controlOf(SearchField("f", FieldKind.Range, choice, min = min, max = max), ControlHint.Auto))
        .isEqualTo(FilterControl.Range(bounds = null))
    }
  }

  private fun controlOf(field: SearchField, hint: ControlHint): FilterControl =
    filterGroups(
      SearchSchema("test", listOf(field)),
      mapOf(field.id to FilterPresentation("label", "group", order = 0, hint)),
      emptyList(),
    ).single().fields.single().control
}
