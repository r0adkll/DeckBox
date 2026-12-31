package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Expansion
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.Label
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class PokemonExpansionGroupsTest {

  private val base = expansion("base1", "Base", LocalDate(1999, 1, 9))
  private val jungle = expansion("base2", "Base", LocalDate(1999, 6, 16))
  private val scarlet = expansion("sv1", "Scarlet & Violet", LocalDate(2023, 3, 31))
  private val obsidian = expansion("sv3", "Scarlet & Violet", LocalDate(2023, 8, 11))

  @Test
  fun `expansions are grouped by series with the newest first in both`() {
    assertThat(group(base, scarlet, obsidian, jungle)).containsExactly(
      series("Scarlet & Violet", listOf(obsidian, scarlet)),
      series("Base", listOf(jungle, base)),
    )
  }

  @Test
  fun `groups are ordered by average release and not by the latest`() {
    val lateBase = expansion("base9", "Base", LocalDate(2024, 1, 1))

    assertThat(group(base, lateBase, scarlet)).containsExactly(
      series("Scarlet & Violet", listOf(scarlet)),
      series("Base", listOf(lateBase, base)),
    )
  }

  @Test
  fun `an expansion without a date comes last and does not move its group`() {
    val undated = expansion("sv9", "Scarlet & Violet", null)
    val undatedSeries = expansion("tk1", "Trainer Kits", null)

    assertThat(group(undatedSeries, undated, base, scarlet)).containsExactly(
      series("Scarlet & Violet", listOf(scarlet, undated)),
      series("Base", listOf(base)),
      series("Trainer Kits", listOf(undatedSeries)),
    )
  }

  @Test
  fun `expansions without a series share the last group whatever their dates`() {
    val unknown = expansion("x1", null, LocalDate(2020, 1, 1))
    val blank = expansion("x2", " ", LocalDate(2025, 1, 1))

    assertThat(group(unknown, base, blank)).containsExactly(series("Base", listOf(base)), other(blank, unknown))
  }

  @Test
  fun `a series named other is in the same group`() {
    val named = expansion("x1", "Other", LocalDate(2020, 1, 1))
    val lowerCase = expansion("x2", "other", LocalDate(2021, 1, 1))
    val unknown = expansion("x3", null, LocalDate(2022, 1, 1))

    assertThat(group(named, unknown, base, lowerCase))
      .containsExactly(series("Base", listOf(base)), other(unknown, lowerCase, named))
    assertThat(group(named)).containsExactly(other(named))
  }

  @Test
  fun `no expansions have no groups`() {
    assertThat(group()).isEmpty()
  }

  private fun series(name: String, expansions: List<Expansion>) =
    ExpansionGroup(Label(PokemonLabels.EXPANSION_SERIES, listOf(name)), expansions)

  private fun other(vararg expansions: Expansion) =
    ExpansionGroup(Label(PokemonLabels.EXPANSION_OTHER), expansions.toList())

  private fun group(vararg expansions: Expansion) = PokemonGameDefinition.groupExpansions(expansions.toList())
}
