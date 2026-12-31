package app.deckbox.network.test

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardBatchDto
import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.PokemonNativeTextDto
import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.VariantPricesDto
import app.deckbox.core.games.Game
import assertk.all
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.extracting
import assertk.assertions.hasSize
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

class CatalogFixturesTest {

  @Test
  fun `the config round trips`() = assertRoundTrips(CatalogFixtures.Config)

  @Test
  fun `the expansion list round trips`() = assertRoundTrips(CatalogFixtures.Expansions)

  @Test
  fun `the expansion round trips`() = assertRoundTrips(CatalogFixtures.Expansion)

  @Test
  fun `the cards page round trips`() = assertRoundTrips(CatalogFixtures.CardsPage)

  @Test
  fun `the Japanese card round trips`() = assertRoundTrips(CatalogFixtures.JapaneseCard)

  @Test
  fun `the card batch round trips`() = assertRoundTrips(CatalogFixtures.CardBatch)

  @Test
  fun `the prices round trip`() = assertRoundTrips(CatalogFixtures.Prices)

  @Test
  fun `the card of an unknown game round trips except for its attributes`() {
    val fixture = CatalogFixtures.UnknownGameCard
    val unknown = JsonObject(mapOf("game" to JsonPrimitive("unknown")))

    assertThat(Game.fromSlug(fixture.value.game)).isNull()
    assertThat(fixture.value.attributes).isEqualTo(CardAttributesDto.Unknown)
    assertThat(encode(fixture)).isEqualTo(JsonObject(parse(fixture).jsonObject + ("attributes" to unknown)))
  }

  @Test
  fun `the cards page has a priced card and one with no prices`() {
    val page = CatalogFixtures.CardsPage.value

    assertThat(page.items).hasSize(page.count)
    assertThat(page.nextPage).isNull()
    assertThat(page.items.map { it.variants.single().rawPrices?.size }).containsExactly(2, 0)
  }

  @Test
  fun `the Japanese card lines up its native text and translation with the printed lists`() {
    val card = CatalogFixtures.JapaneseCard.value

    assertThat(card.canonicalIncomplete).isFalse()
    assertThat(card.attributes).isInstanceOf<CardAttributesDto.Pokemon>().all {
      prop(CardAttributesDto.Pokemon::native).isNotNull().all {
        prop(PokemonNativeTextDto::subtypes).hasSize(2)
        prop(PokemonNativeTextDto::types).hasSize(1)
        prop(PokemonNativeTextDto::weaknessTypes).hasSize(1)
        prop(PokemonNativeTextDto::retreatCost).hasSize(2)
        prop(PokemonNativeTextDto::attackCosts).extracting { it.size }.containsExactly(2)
        prop(PokemonNativeTextDto::evolvesFrom).hasSize(1)
      }
      prop(CardAttributesDto.Pokemon::translation).isNotNull().all {
        prop(PokemonTranslationDto::abilities).hasSize(1)
        prop(PokemonTranslationDto::attacks).hasSize(1)
        prop(PokemonTranslationDto::rules).hasSize(card.rules.size)
      }
    }
  }

  @Test
  fun `the card batch lists a missing id`() {
    assertThat(CatalogFixtures.CardBatch.value).all {
      prop(CardBatchDto::items).extracting { it.id }.containsExactly("base1-4")
      prop(CardBatchDto::missing).containsExactly("nope-1")
    }
  }

  @Test
  fun `the prices tell absent lists from empty ones`() {
    val prices = CatalogFixtures.Prices.value

    assertThat(prices.missing).containsExactly("nope-1")
    assertThat(prices.cards.getValue("base1-96").getValue("normal")).all {
      prop(VariantPricesDto::rawPrices).isNotNull().isEmpty()
      prop(VariantPricesDto::gradedPrices).isNotNull().isEmpty()
      prop(VariantPricesDto::pricesFetchedAt).isNotNull()
    }
    assertThat(prices.cards.getValue("sv3-125").getValue("holofoil")).all {
      prop(VariantPricesDto::rawPrices).isNotNull().isNotEmpty()
      prop(VariantPricesDto::gradedPrices).isNull()
    }
    assertThat(prices.cards.getValue("sv3-125").getValue("normal")).isEqualTo(VariantPricesDto())
  }

  /** Decoding ignores a key it does not know, so a misspelt one only shows when the value is written again. */
  private fun assertRoundTrips(fixture: CatalogFixture<*>) {
    assertThat(encode(fixture)).isEqualTo(parse(fixture))
  }

  private fun parse(fixture: CatalogFixture<*>): JsonElement = ContractJson.parseToJsonElement(fixture.json)

  private fun <T> encode(fixture: CatalogFixture<T>): JsonElement =
    ContractJson.encodeToJsonElement(fixture.serializer, fixture.value)
}
