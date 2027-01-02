package app.deckbox.decks.impl.import

import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game
import app.deckbox.core.time.nowInstant
import app.deckbox.decks.impl.DeckTextTestCase
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.CardSpec.ParseResult
import app.deckbox.features.decks.api.import.CardSpec.Validation
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.LookUpCost
import app.deckbox.network.test.FakeCatalogApi.Call
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class DefaultDeckTextParserTest : DeckTextTestCase() {

  private val expansionList = Call.GetExpansions(Game.Pokemon, "en")

  // region Requests

  @Test
  fun `a list of 60 cards takes two requests`() = deckTextTest { text ->
    val spec = text.parse(SixtyCards)

    assertThat(spec.canImport).isTrue()
    assertThat(spec.cards.sumOf { it.count }).isEqualTo(60)
    assertThat(api.calls).containsExactly(
      expansionList,
      Call.GetCards(Game.Pokemon, "en", spec.cards.map { it.card.key.id }),
    )
  }

  @Test
  fun `60 different cards take two requests too`() = deckTextTest { text ->
    val lines = (1..24).map { "1 Energy card SVE $it" } +
      EnglishObsidianFlames.map { "1 OBF $it" } +
      EnglishBaseSet.map { "1 BS $it" }

    val spec = text.parse(lines.take(60).joinToString("\n"))

    assertThat(spec.cards.size).isEqualTo(60)
    assertThat(api.calls.size).isEqualTo(2)
  }

  @Test
  fun `cards that are stored take none`() = deckTextTest { text ->
    text.parse(SixtyCards)
    api.calls.clear()

    assertThat(text.newParser().parse(Game.Pokemon, SixtyCards).canImport).isTrue()
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun `in backend mode an old expansion list is fetched again for a code that is not in it`() =
    deckTextTest(CatalogMode.Backend) { text ->
      val answer = api.onGetExpansions
      api.onGetExpansions = { call -> answer(call).map { list -> list.filter { it.code != "OBF" } } }
      assertThat(text.parse("4 Charmander OBF 26").canImport).isFalse()
      api.onGetExpansions = answer

      // It is not fetched again and again
      assertThat(text.parse("3 Charmander OBF 26").canImport).isFalse()
      assertThat(api.calls).containsExactly(expansionList)

      passDays(2)
      assertThat(text.parse("4 Charmander OBF 26").canImport).isTrue()
    }

  @Test
  fun `only what is new in a changed text is asked for`() = deckTextTest { text ->
    text.parse("4 Charmander OBF 26\n1 Nobody OBF 999")
    api.calls.clear()

    text.parse("4 Charmander OBF 26\n1 Nobody OBF 999\n1 Charmeleon OBF 27")

    assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf("sv3-27")))
  }

  @Test
  fun `a request that failed is made again`() = deckTextTest { text ->
    val answer = api.onGetCards
    api.onGetCards = { Result.failure(IllegalStateException("offline")) }
    val spec = text.parse("4 Charmander OBF 26")
    // Not "not found", which nobody knows
    assertThat(spec.lines.single().validation).isEqualTo(Validation.None)
    assertThat(spec.isLookUpFailed).isTrue()
    assertThat(spec.canImport).isFalse()

    api.onGetCards = answer
    val retried = text.parse("4 Charmander OBF 26")
    assertThat(retried.canImport).isTrue()
    assertThat(retried.isLookUpFailed).isFalse()
  }

  @Test
  fun `text without a card makes no request`() = deckTextTest { text ->
    listOf("", "   ", "Pokemon: 16\n\nTotal Cards: 60", "4 Charmander").forEach {
      assertThat(text.parse(it).canImport).isFalse()
    }
    assertThat(text.parse("").content).isEqualTo(DeckSpec.Content.Empty)
    assertThat(api.calls).isEmpty()
  }

  @Test
  fun `without the list of expansions no code is looked up`() = deckTextTest { text ->
    api.onGetExpansions = { Result.failure(IllegalStateException("offline")) }

    val spec = text.parse("4 Charmander OBF 26\n2 Switch BS 95")

    assertThat(spec.lines.map { it.validation }).containsExactly(Validation.None, Validation.None)
    assertThat(spec.isLookUpFailed).isTrue()
  }

  // endregion

  // region Direct mode, where a request costs credits

  @Test
  fun `in direct mode only the import makes the requests for 60 cards`() = deckTextTest(CatalogMode.Direct) { text ->
    // As it is typed, line by line
    val lines = SixtyCards.lines()
    lines.indices.forEach { text.parse(lines.take(it + 1).joinToString("\n")) }

    val unchecked = text.parse(SixtyCards)
    assertThat(api.calls).isEmpty()
    assertThat(unchecked.lines.map { it.validation }.distinct()).containsExactly(Validation.None)
    assertThat(unchecked.canImport).isFalse()
    assertThat(unchecked.canLookUp).isTrue()
    assertThat(unchecked.isLookUpFailed).isFalse()

    val spec = text.lookUp(SixtyCards)
    assertThat(spec.canImport).isTrue()
    assertThat(spec.canLookUp).isFalse()
    assertThat(api.calls).containsExactly(
      expansionList,
      Call.GetCards(Game.Pokemon, "en", spec.cards.map { it.card.key.id }),
    )
  }

  @Test
  fun `in direct mode stored cards are found while typing however old they are`() =
    deckTextTest(CatalogMode.Direct) { text ->
      text.lookUp(SixtyCards)
      api.calls.clear()
      passDays(90)

      assertThat(text.newParser().parse(Game.Pokemon, SixtyCards).canImport).isTrue()
      assertThat(text.newParser().lookUp(Game.Pokemon, SixtyCards).canImport).isTrue()
      assertThat(api.calls).isEmpty()
    }

  @Test
  fun `in direct mode the import asks only for the lines that are not stored`() =
    deckTextTest(CatalogMode.Direct) { text ->
      text.lookUp("4 Charmander OBF 26")
      api.calls.clear()

      val changed = "4 Charmander OBF 26\n1 Charmeleon OBF 27\n2 x sv3_ja 11"
      val spec = text.parse(changed)
      assertThat(spec.cards.map { it.card.key.id }).containsExactly("sv3-26")
      assertThat(spec.lines.drop(1).map { it.validation }).containsExactly(Validation.None, Validation.None)
      assertThat(api.calls).isEmpty()

      assertThat(text.lookUp(changed).canImport).isTrue()
      assertThat(api.calls).containsExactly(
        Call.GetCards(Game.Pokemon, "en", listOf("sv3-27")),
        Call.GetCards(Game.Pokemon, "ja", listOf("sv3_ja-11")),
      )
    }

  @Test
  fun `in direct mode a card the import did not find stays not found and is not asked for again`() =
    deckTextTest(CatalogMode.Direct) { text ->
      val spec = text.lookUp("4 Charmander OBF 26\n1 Nobody OBF 999")
      assertThat(spec.lines.last().validation).isEqualTo(Validation.Failure.InvalidNumber("OBF", "999"))
      assertThat(spec.canImport).isFalse()
      assertThat(spec.canLookUp).isFalse()
      api.calls.clear()

      // With another line that is not looked up yet: the requests would be for a text that cannot be imported
      val changed = text.parse("4 Charmander OBF 26\n1 Nobody OBF 999\n1 Charmeleon OBF 27")
      assertThat(changed.lines.map { it.validation }.drop(1))
        .containsExactly(Validation.Failure.InvalidNumber("OBF", "999"), Validation.None)
      assertThat(changed.canLookUp).isFalse()
      assertThat(api.calls).isEmpty()
    }

  @Test
  fun `in direct mode an unknown code is not found in a fresh list and not checked in an old one`() =
    deckTextTest(CatalogMode.Direct) { text ->
      text.lookUp("4 Charmander OBF 26")
      api.calls.clear()
      val unknown = "4 Charmander OBF 26\n1 Pikachu XXX 5"

      assertThat(text.parse(unknown).lines.last().validation).isEqualTo(Validation.Failure.InvalidSetCode("XXX"))

      passDays(2)
      assertThat(text.parse(unknown).lines.last().validation).isEqualTo(Validation.None)
      assertThat(api.calls).isEmpty()

      assertThat(text.lookUp(unknown).lines.last().validation).isEqualTo(Validation.Failure.InvalidSetCode("XXX"))
      assertThat(api.calls).containsExactly(expansionList)
    }

  /** Of every text whose cost is named, and the demo catalog fits on one page. */
  @Test
  fun `in direct mode the cost of the import is that of its requests`() {
    val oldList = "4 Charmander OBF 26\n1 Pikachu XXX 5"
    val cases = mapOf(
      // The list of expansions, and the cards
      SixtyCards to LookUpCost(2, isMinimum = true),
      // Japanese cards need no list
      "2 x sv3_ja 11" to LookUpCost(1),
      "4 Charmander OBF 26\n2 x sv3_ja 11" to LookUpCost(3, isMinimum = true),
    )
    for ((body, cost) in cases) {
      deckTextTest(CatalogMode.Direct) { text ->
        assertThat(text.parse(body).lookUpCost).isEqualTo(cost)
        assertThat(api.calls).isEmpty()

        assertThat(text.lookUp(body).lookUpCost).isNull()
        assertThat(api.calls.size).isEqualTo(cost.credits)
        api.calls.clear()
        assertThat(text.parse(body).lookUpCost).isNull()
      }
    }
    deckTextTest(CatalogMode.Direct) { text ->
      text.lookUp("4 Charmander OBF 26")
      passDays(2)
      api.calls.clear()

      // The old list again, and the card if it turns out to exist
      assertThat(text.parse(oldList).lookUpCost).isEqualTo(LookUpCost(2))
      // Every code is in the old list, so that stays as it is
      assertThat(text.parse("1 Charmeleon OBF 27").lookUpCost).isEqualTo(LookUpCost(1))
      text.lookUp("1 Charmeleon OBF 27")
      assertThat(api.calls).containsExactly(Call.GetCards(Game.Pokemon, "en", listOf("sv3-27")))
    }
  }

  @Test
  fun `in direct mode an old list tells how many pages a new one has`() = deckTextTest(CatalogMode.Direct) { text ->
    val answer = api.onGetExpansions
    api.onGetExpansions = { call ->
      answer(call).map { list -> list + List(150) { list.first().copy(id = "other$it", code = "O$it") } }
    }
    val unknown = "4 Charmander OBF 26\n1 Pikachu XXX 5"
    assertThat(text.parse(unknown).lookUpCost).isEqualTo(LookUpCost(2, isMinimum = true))
    text.lookUp("4 Charmander OBF 26")

    passDays(2)

    // Two pages of expansions and a card
    assertThat(text.parse(unknown).lookUpCost).isEqualTo(LookUpCost(3))
  }

  @Test
  fun `in direct mode without a list a request that failed still costs at least that`() =
    deckTextTest(CatalogMode.Direct) { text ->
      api.onGetExpansions = { Result.failure(IllegalStateException("offline")) }

      val spec = text.lookUp("4 Charmander OBF 26")

      assertThat(spec.isLookUpFailed).isTrue()
      assertThat(spec.lookUpCost).isEqualTo(LookUpCost(2, isMinimum = true))
    }

  @Test
  fun `in direct mode a request that failed can be repeated for a known cost beside a wrong code`() =
    deckTextTest(CatalogMode.Direct) { text ->
      api.onGetCards = { Result.failure(IllegalStateException("offline")) }

      val spec = text.lookUp("4 Charmander OBF 26\n1 Pikachu XXX 5")

      assertThat(spec.isLookUpFailed).isTrue()
      assertThat(spec.canLookUp).isFalse()
      assertThat(spec.lookUpCost).isEqualTo(LookUpCost(1))
    }

  @Test
  fun `in direct mode an import whose request failed can be tried again`() = deckTextTest(CatalogMode.Direct) { text ->
    val answer = api.onGetCards
    api.onGetCards = { Result.failure(IllegalStateException("offline")) }
    val spec = text.lookUp("4 Charmander OBF 26")
    assertThat(spec.lines.single().validation).isEqualTo(Validation.None)
    assertThat(spec.isLookUpFailed).isTrue()
    assertThat(spec.canImport).isFalse()
    assertThat(spec.canLookUp).isTrue()

    api.onGetCards = answer
    assertThat(text.lookUp("4 Charmander OBF 26").canImport).isTrue()
  }

  /** A failure that was paid for is given again until the user asks, as they do for every lookup. */
  @Test
  fun `in direct mode every lookup sends its requests and keeps the failure`() {
    val offline = IllegalStateException("offline")
    deckTextTest(CatalogMode.Direct) { text ->
      api.remembersFailures = true
      val answerExpansions = api.onGetExpansions
      val answerCards = api.onGetCards
      api.onGetExpansions = { Result.failure(offline) }
      api.onGetCards = { Result.failure(offline) }

      repeat(2) { assertThat(text.lookUp("4 Charmander OBF 26").lookUpFailure?.cause).isEqualTo(offline) }
      assertThat(api.calls).containsExactly(expansionList, expansionList)
      assertThat(text.parse("4 Charmander OBF 26").lookUpFailure).isNull()

      api.onGetExpansions = answerExpansions
      api.calls.clear()
      repeat(2) { assertThat(text.lookUp("4 Charmander OBF 26").lookUpFailure?.cause).isEqualTo(offline) }
      val cards = Call.GetCards(Game.Pokemon, "en", listOf("sv3-26"))
      assertThat(api.calls).containsExactly(expansionList, cards, cards)

      api.onGetCards = answerCards
      val spec = text.lookUp("4 Charmander OBF 26")
      assertThat(spec.canImport).isTrue()
      assertThat(spec.lookUpFailure).isNull()
    }
  }

  @Test
  fun `in backend mode there is nothing left to look up`() = deckTextTest { text ->
    assertThat(text.parse("4 Charmander OBF 26\n1 Nobody OBF 999").canLookUp).isFalse()
    api.onGetCards = { Result.failure(IllegalStateException("offline")) }
    val failed = text.parse("1 Charmeleon OBF 27")
    assertThat(failed.canLookUp).isFalse()
    assertThat(failed.lookUpCost).isNull()
  }

  // endregion

  // region Lines

  @Test
  fun `headings and blank lines are kept and do not block the import`() = deckTextTest { text ->
    val spec = text.parse("Trainer: 1\r\n\r\n3 Arven OBF 186\nTotal Cards: 3")

    assertThat(spec.lines.map { it.line to it.result }).containsExactly(
      "Trainer: 1" to ParseResult.Error.Invalid,
      "" to ParseResult.Error.Invalid,
      "3 Arven OBF 186" to ParseResult.Success(3, "Arven", "OBF", "186"),
      "Total Cards: 3" to ParseResult.Error.MissingCount,
    )
    assertThat(spec.canImport).isTrue()
  }

  @Test
  fun `a line is read without a name or with more space or as a list item or with its code in lower case`() =
    deckTextTest { text ->
      val spec = text.parse("1 OBF 26\n  1  Charmander  OBF  26 \n* 1 Charmander OBF 26\n1 Charmander obf 26")

      assertThat(spec.cards.map { it.card.key.id }).containsExactly("sv3-26", "sv3-26", "sv3-26", "sv3-26")
    }

  @Test
  fun `generic energy without a set code uses the scarlet and violet energies`() = deckTextTest { text ->
    assertThat(text.parse("4 Fire Energy 2").cards.single().card.key).isEqualTo(keyOf("sve-2"))
  }

  @Test
  fun `a line with no copies is not a card`() = deckTextTest { text ->
    val spec = text.parse("0 Charmander OBF 26\n-1 Charmander OBF 26")

    assertThat(spec.lines.map { it.result })
      .containsExactly(ParseResult.Error.MissingCount, ParseResult.Error.MissingCount)
  }

  @Test
  fun `a card that is not found blocks the import and the others stay found`() = deckTextTest { text ->
    val spec = text.parse("3 Arven OBF 186\n1 Pikachu XXX 5\n1 Pikachu OBF 9999")

    assertThat(spec.lines.drop(1).map { it.validation }).containsExactly(
      Validation.Failure.InvalidSetCode("XXX"),
      Validation.Failure.InvalidNumber("OBF", "9999"),
    )
    assertThat(spec.cards.map { it.card.name }).containsExactly("Arven")
    assertThat(spec.canImport).isFalse()
  }

  @Test
  fun `expansions that share a code are all searched with one request and the name decides`() = deckTextTest { text ->
    val answer = api.onGetExpansions
    api.onGetExpansions = { call ->
      answer(call).map { list -> list.map { if (it.id == "base1") it.copy(code = "OBF") else it } }
    }

    // Number 1 is in both, and the others in one
    val spec = text.parse("1 Alakazam OBF 1\n1 Oddish OBF 1\n1 Charmander OBF 26\n1 Pikachu OBF 58")

    assertThat(spec.cards.map { it.card.key.id }).containsExactly("base1-1", "sv3-1", "sv3-26", "base1-58")
    assertThat(api.calls.size).isEqualTo(2)
    api.calls.clear()
    assertThat(text.newParser().parse(Game.Pokemon, "1 Pikachu OBF 58").canImport).isTrue()
    assertThat(api.calls).isEmpty()
  }

  // endregion

  // region A code that several expansions share

  @Test
  fun `a classic card is exported and imported as itself`() = deckTextTest { text ->
    addCelebrations()
    val deck = text.deckOf("cel25c-4_A" to 2)
    val exported = text.export(deck)
    assertThat(exported).contains("\n2 Charizard CEL 4_A\n")
    text.clearCatalog()

    val spec = text.newParser().parse(Game.Pokemon, exported)

    assertThat(spec.cards.map { it.card.key }).containsExactly(keyOf("cel25c-4_A"))
  }

  @Test
  fun `an old Japanese card whose number is not in its id is exported and imported as itself`() =
    deckTextTest { text ->
      addToCatalog(ExtraExpansion("base1_ja", code = null, listOf(ExtraCard("base1_ja-21", "リザードン", "6"))))
      val exported = text.export(text.deckOf("base1_ja-21" to 1))
      assertThat(exported).contains("\n1 リザードン base1_ja 21\n")
      text.clearCatalog()

      val spec = text.newParser().parse(Game.Pokemon, exported)

      assertThat(spec.cards.map { it.card.key }).containsExactly(keyOf("base1_ja-21"))
    }

  @Test
  fun `a printed number that is another card's is not found rather than that card`() = deckTextTest { text ->
    addCelebrations()

    val spec = text.parse("1 Charizard CEL 4")

    assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidNameAndNumber("CEL", "4"))
    assertThat(spec.canImport).isFalse()
    assertThat(spec.cards).isEmpty()
  }

  @Test
  fun `a number that no expansion with the code has is not found with its name`() = deckTextTest { text ->
    addCelebrations()

    assertThat(text.parse("1 Charizard CEL 999").lines.single().validation)
      .isEqualTo(Validation.Failure.InvalidNameAndNumber("CEL", "999"))
  }

  @Test
  fun `names are compared ignoring case`() = assertFindsByName(card = "Flying Pikachu V", line = "flying PIKACHU v")

  @Test
  fun `names are compared ignoring accents of the card`() = assertFindsByName(card = "Poké Ball", line = "Poke Ball")

  @Test
  fun `names are compared ignoring accents of the line`() = assertFindsByName(card = "Poke Ball", line = "Poké Ball")

  @Test
  fun `names are compared ignoring accents written as marks`() =
    assertFindsByName(card = "Flab\u00e9b\u00e9", line = "Flabe\u0301be\u0301")

  @Test
  fun `names are compared ignoring extra spaces`() =
    assertFindsByName(card = "Professor's  Research ", line = "Professor's   Research")

  @Test
  fun `names are compared ignoring a part in parentheses at the end of the line`() =
    assertFindsByName(card = "Boss's Orders", line = "Boss's Orders (Cyrus)")

  @Test
  fun `names are compared ignoring a part in parentheses at the end of the card`() =
    assertFindsByName(card = "Boss's Orders (Ghetsis)", line = "Boss's Orders")

  @Test
  fun `names are compared ignoring which apostrophe the line has`() = deckTextTest { text ->
    addShared(ExtraCard("one-1", "Somebody Else", "1"), ExtraCard("two-1", "Boss's Orders", "1"))

    // U+2019, U+2018, U+02BC, a grave accent and an acute accent
    listOf('\u2019', '\u2018', '\u02BC', '\u0060', '\u00B4').forEach { apostrophe ->
      val spec = text.parse("1 Boss${apostrophe}s Orders SHR 1")

      assertThat(spec.cards.map { it.card.key.id }, name = "U+${apostrophe.code.toString(16)}")
        .containsExactly("two-1")
    }
  }

  @Test
  fun `names are compared ignoring which apostrophe the card has`() =
    assertFindsByName(card = "Boss\u2019s Orders", line = "Boss's Orders")

  @Test
  fun `the English name of a card matches too`() = deckTextTest { text ->
    addShared(ExtraCard("one-1", name = "Autre", number = "1", nameEn = "Poké Ball"))

    assertThat(text.parse("1 poke ball SHR 1").cards.map { it.card.key.id }).containsExactly("one-1")
  }

  @Test
  fun `marks that are part of a Japanese letter are not accents`() = deckTextTest { text ->
    addShared(ExtraCard("one-1", name = "ガ", number = "1", nameEn = null))

    assertThat(text.parse("1 カ SHR 1").cards).isEmpty()
  }

  @Test
  fun `a line with no name takes the card if only one expansion with the code has its number`() =
    deckTextTest { text ->
      addCelebrations()

      assertThat(text.parse("1 CEL 4_A").cards.map { it.card.key.id }).containsExactly("cel25c-4_A")
    }

  @Test
  fun `a line with no name is not found if more than one expansion with the code has its number`() =
    deckTextTest { text ->
      addShared(ExtraCard("one-1", "Pikachu", "1"), ExtraCard("two-1", "Eevee", "1"))

      assertThat(text.parse("1 SHR 1").lines.single().validation)
        .isEqualTo(Validation.Failure.InvalidNameAndNumber("SHR", "1"))
    }

  @Test
  fun `a code of one expansion does not check the name`() = deckTextTest { text ->
    assertThat(text.parse("1 Somebody Else OBF 26").cards.map { it.card.key.id }).containsExactly("sv3-26")
  }

  @Test
  fun `in direct mode two stored cards settle a line with no name without another request`() =
    deckTextTest(CatalogMode.Direct) { text ->
      addToCatalog(
        ExtraExpansion("one", "SHR", listOf(ExtraCard("one-1", "Pikachu", "1"))),
        ExtraExpansion("two", "SHR", listOf(ExtraCard("two-1", "Eevee", "1"))),
        ExtraExpansion("three", "SHR", emptyList()),
      )
      text.lookUp("1 Pikachu SHR 1")
      text.lookUp("1 Eevee SHR 1")
      api.calls.clear()

      val spec = text.newParser().parse(Game.Pokemon, "1 SHR 1")

      assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidNameAndNumber("SHR", "1"))
      assertThat(spec.lookUpCost).isNull()
      assertThat(api.calls).isEmpty()
    }

  private fun addCelebrations() = addToCatalog(
    ExtraExpansion("cel25", "CEL", listOf(ExtraCard("cel25-4", "Flying Pikachu V", "4"))),
    ExtraExpansion("cel25c", "CEL", listOf(ExtraCard("cel25c-4_A", "Charizard", "4"))),
  )

  /** Two expansions with the code SHR, `one` and `two`. */
  private fun addShared(vararg cards: ExtraCard) = addToCatalog(
    ExtraExpansion("one", "SHR", cards.filter { it.id.startsWith("one-") }),
    ExtraExpansion("two", "SHR", cards.filter { it.id.startsWith("two-") }),
  )

  private fun assertFindsByName(card: String, line: String) = deckTextTest { text ->
    addShared(ExtraCard("one-1", "Somebody Else", "1"), ExtraCard("two-1", card, "1"))

    assertThat(text.parse("1 $line SHR 1").cards.map { it.card.key.id }).containsExactly("two-1")
  }

  // endregion

  // region Our own export

  @Test
  fun `an exported English deck imports as the same deck`() = deckTextTest { text ->
    val deck = text.deckOf(
      "sve-2" to 12, "sv3-186" to 4, "base1-95" to 2, "sv3-125" to 3, "sv3-223" to 1, "sv3-27" to 1, "sv3-26" to 4,
      "base1-46" to 2, "sv3-110" to 1,
    )

    text.assertSurvivesExport(deck.id, requests = 2)
  }

  @Test
  fun `an exported deck with Japanese cards imports as the same deck`() = deckTextTest { text ->
    val deck = text.deckOf(
      "sve-2" to 12,
      "sv3-26" to 2,
      "sv3_ja-11" to 2,
      "sv3_ja-60" to 1,
      "sv3_ja-66" to 3,
      "sv3_ja-106" to 4,
    )

    text.assertSurvivesExport(deck.id, requests = 3)
  }

  @Test
  fun `a deck of only Japanese cards needs no list of expansions`() = deckTextTest { text ->
    val deck = text.deckOf("sv3_ja-11" to 4, "sv3_ja-98" to 2)

    text.assertSurvivesExport(deck.id, requests = 1)
  }

  private suspend fun DeckText.assertSurvivesExport(deckId: String, requests: Int) {
    val exported = export(checkNotNull(decks.observeDeck(deckId).first()))
    clearCatalog()
    api.calls.clear()

    val spec = newParser().parse(Game.Pokemon, exported)

    assertThat(spec.canImport).isTrue()
    assertThat(api.calls.size).isEqualTo(requests)
    val copy = decks.import(Game.Pokemon, name = "", cards = spec.cards)
    assertThat(countsOf(copy)).isEqualTo(countsOf(deckId))
  }

  @Test
  fun `a card on two lines is imported with the copies of both`() = deckTextTest { text ->
    val spec = text.parse("2 Arven OBF 186\n1 Arven OBF 186")

    val deckId = text.decks.import(Game.Pokemon, name = "", cards = spec.cards)

    assertThat(text.countsOf(deckId)).isEqualTo(mapOf(keyOf("sv3-186") to 3))
  }

  // endregion

  private val DeckSpec.lines: List<CardSpec> get() = (content as DeckSpec.Content.Parsed).cards

  private fun passDays(count: Int) {
    time.now = (time.nowInstant() + count.days).toLocalDateTime(TimeZone.UTC)
  }
}

/** As PTCG Live writes a list, with cards of the demo catalog. */
private val SixtyCards = """
  Pokémon: 8
  4 Charmander OBF 26
  2 Charmeleon OBF 27
  3 Charizard ex OBF 125
  4 Pidgey OBF 162
  2 Pidgeotto OBF 163
  2 Pidgeot ex OBF 164
  2 Cleffa OBF 80
  1 Mewtwo BS 10

  Trainer: 7
  4 Arven OBF 186
  4 Geeta OBF 188
  4 Poppy OBF 195
  2 Town Store OBF 196
  2 Vengeful Punch OBF 197
  4 Switch BS 95
  4 Bill BS 91

  Energy: 2
  12 Basic Fire Energy SVE 2
  4 Double Colorless Energy BS 96

  Total Cards: 60
""".trimIndent()

private val EnglishObsidianFlames =
  listOf(1, 2, 3, 26, 27, 42, 66, 80, 105, 106, 110, 125, 156, 162, 163, 164, 186, 188, 189, 195, 196, 197, 223, 225)
private val EnglishBaseSet = listOf(1, 2, 4, 6, 10, 15, 16, 24, 30, 32, 35, 42, 43, 44, 46, 58, 63)
