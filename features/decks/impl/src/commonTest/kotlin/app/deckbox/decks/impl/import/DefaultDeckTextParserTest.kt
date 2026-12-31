package app.deckbox.decks.impl.import

import app.deckbox.common.test.coroutines.asTestDispatcherProvider
import app.deckbox.core.cards.stack
import app.deckbox.core.model.Card
import app.deckbox.decks.impl.BrilliantStars
import app.deckbox.decks.impl.CharizardDeck
import app.deckbox.decks.impl.CrownZenith
import app.deckbox.decks.impl.FakeCardRepository
import app.deckbox.decks.impl.FakeExpansionsRepository
import app.deckbox.decks.impl.ObsidianFlames
import app.deckbox.decks.impl.PaldeaEvolved
import app.deckbox.decks.impl.ParadoxRift
import app.deckbox.decks.impl.Pokemon151
import app.deckbox.decks.impl.ScarletViolet
import app.deckbox.decks.impl.ScarletVioletEnergies
import app.deckbox.decks.impl.SilverTempest
import app.deckbox.decks.impl.TemporalForces
import app.deckbox.decks.impl.deck
import app.deckbox.decks.impl.expansion
import app.deckbox.decks.impl.export.TextConverter
import app.deckbox.decks.impl.pokemon
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.CardSpec.ParseResult
import app.deckbox.features.decks.api.import.CardSpec.Validation
import app.deckbox.features.decks.api.import.DeckSpec
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

class DefaultDeckTextParserTest {

  private val cards = FakeCardRepository(catalog = CharizardDeck.map { it.card })

  private val expansions = FakeExpansionsRepository(
    ScarletViolet,
    PaldeaEvolved,
    ObsidianFlames,
    Pokemon151,
    ParadoxRift,
    TemporalForces,
    BrilliantStars,
    SilverTempest,
    CrownZenith,
    ScarletVioletEnergies,
  )

  private val nestBall = CharizardDeck.first { it.card.name == "Nest Ball" }.card
  private val fireEnergy = CharizardDeck.first { it.card.name == "Basic Fire Energy" }.card

  // region Whole lists

  @Test
  fun `full PTCG Live list imports every card with its count`() = runTest {
    val spec = parser().parse(PtcgLiveDeckList)

    assertThat(spec.originalText).isEqualTo(PtcgLiveDeckList)
    assertThat(spec.canImport).isTrue()
    assertThat(spec.cards).isEqualTo(CharizardDeck)
    assertThat(spec.cards.sumOf { it.count }).isEqualTo(60)
    assertThat(cards.requestedIds).containsExactly(CharizardDeck.map { it.card.id })
  }

  @Test
  fun `headings and blank lines are kept as errors without blocking the import`() = runTest {
    val spec = parser().parse("Trainer: 1\n\n3 Nest Ball SVI 181\n\nTotal Cards: 3")

    assertThat(spec.lines).containsExactly(
      CardSpec("Trainer: 1", ParseResult.Error.Invalid),
      CardSpec("", ParseResult.Error.Invalid),
      CardSpec(
        line = "3 Nest Ball SVI 181",
        result = ParseResult.Success(3, "Nest Ball", "SVI", "181"),
        validation = Validation.Success(nestBall.stack(3)),
      ),
      CardSpec("", ParseResult.Error.Invalid),
      CardSpec("Total Cards: 3", ParseResult.Error.MissingCount),
    )
    assertThat(spec.canImport).isTrue()
  }

  @Test
  fun `windows line endings are split`() = runTest {
    val spec = parser().parse("3 Nest Ball SVI 181\r\n6 Basic Fire Energy SVE 2")

    assertThat(spec.lines.map { it.line }).containsExactly("3 Nest Ball SVI 181", "6 Basic Fire Energy SVE 2")
    assertThat(spec.cards).containsExactly(nestBall.stack(3), fireEnergy.stack(6))
  }

  @Test
  fun `empty text is empty content`() = runTest {
    val spec = parser().parse("")

    assertThat(spec).isEqualTo(DeckSpec("", DeckSpec.Content.Empty))
    assertThat(spec.canImport).isFalse()
    assertThat(cards.requestedIds).isEmpty()
  }

  @Test
  fun `text with no cards can be imported - documents current behaviour`() = runTest {
    val spec = parser().parse("   ")

    assertThat(spec.lines).containsExactly(CardSpec("   ", ParseResult.Error.Invalid))
    assertThat(spec.cards).isEmpty()
    assertThat(spec.canImport).isTrue()
  }

  @Test
  fun `our own text export imports no cards - documents current behaviour of rejecting the leading asterisk`() =
    runTest {
      val deck = deck("Charizard ex")
      val exported = TextConverter(FakeCardRepository(decks = mapOf(deck.id to CharizardDeck))).convert(deck)

      val spec = parser().parse(exported)

      assertThat(spec.lines.single { it.line == "* 3 Nest Ball SVI 181" })
        .isEqualTo(CardSpec("* 3 Nest Ball SVI 181", ParseResult.Error.MissingCount))
      assertThat(spec.cards).isEmpty()
      assertThat(spec.canImport).isTrue()
    }

  // endregion

  // region Single lines

  @Test
  fun `surrounding whitespace is ignored but kept in the line`() = runTest {
    val spec = parser().parse("  3 Nest Ball SVI 181 ")

    assertThat(spec.lines.single()).isEqualTo(
      CardSpec(
        line = "  3 Nest Ball SVI 181 ",
        result = ParseResult.Success(3, "Nest Ball", "SVI", "181"),
        validation = Validation.Success(nestBall.stack(3)),
      ),
    )
  }

  @Test
  fun `line with only a count set code and number has no name`() = runTest {
    val spec = parser().parse("3 SVI 181")

    assertThat(spec.lines.single().result).isEqualTo(ParseResult.Success(3, null, "SVI", "181"))
    assertThat(spec.cards).containsExactly(nestBall.stack(3))
  }

  @Test
  fun `generic energy without a set code uses the scarlet and violet energies`() = runTest {
    val spec = parser().parse("4 Fire Energy 2")

    assertThat(spec.lines.single().result).isEqualTo(ParseResult.Success(4, "Fire", "SVE", "2"))
    assertThat(spec.cards).containsExactly(fireEnergy.stack(4))
  }

  @Test
  fun `the name is not checked against the card that was found - documents current behaviour`() = runTest {
    val spec = parser().parse("3 Ultra Ball SVI 181")

    assertThat(spec.cards).containsExactly(nestBall.stack(3))
  }

  @Test
  fun `repeated lines stay separate stacks`() = runTest {
    val spec = parser().parse("2 Nest Ball SVI 181\n1 Nest Ball SVI 181")

    assertThat(spec.cards).containsExactly(nestBall.stack(2), nestBall.stack(1))
  }

  @Test
  fun `PTCG Live holo marker is read as the number - documents current behaviour`() = runTest {
    val spec = parser().parse("3 Charizard ex OBF 125 PH")

    assertThat(spec.lines.single()).isEqualTo(
      CardSpec(
        line = "3 Charizard ex OBF 125 PH",
        result = ParseResult.Success(3, "Charizard ex OBF", "125", "PH"),
        validation = Validation.Failure.InvalidSetCode("125"),
      ),
    )
  }

  // endregion

  // region Validation failures

  @Test
  fun `unknown set code blocks the import but keeps the valid cards`() = runTest {
    val spec = parser().parse("3 Nest Ball SVI 181\n1 Pikachu XXX 5")

    assertThat(spec.lines.last().validation).isEqualTo(Validation.Failure.InvalidSetCode("XXX"))
    assertThat(spec.cards).containsExactly(nestBall.stack(3))
    assertThat(spec.canImport).isFalse()
    assertThat(cards.requestedIds).containsExactly(listOf("sv1-181"))
  }

  @Test
  fun `unknown number in a known set blocks the import`() = runTest {
    val spec = parser().parse("1 Pikachu SVI 9999")

    assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidNumber("SVI", "9999"))
    assertThat(spec.canImport).isFalse()
  }

  @Test
  fun `failure to load expansions marks every set code invalid`() = runTest {
    val offline = FakeExpansionsRepository { throw IllegalStateException("offline") }

    val spec = parser(expansions = offline).parse("3 Nest Ball SVI 181\n1 Super Rod PAL 188")

    assertThat(spec.lines.map { it.validation }).containsExactly(
      Validation.Failure.InvalidSetCode("SVI"),
      Validation.Failure.InvalidSetCode("PAL"),
    )
  }

  @Test
  fun `failure to load cards marks every number invalid`() = runTest {
    val offline = FakeCardRepository { throw IllegalStateException("offline") }

    val spec = parser(cards = offline).parse("3 Nest Ball SVI 181")

    assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidNumber("SVI", "181"))
    assertThat(spec.canImport).isFalse()
  }

  @Test
  fun `lowercase set code is invalid - documents current behaviour`() = runTest {
    val spec = parser().parse("3 Nest Ball svi 181")

    assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidSetCode("svi"))
  }

  // endregion

  // region Expansion lookup

  @Test
  fun `each set code is requested once`() = runTest {
    val requested = mutableListOf<Set<String>>()
    val recording = FakeExpansionsRepository { codes ->
      requested += codes
      listOf(ScarletViolet, PaldeaEvolved)
    }

    parser(expansions = recording).parse("3 Nest Ball SVI 181\n4 Ultra Ball SVI 196\n1 Super Rod PAL 188")

    assertThat(requested).containsExactly(setOf("SVI", "PAL"))
  }

  @Test
  fun `expansion without a ptcgo code is matched by id`() = runTest {
    val mcDonalds = expansion("mcd21", ptcgoCode = null)
    val pikachu = pokemon("Pikachu", mcDonalds, "25")

    val spec = parser(
      cards = FakeCardRepository(catalog = listOf(pikachu)),
      expansions = FakeExpansionsRepository(mcDonalds),
    ).parse("1 Pikachu mcd21 25")

    assertThat(spec.cards).containsExactly(pikachu.stack(1))
  }

  @Test
  fun `only the first expansion sharing a set code is searched - documents current behaviour`() = runTest {
    val trainerGallery = expansion("swsh9tg", "BRS")
    val flareon = pokemon("Flareon", trainerGallery, "TG01")

    val spec = parser(
      cards = FakeCardRepository(catalog = listOf<Card>(flareon)),
      expansions = FakeExpansionsRepository(BrilliantStars, trainerGallery),
    ).parse("1 Flareon BRS TG01")

    assertThat(spec.lines.single().validation).isEqualTo(Validation.Failure.InvalidNumber("BRS", "TG01"))
  }

  // endregion

  private val DeckSpec.lines: List<CardSpec> get() = (content as DeckSpec.Content.Parsed).cards

  private fun TestScope.parser(
    cards: FakeCardRepository = this@DefaultDeckTextParserTest.cards,
    expansions: FakeExpansionsRepository = this@DefaultDeckTextParserTest.expansions,
  ) = DefaultDeckTextParser(cards, expansions, asTestDispatcherProvider())
}

private val PtcgLiveDeckList = """
  Pokémon: 9
  4 Charmander MEW 4
  1 Charmeleon MEW 5
  3 Charizard ex OBF 125
  2 Pidgey MEW 16
  2 Pidgeot ex OBF 164
  1 Radiant Charizard CRZ 20
  1 Rotom V CRZ 45
  1 Lumineon V BRS 40
  1 Manaphy BRS 41

  Trainer: 16
  4 Arven SVI 166
  4 Iono PAL 185
  2 Boss's Orders PAL 172
  4 Buddy-Buddy Poffin TEF 144
  4 Rare Candy SVI 191
  4 Ultra Ball SVI 196
  3 Nest Ball SVI 181
  1 Super Rod PAL 188
  2 Counter Catcher PAR 160
  1 Prime Catcher TEF 157
  1 Forest Seal Stone SIT 156
  2 Technical Machine: Evolution PAR 178
  1 Collapsed Stadium BRS 137
  2 Artazon PAL 171
  2 Switch SVI 194
  1 Lost Vacuum CRZ 135

  Energy: 1
  6 Basic Fire Energy SVE 2

  Total Cards: 60
""".trimIndent()
