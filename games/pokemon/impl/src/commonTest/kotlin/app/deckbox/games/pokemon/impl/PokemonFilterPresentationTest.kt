package app.deckbox.games.pokemon.impl

import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.games.api.ControlHint
import assertk.assertThat
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isIn
import kotlin.test.Test

class PokemonFilterPresentationTest {

  private val presentation = PokemonGameDefinition.filterPresentation

  @Test
  fun `the schema and the presentation have the same fields`() {
    assertThat(presentation.keys)
      .containsExactlyInAnyOrder(*PokemonSearchSchema.fields.map { it.id }.toTypedArray())
  }

  @Test
  fun `labels and places are unique`() {
    assertThat(presentation.values.distinctBy { it.labelKey }.size, "labels").isEqualTo(presentation.size)
    assertThat(presentation.values.distinctBy { it.order }.size, "places").isEqualTo(presentation.size)
  }

  @Test
  fun `groups are not interleaved`() {
    val groups = presentation.values.sortedBy { it.order }.map { it.group }

    assertThat(groups).isEqualTo(groups.distinct().flatMap { group -> groups.filter { it == group } })
  }

  @Test
  fun `each control suits the kind of its field`() {
    PokemonSearchSchema.fields.forEach { field ->
      val suitable = when (field.kind) {
        FieldKind.Range -> arrayOf(ControlHint.Range)
        FieldKind.Text -> arrayOf(ControlHint.Text)
        FieldKind.Choice, FieldKind.MultiChoice -> if (field.id == PokemonFieldIds.EXPANSION) {
          arrayOf(ControlHint.Expansion)
        } else {
          arrayOf(ControlHint.Chips, ControlHint.List, ControlHint.Symbols)
        }
      }
      assertThat(presentation.getValue(field.id).control, field.id).isIn(*suitable)
    }
  }
}
