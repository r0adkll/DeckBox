package app.deckbox.games.pokemon.impl

import app.deckbox.core.model.stack
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.rules.allCards
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlin.test.Test

/** The `ui` module resolves what is published, so a key or code that is missing there would have no text. */
class PokemonPublishedKeysTest {

  private val definition = PokemonGameDefinition

  private val card = pokemon("Charmeleon", evolvesFrom = "Charmander", types = listOf("Fire"))
  private val unknown = pokemon("Mew").unreadable()

  private val tips = listOf(deckOf(), deckOf(card.stack()))
    .flatMap { deck -> definition.sections(MainBoard, deck.allCards) }
    .mapNotNull { it.tip }

  /** Labels as the definition builds them. The formats and filters have plain keys, which take no argument. */
  private val labels = definition.sections(MainBoard, emptyList()).map { it.label } +
    tips.map { it.label } +
    tips.mapNotNull { it.suggestion?.label } +
    definition.counters(deckOf(unknown.stack())).map { it.label } +
    (definition.pickers + definition.pickers(card)).map { it.label } +
    definition.related(card).map { it.label } +
    definition.groupExpansions(listOf(expansion("sv1", "Scarlet & Violet"), expansion("x1", null))).map { it.label } +
    definition.formats.map { Label(it.labelKey) } +
    definition.filterPresentation.values.flatMap { listOf(Label(it.labelKey), Label(it.group)) }

  @Test
  fun `the published label keys are the ones the definition uses`() {
    assertThat(PokemonLabels.all).isEqualTo(labels.map { it.key }.toSet())
  }

  @Test
  fun `every label has the published number of arguments`() {
    labels.forEach { label ->
      assertThat(label.args.size, label.key).isEqualTo(PokemonLabels.arguments[label.key] ?: 0)
    }
    assertThat(PokemonLabels.all.containsAll(PokemonLabels.arguments.keys)).isTrue()
  }

  @Test
  fun `the published tips are the ones the definition uses`() {
    assertThat(PokemonLabels.tips).isEqualTo(tips.map { it.label.key }.toSet())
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
