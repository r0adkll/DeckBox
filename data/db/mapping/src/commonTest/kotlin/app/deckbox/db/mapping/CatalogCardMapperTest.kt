package app.deckbox.db.mapping

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ImageDto
import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.TranslatedTextDto
import app.deckbox.backend.contract.VariantAttributesDto
import app.deckbox.backend.contract.VariantDto
import app.deckbox.common.test.db.testCatalog
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.CardVariant
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.Legality
import app.deckbox.core.cards.PokemonNativeText
import app.deckbox.core.cards.PokemonTranslation
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.Stat
import app.deckbox.core.cards.TranslatedText
import app.deckbox.core.cards.VariantAttributes
import app.deckbox.core.games.Game
import app.deckbox.db.catalog.ResultRequest
import app.deckbox.db.user.ensureSnapshot
import app.deckbox.db.user.refreshSnapshot
import app.deckbox.db.user.toCard
import app.deckbox.network.test.CatalogFixtures
import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.flow.first

class CatalogCardMapperTest {

  // Every property

  @Test
  fun aJapaneseCardKeepsItsNativeAndCanonicalValuesFromTheWireToASnapshot() = testCatalog { dao ->
    val dto = CatalogFixtures.JapaneseCard.value
    assertThat(dto.toCard()).isEqualTo(JapaneseCharizard)

    dao.saveCards(listOf(dto.toCatalogCard(Now)))
    val stored = dao.card(JapaneseCharizard.key)?.toCard()
    assertThat(stored).isEqualTo(JapaneseCharizard)

    val snapshot = withUserDatabase { db ->
      db.ensureSnapshot(checkNotNull(stored), Now)
      db.userCardQueries.selectByKey(JapaneseCharizard.key).executeAsOne().toCard()
    }
    assertThat(snapshot).isEqualTo(JapaneseCharizard.withoutPrices())
  }

  @Test
  fun thePropertiesTheJapaneseCardLacksAreMappedToo() = testCatalog { dao ->
    val attributes = CatalogFixtures.JapaneseCard.value.attributes as CardAttributesDto.Pokemon
    val dto = CatalogFixtures.JapaneseCard.value.copy(
      nameEn = null,
      legalities = mapOf("standard" to "Banned"),
      variants = listOf(
        VariantDto(
          name = "altArt",
          images = listOf(ImageDto("back", "s", "m", "l")),
          attributes = VariantAttributesDto(printings = listOf("OP01"), borderColor = "black"),
        ),
        VariantDto(name = "normal"),
      ),
      attributes = attributes.copy(
        types = listOf("Darkness", null),
        level = "76",
        ancientTrait = CardAttributesDto.Pokemon.Ability("α", "trait", "text"),
        resistances = listOf(CardAttributesDto.Pokemon.TypeEffect(null, "-30")),
        flavorText = "flavour",
        translation = PokemonTranslationDto(
          abilities = listOf(null),
          ancientTrait = TranslatedTextDto("Trait", "Text"),
          flavorText = "Flavour",
        ),
      ),
      canonicalIncomplete = true,
    )
    val expected = JapaneseCharizard.copy(
      nameEn = null,
      legalities = mapOf("standard" to Legality("Banned")),
      variants = listOf(
        CardVariant(
          name = "altArt",
          images = listOf(CardImage("back", "s", "m", "l")),
          attributes = VariantAttributes(printings = listOf("OP01"), borderColor = "black"),
        ),
        CardVariant("normal", emptyList(), VariantAttributes()),
      ),
      attributes = JapaneseAttributes.copy(
        types = listOf("Darkness", null),
        level = "76",
        ancientTrait = CardAttributes.Pokemon.Ability("α", "trait", "text"),
        resistances = listOf(CardAttributes.Pokemon.TypeEffect(null, "-30")),
        flavorText = "flavour",
        translation = PokemonTranslation(
          abilities = listOf(null),
          ancientTrait = TranslatedText("Trait", "Text"),
          flavorText = "Flavour",
        ),
        canonicalIncomplete = true,
      ),
    )

    dao.saveCards(listOf(dto.toCatalogCard(Now)))

    assertThat(dao.card(expected.key)?.toCard()).isEqualTo(expected)
  }

  // Attributes

  @Test
  fun unknownAttributesAreStoredAndReadAsUnreadable() = testCatalog { dao ->
    val dto = CatalogFixtures.UnknownGameCard.value.copy(game = "lorcana")
    assertThat(dto.attributes).isEqualTo(CardAttributesDto.Unknown)

    dao.saveCards(listOf(dto.toCatalogCard(Now)))

    val card = dao.card(CardKey("lorcana:en:digimon-1"))?.toCard()
    assertThat(card).isNotNull().isEqualTo(dto.toCard())
    assertThat(card?.attributes).isEqualTo(CardAttributes.Unreadable)
    assertThat(card?.name).isEqualTo("Digimon card")
  }

  @Test
  fun anUnreadableCopyLeavesTheSnapshotAlone() {
    val dto = CatalogFixtures.JapaneseCard.value
    withUserDatabase { db ->
      db.ensureSnapshot(dto.toCard(), Now)
      db.refreshSnapshot(dto.copy(name = "New", attributes = CardAttributesDto.Unknown).toCard(), Now)

      assertThat(db.userCardQueries.selectByKey(JapaneseCharizard.key).executeAsOne().toCard())
        .isEqualTo(JapaneseCharizard.withoutPrices())
    }
  }

  @Test
  fun attributesOfAnotherGameAreRefusedFromTheWireAndAbsentFromTheCatalog() {
    val dto = CatalogFixtures.JapaneseCard.value
    assertFailure { dto.copy(game = "lorcana").toCatalogCard(Now) }.isInstanceOf<IllegalArgumentException>()

    val rows = dto.toCatalogCard(Now)
    assertThat(rows.copy(card = rows.card.copy(game = Game.Lorcana)).toCard()).isNull()
  }

  // Keys

  @Test
  fun theKeysAreBuiltFromTheGameLanguageAndId() {
    val rows = CatalogFixtures.JapaneseCard.value.copy(language = "JA").toCatalogCard(Now)

    assertThat(rows.card.key).isEqualTo(CardKey("pokemon:ja:sv3_ja-66"))
    assertThat(rows.card.language).isEqualTo("ja")
    assertThat(rows.card.id).isEqualTo("sv3_ja-66")
    assertThat(rows.card.expansion_key).isEqualTo(ExpansionKey("pokemon:ja:sv3_ja"))
    assertThat(rows.expansion.key).isEqualTo(rows.card.expansion_key)
    assertThat(rows.variants.map { it.card_key }).containsExactly(rows.card.key)
  }

  // Lists

  @Test
  fun aCardThatCannotBeMappedIsLeftOutOfItsPageAndTheRestKeepTheirOrder() = testCatalog { dao ->
    val (first, second) = CatalogFixtures.CardsPage.value.items
    val page = CatalogFixtures.CardsPage.value.copy(
      items = listOf(
        second,
        CatalogFixtures.UnknownGameCard.value,
        first.copy(id = " "),
        first.copy(game = "lorcana"),
        first,
      ),
      page = 2,
      count = 5,
      totalCount = 105,
      nextPage = 3,
    )
    val request = ResultRequest(Game.Pokemon, "en", "expansion:base1")

    dao.saveResultPage(request, page, Now)

    assertThat(dao.observeResultCards(request).first().map { it.card.id }).containsExactly("base1-96", "base1-4")
    val stored = dao.observeResultPages(request).first().single()
    assertThat(listOf(stored.page, stored.count, stored.total_count, stored.next_page))
      .containsExactly(2, 5, 105, 3)
    assertThat(stored.fetched_at).isEqualTo(Now)
  }

  // The expansion of a card

  @Test
  fun aMissingExpansionCodeAndEnglishNameComeFromTheStoredExpansion() = testCatalog { dao ->
    val known = CatalogFixtures.Expansion.value.toExpansionRow(Now)
    dao.saveExpansions(Game.Pokemon, "ja", listOf(known), Now)
    val dto = CatalogFixtures.JapaneseCard.value.withoutExpansionExtras()

    dao.saveCards(listOf(dto.toCatalogCard(Now)))

    assertThat(dao.card(JapaneseCharizard.key)?.toCard()?.expansion).isEqualTo(JapaneseCharizard.expansion)
    assertThat(dto.toCard(storedExpansion = known).expansion).isEqualTo(JapaneseCharizard.expansion)
    assertThat(dto.toCard().expansion)
      .isEqualTo(JapaneseCharizard.expansion.copy(nameEn = null, code = null))
  }

  @Test
  fun theResponsesExpansionValuesWinOverStoredOnesAndAnotherExpansionIsRefused() {
    val dto = CatalogFixtures.JapaneseCard.value
    val stored = CatalogFixtures.Expansion.value.toExpansionRow(Now)

    assertThat(dto.toCard(stored.copy(name_en = "Old", code = "OLD")).expansion)
      .isEqualTo(JapaneseCharizard.expansion)
    assertFailure { dto.toCard(CatalogFixtures.Expansions.value.first().toExpansionRow(Now)) }
      .isInstanceOf<IllegalArgumentException>()
  }

  @Test
  fun refreshingASnapshotFromACardWithoutTheExpansionCodeKeepsIt() {
    val dto = CatalogFixtures.JapaneseCard.value
    withUserDatabase { db ->
      db.ensureSnapshot(dto.toCard(), Now)
      db.refreshSnapshot(dto.copy(artist = "New").withoutExpansionExtras().toCard(), Now)

      assertThat(db.userCardQueries.selectByKey(JapaneseCharizard.key).executeAsOne().toCard())
        .isEqualTo(JapaneseCharizard.withoutPrices().copy(artist = "New"))
    }
  }

  private fun CardDto.withoutExpansionExtras() = copy(expansion = expansion.copy(nameEn = null, code = null))

  private fun Card.withoutPrices() = copy(
    variants = variants.map { it.copy(rawPrices = null, gradedPrices = null, pricesFetchedAt = null) },
  )
}

private val Now = Instant.parse("2030-01-01T00:00:00Z")

/** [CatalogFixtures.JapaneseCard] in the domain. */
private val JapaneseAttributes = CardAttributes.Pokemon(
  supertype = "Pokémon",
  subtypes = listOf("Stage 2", "ex"),
  types = listOf("Darkness"),
  hp = Stat("330", 330),
  level = null,
  evolvesFrom = listOf("Charmeleon"),
  ancientTrait = null,
  abilities = listOf(CardAttributes.Pokemon.Ability("特性", "れんごくしはい", "山札から")),
  attacks = listOf(CardAttributes.Pokemon.Attack(listOf("Fire", "Fire"), 2, "バーニングダーク", "追加", "180+")),
  weaknesses = listOf(CardAttributes.Pokemon.TypeEffect("Grass", "×2")),
  resistances = emptyList(),
  retreatCost = listOf("Colorless", "Colorless"),
  convertedRetreatCost = Stat("2", 2),
  nationalPokedexNumbers = listOf(6),
  flavorText = null,
  regulationMark = "G",
  native = PokemonNativeText(
    supertype = "ポケモン",
    subtypes = listOf("2進化", "ex"),
    types = listOf("悪"),
    weaknessTypes = listOf("草"),
    retreatCost = listOf("無色", "無色"),
    attackCosts = listOf(listOf("炎", "炎")),
    evolvesFrom = listOf("リザード"),
    rarity = "ダブルレア",
  ),
  translation = PokemonTranslation(
    abilities = listOf(
      TranslatedText("Infernal Reign", "Search your deck for up to 3 Basic Fire Energy.", "Ability"),
    ),
    attacks = listOf(
      TranslatedText(
        "Burning Darkness",
        "This attack does 30 more damage for each Prize card your opponent has taken.",
      ),
    ),
    rules = listOf(null, "When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."),
  ),
)

private val JapaneseCharizard = Card(
  key = CardKey("pokemon:ja:sv3_ja-66"),
  name = "リザードンex",
  nameEn = "Charizard ex",
  number = "66",
  printedNumber = "066/108",
  sortOrder = 66,
  rarity = "Double Rare",
  rarityCode = "RR",
  artist = "5ban Graphics",
  rules = listOf("ルール1", "ルール2"),
  images = listOf(CardImage("front", "https://s", "https://m", "https://l")),
  expansion = ExpansionSummary(
    key = ExpansionKey("pokemon:ja:sv3_ja"),
    name = "黒炎の支配者",
    nameEn = "Ruler of the Black Flame",
    code = "SV3",
  ),
  legalities = emptyMap(),
  variants = listOf(
    CardVariant(
      name = "holofoil",
      images = emptyList(),
      attributes = VariantAttributes(),
      rawPrices = listOf(Price.Raw("NM", market = 915.43, low = null, currency = "USD")),
      gradedPrices = listOf(
        Price.Graded("PSA", "9.5", market = 2567.88, low = 2350.5, mid = 2566.5, high = 2650.5, currency = "USD"),
      ),
      pricesFetchedAt = Instant.parse("2026-12-29T10:15:30Z"),
    ),
  ),
  attributes = JapaneseAttributes,
)
