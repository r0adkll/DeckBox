package app.deckbox.decks.impl.validation

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.cards.stack
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.trainer
import app.deckbox.decks.impl.validation.rules.AceSpecRule
import app.deckbox.decks.impl.validation.rules.BasicRule
import app.deckbox.decks.impl.validation.rules.DuplicateRule
import app.deckbox.decks.impl.validation.rules.PrismStarRule
import app.deckbox.decks.impl.validation.rules.RadiantRule
import app.deckbox.decks.impl.validation.rules.SizeRule
import app.deckbox.features.decks.api.validation.Validation
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class RuleDeckValidatorTest {

  private val rules = setOf(SizeRule, BasicRule, DuplicateRule, AceSpecRule, RadiantRule, PrismStarRule)

  @Test
  fun `legal deck passes every rule`() = runTest {
    val result = validator().validate(CharizardDeck)

    assertThat(result.isValid).isTrue()
    assertThat(result.isEmpty).isFalse()
    assertThat(result.ruleValidations).isEqualTo(List(6) { Validation.Valid })
  }

  @Test
  fun `every broken rule is reported in rule order`() = runTest {
    val result = validator().validate(listOf(trainer("Ultra Ball").stack(5)))

    assertThat(result.isValid).isFalse()
    assertThat(result.ruleValidations.filterIsInstance<Validation.Invalid>().map { it.rule })
      .containsExactly("size-rule", "basic-rule", "duplicate-rule")
  }

  @Test
  fun `deck without cards is empty and invalid`() = runTest {
    val result = validator().validate(emptyList())

    assertThat(result.isEmpty).isTrue()
    assertThat(result.isValid).isFalse()
  }

  private fun TestScope.validator() = RuleDeckValidator(rules, asTestDispatcherProvider())
}
