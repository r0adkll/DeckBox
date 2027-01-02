package app.deckbox.backend.scrydex.query

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.FieldKind
import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.backend.scrydex.query.ScrydexQuery.Reason
import assertk.Assert
import assertk.assertAll
import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.prop
import kotlin.test.Test

/** What `SharedQueryFixturesTest` cannot have: queries that the server answers with a `400`, and ones no screen sends. */
class PokemonQueryRendererTest {

  @Test
  fun `a clause that the schema does not allow is refused`() {
    assertAll {
      listOf(
        Clause.Equals("evolvesTo", "Charizard"),
        Clause.Not(Clause.Equals("evolvesTo", "Charizard")),
        Clause.AnyOf("name", listOf("Charizard")),
        Clause.Contains(PokemonFieldIds.RARITY, "Rare"),
        Clause.Range(PokemonFieldIds.TYPES, min = 1.0),
        Clause.Equals(PokemonFieldIds.HP, "100"),
        Clause.AnyOf(PokemonFieldIds.EVOLVES_FROM, listOf("Charmeleon")),
        Clause.Not(Clause.Equals(PokemonFieldIds.HP, "100")),
      ).forEach { assertThat(render(it), "$it").isRefused(Reason.Query) }
    }
  }

  @Test
  fun `a clause without a value is refused`() {
    assertAll {
      listOf(
        Clause.Contains(PokemonFieldIds.EVOLVES_FROM, " "),
        Clause.Equals(PokemonFieldIds.EVOLVES_FROM, ""),
        Clause.AnyOf(PokemonFieldIds.TYPES, emptyList()),
        Clause.Not(Clause.AnyOf(PokemonFieldIds.TYPES, emptyList())),
        Clause.AnyOf(PokemonFieldIds.TYPES, listOf("Fire", "")),
        Clause.Range(PokemonFieldIds.HP),
      ).forEach { assertThat(render(it), "$it").isRefused(Reason.Query) }
    }
  }

  @Test
  fun `a blank name is refused`() {
    TextMatch.Mode.entries.forEach { mode ->
      assertThat(CardQuery(TextMatch(" ", mode)).toScrydexQuery(), "$mode").isRefused(Reason.Query)
    }
  }

  @Test
  fun `a range that no card can be in, or that Scrydex was not seen to read, is refused`() {
    assertAll {
      listOf(
        Clause.Range(PokemonFieldIds.HP, min = 100.0, max = 60.0),
        Clause.Range(PokemonFieldIds.HP, min = -10.0),
        Clause.Range(PokemonFieldIds.HP, max = 60.5),
        Clause.Range(PokemonFieldIds.HP, min = Double.NaN),
        Clause.Range(PokemonFieldIds.HP, max = Double.POSITIVE_INFINITY),
        Clause.Range(PokemonFieldIds.HP, min = 1e30),
      ).forEach { assertThat(render(it), "$it").isRefused(Reason.Query) }
    }
  }

  @Test
  fun `a character that cannot be searched for is refused wherever it is`() {
    assertAll {
      listOf("\"", "*", "\\").map { "a${it}b" }.flatMap { value ->
        listOf(
          Clause.Contains(PokemonFieldIds.EVOLVES_FROM, value),
          Clause.Equals(PokemonFieldIds.EVOLVES_FROM, value),
          Clause.AnyOf(PokemonFieldIds.EXPANSION, listOf("sv3", value)),
          Clause.Not(Clause.Equals(PokemonFieldIds.RARITY, value)),
        )
      }.forEach { assertThat(render(it), "$it").isRefused(Reason.Character) }
    }
  }

  @Test
  fun `a refusal does not repeat what the user typed`() {
    val refused = render(Clause.Contains(PokemonFieldIds.EVOLVES_FROM, "secret*")) as ScrydexQuery.Refused

    assertThat(refused.detail).doesNotContain("secret")
  }

  @Test
  fun `a clause that is negated twice is not negated`() {
    val clause = Clause.Equals(PokemonFieldIds.TYPES, "Fire")

    assertThat(render(Clause.Not(Clause.Not(clause)))).isEqualTo(render(clause))
  }

  @Test
  fun `values that are given twice are asked for once`() {
    assertThat(render(Clause.AnyOf(PokemonFieldIds.TYPES, listOf("Fire", "Fire"))))
      .isEqualTo(render(Clause.Equals(PokemonFieldIds.TYPES, "Fire")))
  }

  /** A field that is added to the schema needs a name here, or a decision that Scrydex cannot be asked for it. */
  @Test
  fun `every field of the schema but attack damage can be searched`() {
    val fields = PokemonSearchSchema.fields.filterNot { it.id == PokemonFieldIds.ATTACK_DAMAGE }

    assertAll {
      fields.forEach { field ->
        val clause = when (field.kind) {
          FieldKind.Range -> Clause.Range(field.id, min = 1.0)
          FieldKind.Choice, FieldKind.MultiChoice, FieldKind.Text -> Clause.Equals(field.id, "x")
        }
        assertThat(render(clause), field.id).isInstanceOf<ScrydexQuery.Ready>()
      }
    }
  }

  @Test
  fun `every bundled option can be searched for alone`() {
    assertAll {
      PokemonSearchSchema.fields.forEach { field ->
        field.options.forEach { option ->
          assertThat(render(Clause.AnyOf(field.id, listOf(option))), option).isInstanceOf<ScrydexQuery.Ready>()
        }
      }
    }
  }

  private fun render(clause: Clause): ScrydexQuery = CardQuery(clauses = listOf(clause)).toScrydexQuery()

  private fun Assert<ScrydexQuery>.isRefused(reason: Reason) =
    isInstanceOf<ScrydexQuery.Refused>().prop(ScrydexQuery.Refused::reason).isEqualTo(reason)
}
