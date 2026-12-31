package app.deckbox.games.pokemon.impl

import app.deckbox.core.model.stack
import app.deckbox.games.api.ValidationIssue
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test

/** The `ui` module resolves what is published, so a key or code that is missing there would have no text. */
class PokemonPublishedKeysTest {

  private val definition = PokemonGameDefinition

  @Test
  fun `the published label keys are the ones the definition uses`() {
    val card = pokemon("Charmeleon", evolvesFrom = "Charmander")
    val sections = definition.sections(MainBoard, emptyList())
    val used = definition.formats.map { it.labelKey } +
      definition.filterPresentation.values.flatMap { listOf(it.labelKey, it.group) } +
      sections.map { it.labelKey } +
      sections.mapNotNull { it.tip?.labelKey } +
      definition.counters(deckOf()).map { it.labelKey } +
      (definition.pickers + definition.pickers(card)).map { it.labelKey } +
      definition.related(card).map { it.labelKey }

    assertThat(PokemonLabels.all).isEqualTo(used.toSet())
  }

  @Test
  fun `the published issue codes are the ones the rules report`() {
    val deck = deckOf(
      trainer("Prime Catcher", "sv5-157", listOf("Item", "ACE SPEC")).stack(2),
      pokemon("Radiant Charizard", "swsh12pt5-20", listOf("Radiant")).stack(2),
    )
    val codes = definition.rules
      .flatMap { it.check(deck).issues }
      .filterIsInstance<ValidationIssue.GameSpecific>()
      .map { it.code }

    assertThat(PokemonIssueCodes.all).isEqualTo(codes.toSet())
  }
}
