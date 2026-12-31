package app.deckbox.core.cards

import app.deckbox.core.games.Game
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

class CatalogKeysTest {

  private val malformed = listOf(
    "",
    "base1-4",
    "en:base1-4",
    "pokemon:base1-4",
    "pokemon:en",
    "pokemon:en:",
    "pokemon:en: ",
    "pokemon::base1-4",
    "pokemon: :base1-4",
    ":en:base1-4",
    "pokemon:EN:base1-4",
    "Pokemon:en:base1-4",
    "digimon:en:base1-4",
    " pokemon:en:base1-4",
  )

  @Test
  fun `keys are written as game then language then id`() {
    assertThat(CardKey.of(Game.Pokemon, "en", "base1-4").value).isEqualTo("pokemon:en:base1-4")
    assertThat(CardKey.of(Game.Magic, "en", "KTK-214").value).isEqualTo("magicthegathering:en:KTK-214")
    assertThat(ExpansionKey.of(Game.Pokemon, "ja", "sv10_ja").value).isEqualTo("pokemon:ja:sv10_ja")
  }

  @Test
  fun `built keys parse back to their parts`() {
    val ids = listOf("base1-4", "sv10_ja-1", "a:b", ":lead", "trail:", "a::b", "en:base1-4", "KTK-214")
    for (game in Game.entries) {
      for (language in listOf("en", "ja", "zh-hans")) {
        for (id in ids) {
          val card = CardKey.of(game, language, id)
          assertThat(CardKey.parse(card.value)).isEqualTo(card)
          assertThat(Triple(card.game, card.language, card.id)).isEqualTo(Triple(game, language, id))

          val expansion = ExpansionKey.of(game, language, id)
          assertThat(ExpansionKey.parse(expansion.value)).isEqualTo(expansion)
          assertThat(Triple(expansion.game, expansion.language, expansion.id)).isEqualTo(Triple(game, language, id))
        }
      }
    }
  }

  @Test
  fun `language codes are lower-cased and default to English`() {
    assertThat(CardKey.of(Game.Pokemon, "JA", "x")).isEqualTo(CardKey("pokemon:ja:x"))
    assertThat(CardKey.of(Game.Pokemon, null, "x")).isEqualTo(CardKey("pokemon:en:x"))
    assertThat(ExpansionKey.of(Game.Pokemon, "JA", "x")).isEqualTo(ExpansionKey("pokemon:ja:x"))
    assertThat(ExpansionKey.of(Game.Pokemon, null, "x")).isEqualTo(ExpansionKey("pokemon:en:x"))
  }

  @Test
  fun `ids keep their case`() {
    assertThat(CardKey.of(Game.OnePiece, "EN", "OP13-118").id).isEqualTo("OP13-118")
  }

  @Test
  fun `the same id in another game or language is another key`() {
    val key = CardKey.of(Game.Pokemon, "en", "x-1")
    assertThat(CardKey.of(Game.Pokemon, "ja", "x-1")).isNotEqualTo(key)
    assertThat(CardKey.of(Game.Lorcana, "en", "x-1")).isNotEqualTo(key)
  }

  @Test
  fun `malformed keys do not parse`() {
    malformed.forEach { value ->
      assertThat(CardKey.parse(value), name = value).isNull()
      assertThat(ExpansionKey.parse(value), name = value).isNull()
    }
  }

  @Test
  fun `malformed keys cannot be constructed`() {
    malformed.forEach { value ->
      assertFailure { CardKey(value) }.isInstanceOf<IllegalArgumentException>()
      assertFailure { ExpansionKey(value) }.isInstanceOf<IllegalArgumentException>()
    }
  }

  @Test
  fun `parts that would not survive a round trip are refused`() {
    listOf("" to "x", " " to "x", "ja:x" to "y", "en" to "", "en" to " ").forEach { (language, id) ->
      assertFailure { CardKey.of(Game.Pokemon, language, id) }.isInstanceOf<IllegalArgumentException>()
      assertFailure { ExpansionKey.of(Game.Pokemon, language, id) }.isInstanceOf<IllegalArgumentException>()
    }
  }

  @Test
  fun `keys are stored as plain strings`() {
    val card = CardKey("pokemon:ja:sv10_ja-1")
    assertThat(StoredJson.encodeToString(card)).isEqualTo("\"pokemon:ja:sv10_ja-1\"")
    assertThat(StoredJson.decodeFromString<CardKey>("\"pokemon:ja:sv10_ja-1\"")).isEqualTo(card)

    val expansion = ExpansionKey("pokemon:ja:sv10_ja")
    assertThat(StoredJson.encodeToString(expansion)).isEqualTo("\"pokemon:ja:sv10_ja\"")
    assertThat(StoredJson.decodeFromString<ExpansionKey>("\"pokemon:ja:sv10_ja\"")).isEqualTo(expansion)
  }

  @Test
  fun `a malformed stored key does not decode`() {
    assertFailure {
      val _ = StoredJson.decodeFromString<CardKey>("\"base1-4\"")
    }.isInstanceOf<IllegalArgumentException>()
    assertFailure {
      val _ = StoredJson.decodeFromString<ExpansionKey>("\"base1\"")
    }.isInstanceOf<IllegalArgumentException>()
  }
}
