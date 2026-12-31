package app.deckbox.games.api

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.Legality
import assertk.assertThat
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

class DeckFormatTest {

  private val standard = DeckFormat(id = "standard", labelKey = "label", legalValues = setOf("legal"))

  @Test
  fun `a known legal value is legal in any casing`() {
    assertThat(standard.isKnownLegal(card("standard" to "legal"))).isTrue()
    assertThat(standard.isKnownLegal(card("standard" to "Legal"))).isTrue()
  }

  @Test
  fun `any other value is not legal`() {
    listOf("banned", "restricted", "not_legal", "illegal", "legal ", "").forEach { value ->
      assertThat(standard.isKnownLegal(card("standard" to value)), "'$value'").isFalse()
    }
  }

  @Test
  fun `a missing legality is not legal`() {
    assertThat(standard.isKnownLegal(card())).isFalse()
    assertThat(standard.isKnownLegal(card("expanded" to "legal"))).isFalse()
  }

  private fun card(vararg legalities: Pair<String, String>) = Card(
    key = CardKey("lorcana:en:ROJ-1"),
    name = "Elsa",
    nameEn = "Elsa",
    number = "1",
    printedNumber = null,
    sortOrder = null,
    rarity = null,
    rarityCode = null,
    artist = null,
    rules = emptyList(),
    images = emptyList(),
    expansion = ExpansionSummary(ExpansionKey("lorcana:en:ROJ"), name = "ROJ", nameEn = null, code = null),
    legalities = legalities.associate { (format, value) -> format to Legality(value) },
    variants = emptyList(),
    attributes = CardAttributes.Unreadable,
  )
}
