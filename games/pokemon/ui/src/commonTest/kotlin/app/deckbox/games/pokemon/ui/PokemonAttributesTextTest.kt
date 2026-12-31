package app.deckbox.games.pokemon.ui

import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardTextMode.English
import app.deckbox.core.cards.CardTextMode.Printed
import app.deckbox.core.cards.PokemonTranslation
import app.deckbox.core.cards.TranslatedText
import app.deckbox.games.pokemon.ui.PokemonAttributesText.Ability
import app.deckbox.games.pokemon.ui.PokemonAttributesText.Attack
import app.deckbox.games.pokemon.ui.PokemonAttributesText.Effect
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class PokemonAttributesTextTest {

  @Test
  fun `an english card has the same untagged text in both modes`() {
    val text = EnglishCard.attributesText(English)

    assertThat(text.attacks.first())
      .isEqualTo(Attack(listOf("Fire", "Fire"), en("Burning Test"), en("Discard a {Q} card."), "180+"))
    assertThat(text.weaknesses).containsExactly(Effect("Water", "×2"))
    assertThat(EnglishCard.attributesText(Printed)).isEqualTo(text)
  }

  @Test
  fun `a full translation replaces every printed text`() {
    val text = TranslatedCard.attributesText(English)

    assertThat(text.ancientTrait).isEqualTo(Ability(type = null, en("Ancient"), en("An ancient effect.")))
    assertThat(text.abilities).containsExactly(Ability(en("Ability"), en("Restart"), en("Draw cards.")))
    assertThat(text.attacks.map { it.name }).containsExactly(en("Genome Hack"), en("Slap"))
    assertThat(text.rules).containsExactly(en("Rule one."), en("Rule two."))
    assertThat(text.flavorText).isEqualTo(en("Flavor."))
  }

  @Test
  fun `the name and text of an ability or attack fall back separately`() {
    val text = PartlyTranslatedCard.attributesText(English)

    assertThat(text.abilities).containsExactly(Ability(en("Ability"), en("Restart"), ja("山札を引く。")))
    assertThat(text.attacks.map { it.name }).containsExactly(ja("ゲノムハック"), ja("はたく"))
    assertThat(text.attacks.map { it.text }).containsExactly(en("Choose a {P} Energy."), null)
    assertThat(text.rules).containsExactly(ja("ルール一。"), en("Rule two."))
    assertThat(text.flavorText).isEqualTo(ja("説明文。"))
  }

  @Test
  fun `printed mode ignores the translation`() {
    assertThat(TranslatedCard.attributesText(Printed)).isEqualTo(UntranslatedCard.attributesText(Printed))
    assertThat(TranslatedCard.attributesText(Printed).abilities)
      .containsExactly(Ability(ja("特性"), ja("リスタート"), ja("山札を引く。")))
  }

  @Test
  fun `a card without a translation differs between modes only in its subtypes`() {
    val english = UntranslatedCard.attributesText(English)
    val printed = UntranslatedCard.attributesText(Printed)

    assertThat(english.subtypes).containsExactly(en("Basic"), ja("謎"))
    assertThat(printed.subtypes).containsExactly(ja("たね"), ja("謎"))
    assertThat(english.copy(subtypes = emptyList())).isEqualTo(printed.copy(subtypes = emptyList()))
  }

  @Test
  fun `an unknown symbol is the printed one if its list lines up`() {
    val text = UntranslatedCard.attributesText(English)

    assertThat(text.types).containsExactly("超")
    assertThat(text.attacks.map { it.cost }).containsExactly(listOf("Psychic", "無色"), listOf("Colorless"))
    assertThat(text.weaknesses).containsExactly(Effect("悪", "×2"))
    assertThat(text.retreatCost).containsExactly("Colorless", "?")
  }

  @Test
  fun `a translated list of another length and blank translations are not used`() {
    val attributes = (UntranslatedCard.attributes as CardAttributes.Pokemon)
      .copy(translation = PokemonTranslation(rules = listOf("One."), attacks = List(2) { TranslatedText(" ", "") }))
    val text = UntranslatedCard.copy(attributes = attributes).attributesText(English)

    assertThat(text).isEqualTo(UntranslatedCard.attributesText(English))
  }

  @Test
  fun `an unreadable card has only its rules`() {
    assertThat(UnreadableCard.attributesText(English)).isEqualTo(PokemonAttributesText(rules = listOf(en("A rule."))))
    assertThat(TrainerCard.attributesText(English).hp).isNull()
  }

  private fun en(text: String) = CardText(text)

  private fun ja(text: String) = CardText(text, "ja")
}
