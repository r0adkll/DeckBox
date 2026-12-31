package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.games.api.ExpansionGroup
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
      ExpansionGroup("Scarlet & Violet", listOf(obsidian, scarlet)),
      ExpansionGroup("Base", listOf(jungle, base)),
    )
  }

  @Test
  fun `groups are ordered by average release and not by the latest`() {
    val lateBase = expansion("base9", "Base", LocalDate(2024, 1, 1))

    assertThat(group(base, lateBase, scarlet).map { it.title }).containsExactly("Scarlet & Violet", "Base")
  }

  @Test
  fun `an expansion without a date comes last and does not move its group`() {
    val undated = expansion("sv9", "Scarlet & Violet", null)
    val undatedSeries = expansion("tk1", "Trainer Kits", null)

    assertThat(group(undatedSeries, undated, base, scarlet)).containsExactly(
      ExpansionGroup("Scarlet & Violet", listOf(scarlet, undated)),
      ExpansionGroup("Base", listOf(base)),
      ExpansionGroup("Trainer Kits", listOf(undatedSeries)),
    )
  }

  @Test
  fun `expansions without a series share a group with an empty title`() {
    val unknown = expansion("x1", null, LocalDate(2020, 1, 1))

    assertThat(group(base, unknown)).containsExactly(
      ExpansionGroup("", listOf(unknown)),
      ExpansionGroup("Base", listOf(base)),
    )
  }

  @Test
  fun `no expansions have no groups`() {
    assertThat(group()).isEmpty()
  }

  private fun group(vararg expansions: Expansion) = PokemonGameDefinition.groupExpansions(expansions.toList())

  private fun expansion(id: String, series: String?, releaseDate: LocalDate?) = Expansion(
    key = ExpansionKey.of(Game.Pokemon, "en", id),
    name = id,
    nameEn = id,
    code = null,
    series = series,
    type = null,
    total = null,
    printedTotal = null,
    releaseDate = releaseDate,
    logo = null,
    symbol = null,
  )
}
