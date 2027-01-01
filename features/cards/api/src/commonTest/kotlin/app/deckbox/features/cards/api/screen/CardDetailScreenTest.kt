package app.deckbox.features.cards.api.screen

import app.deckbox.common.test.fixtures.testCard
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class CardDetailScreenTest {

  private val card = testPokemonCard("sv3_ja-66", name = "リザードンex", language = "ja").copy(nameEn = "Charizard ex")

  @Test
  fun aKeyHasTheCardsPrintedNameAndLargeFrontImage() {
    val back = CardImage("back", "back-s", "back-m", "back-l")

    assertThat(CardDetailScreen(card.copy(images = listOf(back) + card.images), deckId = "deck")).isEqualTo(
      CardDetailScreen(CardKey("pokemon:ja:sv3_ja-66"), "リザードンex", "sv3_ja-66-l", deckId = "deck"),
    )
  }

  @Test
  fun aCardWithoutImagesHasNoneInItsKey() {
    assertThat(CardDetailScreen(card.copy(images = emptyList())).cardImageLarge).isNull()
  }

  @Test
  fun anOldCardHasTheKeyOfAnEnglishPokemonCard() {
    val old = testCard("base1-4")

    assertThat(CardDetailScreen(old, packId = "pack")).isEqualTo(
      CardDetailScreen(CardKey("pokemon:en:base1-4"), old.name, old.image.large, packId = "pack"),
    )
  }
}
