package app.deckbox.games.pokemon.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.core.cards.stack
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.games.pokemon.impl.PokemonIssueCodes
import app.deckbox.games.pokemon.impl.PokemonLabels
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import kotlin.test.Test
import org.jetbrains.compose.resources.stringResource

class PokemonWordingTest {

  @Test
  fun `every published label has a text with each of its arguments`() {
    (PokemonLabels.all - PokemonLabels.tips).forEach { key ->
      // Digits, so that the same sample also stands for a count
      val args = List(PokemonLabels.arguments[key] ?: 0) { "${it + 71}" }
      val text = resolve { PokemonGameUi.label(Label(key, args)) }

      assertThat(text.trim(), key).isNotEmpty()
      args.forEach { assertThat(text, key).contains(it) }
    }
  }

  @Test
  fun `labels with arguments read as sentences`() {
    fun text(key: String, vararg args: String) = resolve { PokemonGameUi.label(Label(key, args.toList())) }

    assertThat(text(PokemonLabels.PICKER_EVOLVES_FROM, "Charmander")).isEqualTo("evolves from Charmander")
    assertThat(text(PokemonLabels.SUGGESTION_BASIC_ENERGY, "12", "Fire")).isEqualTo("Add 12 Fire Energy")
    assertThat(text(PokemonLabels.SUGGESTION_BASIC_ENERGY, "1", "Fire")).isEqualTo("Add 1 Fire Energy")
    assertThat(text(PokemonLabels.EXPANSION_SERIES, "Scarlet & Violet")).isEqualTo("Scarlet & Violet")
  }

  @Test
  fun `every published tip has a title and advice`() {
    PokemonLabels.tips.forEach { key ->
      val tip = resolve { PokemonGameUi.tip(Label(key)) }

      assertThat(tip.title, key).isNotEmpty()
      assertThat(tip.lines, key).isNotEmpty()
      tip.lines.forEach { assertThat(it, key).isNotEmpty() }
    }
  }

  @Test
  fun `every tip that opens a picker has an action`() {
    val decks = listOf(emptyList(), listOf(EnglishCard.stack()))
    val tips = decks
      .flatMap { PokemonGameDefinition.sections(PokemonGameDefinition.boards.single(), it) }
      .mapNotNull { it.tip }
      .filter { it.pickerId != null }

    assertThat(tips).isNotEmpty()
    tips.forEach { tip -> assertThat(resolve { PokemonGameUi.tip(tip.label) }.action, tip.label.key).isNotNull() }
  }

  @Test
  fun `every published issue has a text with each of its arguments`() {
    PokemonIssueCodes.all.forEach { code ->
      val args = if (code == PokemonIssueCodes.NO_BASIC_POKEMON) emptyList() else listOf("2", "1")
      val text = resolve { PokemonGameUi.message(ValidationIssue.GameSpecific(code, args, emptyList())) }

      assertThat(text, code).isNotEmpty()
      args.forEach { assertThat(text, code).contains(it) }
    }
  }

  @Test
  fun `issues are worded with the arguments the rules give`() {
    val cards = mapOf("main" to listOf(TrainerCard.stack(60)))
    val issue = PokemonGameDefinition.rules
      .flatMap { it.check(DeckContents(Game.Pokemon, format = null, cards = cards)).issues }
      .filterIsInstance<ValidationIssue.GameSpecific>()
      .single()

    assertThat(resolve { PokemonGameUi.message(issue) }).isEqualTo("The deck has no Basic Pokémon")
  }

  @Test
  fun `the game has a name`() {
    assertThat(resolve { stringResource(PokemonGameUi.identity.name) }).isEqualTo("Pokémon")
  }

  @Test
  fun `an unpublished key is refused`() {
    assertFailure { resolve { PokemonGameUi.label(Label("nope")) } }.isInstanceOf<IllegalArgumentException>()
    assertFailure { resolve { PokemonGameUi.label(Label(PokemonLabels.TIP_ENERGY)) } }
      .isInstanceOf<IllegalArgumentException>()
    assertFailure { resolve { PokemonGameUi.tip(Label(PokemonLabels.SECTION_ENERGY)) } }
      .isInstanceOf<IllegalArgumentException>()
    assertFailure { resolve { PokemonGameUi.message(ValidationIssue.GameSpecific("nope", emptyList(), emptyList())) } }
      .isInstanceOf<IllegalArgumentException>()
  }

  @OptIn(ExperimentalTestApi::class)
  private fun <T : Any> resolve(text: @Composable () -> T): T {
    var result: T? = null
    runComposeUiTest {
      setContent { result = text() }
      waitForIdle()
    }
    return checkNotNull(result)
  }
}
