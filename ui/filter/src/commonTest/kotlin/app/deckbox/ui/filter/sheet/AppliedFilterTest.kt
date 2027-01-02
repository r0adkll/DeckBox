package app.deckbox.ui.filter.sheet

import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.Operator
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.SearchField
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.core.cards.Expansion
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.ui.filter.sheet.AppliedFilter.Value
import app.deckbox.ui.filter.sheet.FieldSelection.Range
import app.deckbox.ui.filter.sheet.FieldSelection.Text
import app.deckbox.ui.filter.sheet.FieldSelection.Values
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test

class AppliedFilterTest {

  @Test
  fun everyKindOfSelectionIsOne() {
    val filters = applied(
      PokemonFieldIds.TYPES to Values(setOf("Fire")),
      PokemonFieldIds.HP to Range(min = 200.0, max = 100.0),
      PokemonFieldIds.EVOLVES_FROM to Text(" char "),
      PokemonFieldIds.EXPANSION to Values(setOf("sv3")),
    )

    assertThat(filters.map { it.fieldId to it.value }).containsExactly(
      PokemonFieldIds.TYPES to Value.Option("Fire"),
      PokemonFieldIds.HP to Value.Range(Range(min = 200.0, max = 100.0)),
      PokemonFieldIds.EVOLVES_FROM to Value.Text("char"),
      PokemonFieldIds.EXPANSION to Value.OfExpansion("sv3", sv3),
    )
  }

  /** As the sheet has them, whatever was selected first. What it does not list comes last in its field. */
  @Test
  fun theyAreInTheOrderOfTheSheet() {
    val filters = applied(
      PokemonFieldIds.RETREAT_COST to Range(max = 1.0),
      PokemonFieldIds.EXPANSION to Values(setOf("gone", "base1", "also-gone", "sv3")),
      PokemonFieldIds.TYPES to Values(setOf("Water", "Aether", "Fire")),
      PokemonFieldIds.SUPERTYPE to Values(setOf("Trainer")),
    )

    assertThat(filters.map { it.fieldId to it.values.singleOrNull() }).containsExactly(
      PokemonFieldIds.SUPERTYPE to "Trainer",
      PokemonFieldIds.TYPES to "Fire",
      PokemonFieldIds.TYPES to "Water",
      PokemonFieldIds.TYPES to "Aether",
      PokemonFieldIds.EXPANSION to "sv3",
      PokemonFieldIds.EXPANSION to "base1",
      PokemonFieldIds.EXPANSION to "also-gone",
      PokemonFieldIds.EXPANSION to "gone",
      PokemonFieldIds.RETREAT_COST to null,
    )
  }

  @Test
  fun anExpansionIsKnownOnceTheStoredListIsRead() {
    val selection = PokemonFieldIds.EXPANSION to Values(setOf("sv3"))

    assertThat(applied(selection, expansions = null).single().value)
      .isEqualTo(Value.OfExpansion("sv3", expansion = null, isLookedUp = false))
    assertThat(applied(selection, expansions = emptyList()).single().value)
      .isEqualTo(Value.OfExpansion("sv3", expansion = null, isLookedUp = true))
  }

  /** Nothing filters by them, so there is nothing to remove. */
  @Test
  fun aSelectionWithoutAClauseIsNone() {
    assertThat(
      applied(
        "gone" to Values(setOf("a")),
        PokemonFieldIds.HP to Values(setOf("60")),
        PokemonFieldIds.EVOLVES_FROM to Text(" "),
        PokemonFieldIds.RETREAT_COST to Range(),
      ),
    ).isEmpty()

    val single = schemaOf("one", "a", "b")
    assertThat(applied("one" to Values(setOf("a", "b")), schema = single)).isEmpty()
    assertThat(applied("one" to Values(setOf("b")), schema = single).map { it.value }).containsExactly(
      Value.Option("b"),
    )
  }

  @Test
  fun aFieldThatTheGameDoesNotPresentHasNoLabel() {
    assertThat(applied("foil" to Values(setOf("Yes")), schema = schemaOf("foil", "Yes")))
      .containsExactly(AppliedFilter("foil", labelKey = null, Value.Option("Yes")))
  }

  @Test
  fun removingTakesOneValueOrTheWholeRangeOrText() {
    val filter = filterOf(
      PokemonFieldIds.TYPES to Values(setOf("Fire", "Water")),
      PokemonFieldIds.HP to Range(min = 60.0, max = 120.0),
      PokemonFieldIds.EVOLVES_FROM to Text("char"),
    )
    val filters = filter.toAppliedFilters(PokemonSearchSchema, groups(PokemonSearchSchema), emptyList())

    val removed = filters.runningFold(filter, SearchFilter::remove).drop(1).map { it.selections }

    assertThat(removed).containsExactly(
      filter.selections + (PokemonFieldIds.TYPES to Values(setOf("Water"))),
      filter.selections - PokemonFieldIds.TYPES,
      mapOf(PokemonFieldIds.EVOLVES_FROM to Text("char")),
      emptyMap<String, FieldSelection>(),
    )
  }

  /** One field, of which one value can be searched for at a time. */
  private fun schemaOf(field: String, vararg options: String) = SearchSchema(
    game = "game",
    fields = listOf(SearchField(field, FieldKind.Choice, setOf(Operator.Equals), options = options.toList())),
  )

  private val sv3 = expansion("sv3")

  private fun groups(schema: SearchSchema) =
    filterGroups(schema, PokemonGameDefinition.filterPresentation, expansions = emptyList())

  private fun applied(
    vararg selections: Pair<String, FieldSelection>,
    schema: SearchSchema = PokemonSearchSchema,
    expansions: List<Expansion>? = listOf(sv3, expansion("base1")),
  ) = filterOf(*selections).toAppliedFilters(schema, groups(schema), expansions)
}
