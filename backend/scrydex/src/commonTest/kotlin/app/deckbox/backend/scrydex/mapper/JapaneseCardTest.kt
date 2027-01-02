package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.CardAttributesDto.Pokemon
import app.deckbox.backend.contract.ExpansionRefDto
import app.deckbox.backend.contract.PokemonNativeTextDto
import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.StatDto
import app.deckbox.backend.contract.TranslatedTextDto
import app.deckbox.backend.scrydex.Fixtures
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Ability
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Attack
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.TypeEffect
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

/** The canonical values, printed values and translation of Japanese cards. Design 0001, section 3. */
class JapaneseCardTest {

  /** Every printed value is in the fallback table, except for the rarity, "evolves from" and the name. */
  private val moth = JapaneseCard.copy(
    rarity = "みほんレア",
    subtypes = listOf("1進化"),
    types = listOf("草"),
    evolvesFrom = listOf("かみのむし"),
    rules = listOf("きそく一", "きそく二"),
    ancientTrait = Ability(name = "むかし", text = "むかしの文"),
    abilities = listOf(Ability("特性", "しみ", "しみの文")),
    attacks = listOf(
      Attack(listOf("草", "無"), "2", "よごす", text = "よごす文", damage = "30+"),
      Attack(listOf("無"), "1", "おる", text = null, damage = null),
    ),
    weaknesses = listOf(TypeEffect("炎", "×2")),
    resistances = listOf(TypeEffect("水", "-30")),
    retreatCost = listOf("無"),
    convertedRetreatCost = "1",
    flavorText = "みほんの文",
    translation = null,
  )

  private val translatedMoth = moth.english {
    copy(
      name = "Inkwell Moth",
      rarity = "Specimen Rare",
      supertype = "Pokémon",
      subtypes = listOf("Stage 1"),
      types = listOf("Grass"),
      evolvesFrom = listOf("Paper Grub"),
      rules = listOf("Rule one", "Rule two"),
      ancientTrait = Ability(name = "Long ago", text = "An old text"),
      abilities = listOf(Ability("Ability", "Blot", "A blot text")),
      attacks = listOf(
        Attack(listOf("Grass", "Colorless"), "2", "Smudge", text = "A smudge text", damage = "30+"),
        Attack(listOf("Colorless"), "1", "Fold", text = "", damage = ""),
      ),
      weaknesses = listOf(TypeEffect("Fire", "×2")),
      resistances = listOf(TypeEffect("Water", "-30")),
      retreatCost = listOf("Colorless"),
      flavorText = "A flavor text",
    )
  }

  private val printedMoth = PokemonNativeTextDto(
    supertype = "ポケモン",
    subtypes = listOf("1進化"),
    types = listOf("草"),
    weaknessTypes = listOf("炎"),
    resistanceTypes = listOf("水"),
    retreatCost = listOf("無"),
    attackCosts = listOf(listOf("草", "無"), listOf("無")),
    evolvesFrom = listOf("かみのむし"),
    rarity = "みほんレア",
  )

  private val canonicalMoth = Pokemon(
    supertype = "Pokémon",
    subtypes = listOf("Stage 1"),
    types = listOf("Grass"),
    hp = StatDto("50", 50),
    level = null,
    evolvesFrom = listOf("Paper Grub"),
    ancientTrait = Pokemon.Ability(null, "むかし", "むかしの文"),
    abilities = listOf(Pokemon.Ability("特性", "しみ", "しみの文")),
    attacks = listOf(
      Pokemon.Attack(listOf("Grass", "Colorless"), 2, "よごす", "よごす文", "30+"),
      Pokemon.Attack(listOf("Colorless"), 1, "おる", text = null, damage = null),
    ),
    weaknesses = listOf(Pokemon.TypeEffect("Fire", "×2")),
    resistances = listOf(Pokemon.TypeEffect("Water", "-30")),
    retreatCost = listOf("Colorless"),
    convertedRetreatCost = StatDto("1", 1),
    nationalPokedexNumbers = emptyList(),
    flavorText = "みほんの文",
    regulationMark = null,
    native = printedMoth,
    translation = PokemonTranslationDto(
      abilities = listOf(TranslatedTextDto("Blot", "A blot text", "Ability")),
      attacks = listOf(TranslatedTextDto("Smudge", "A smudge text"), TranslatedTextDto("Fold")),
      rules = listOf("Rule one", "Rule two"),
      ancientTrait = TranslatedTextDto("Long ago", "An old text"),
      flavorText = "A flavor text",
    ),
  )

  @Test
  fun aFullTranslation() {
    val card = translatedMoth.map()

    assertThat(card.language).isEqualTo("ja")
    assertThat(card.name).isEqualTo("ダミーカード")
    assertThat(card.nameEn).isEqualTo("Inkwell Moth")
    assertThat(card.rarity).isEqualTo("Specimen Rare")
    assertThat(card.rules).containsExactly("きそく一", "きそく二")
    assertThat(card.attributes).isEqualTo(canonicalMoth)
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun noTranslationFallsBackToTheTableAndHasNoName() {
    val card = moth.map()

    assertThat(card.name).isEqualTo("ダミーカード")
    assertThat(card.nameEn).isNull()
    assertThat(card.rarity).isNull()
    assertThat(card.attributes).isEqualTo(canonicalMoth.copy(evolvesFrom = listOf(null), translation = null))
    assertThat(card.canonicalIncomplete).isTrue()
  }

  @Test
  fun aPartialTranslationIsCompletedFromTheTable() {
    val card = moth.english {
      copy(name = "Inkwell Moth", attacks = listOf(Attack(name = "Smudge"), Attack(name = " ")))
    }.map()

    assertThat(card.nameEn).isEqualTo("Inkwell Moth")
    assertThat(card.rarity).isNull()
    assertThat(card.attributes).isEqualTo(
      canonicalMoth.copy(
        evolvesFrom = listOf(null),
        translation = PokemonTranslationDto(attacks = listOf(TranslatedTextDto("Smudge"), null)),
      ),
    )
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun aCardWithoutAnEnglishNameIsIncompleteThoughTheRestIsTranslated() {
    for (name in listOf(null, " ")) {
      val card = translatedMoth.english { copy(name = name) }.map()

      assertThat(card.nameEn).isNull()
      assertThat(card.attributes).isEqualTo(canonicalMoth)
      assertThat(card.canonicalIncomplete).isTrue()
    }
  }

  @Test
  fun aTranslatedListOfAnotherLengthIsDropped() {
    val card = translatedMoth.english {
      copy(
        rules = listOf("Both rules in one"),
        abilities = emptyList(),
        attacks = attacks + Attack(name = "A third"),
        types = listOf("Fire", "Psychic"),
        retreatCost = listOf("Fire", "Fire"),
        weaknesses = emptyList(),
        evolvesFrom = listOf("Paper Grub", "Ink Grub"),
      )
    }.map()

    assertThat(card.attributes).isEqualTo(
      canonicalMoth.copy(
        evolvesFrom = listOf(null),
        translation = canonicalMoth.translation?.copy(
          rules = emptyList(),
          abilities = emptyList(),
          attacks = emptyList(),
        ),
      ),
    )
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun anUnknownValueInAListIsNullAtItsPlace() {
    val card = JapaneseCard.copy(retreatCost = listOf("無", "墨", "無")).map()

    assertThat(card.pokemon.retreatCost).containsExactly("Colorless", null, "Colorless")
    assertThat(card.pokemon.native?.retreatCost).isNotNull().containsExactly("無", "墨", "無")
    assertThat(card.canonicalIncomplete).isTrue()
  }

  @Test
  fun anUnknownValueAnywhereThatDecksReadMarksTheCard() {
    fun incomplete(change: ScrydexPokemonCard.() -> ScrydexPokemonCard) =
      JapaneseCard.english { copy(supertype = null, subtypes = emptyList()) }.change().map().canonicalIncomplete

    assertThat(incomplete { this }).isFalse()
    assertThat(incomplete { copy(supertype = "墨") }).isTrue()
    assertThat(incomplete { copy(supertype = null) }).isTrue()
    assertThat(incomplete { copy(subtypes = listOf("たね", "墨")) }).isTrue()
    assertThat(incomplete { copy(types = listOf("墨")) }).isTrue()
    assertThat(incomplete { copy(weaknesses = listOf(TypeEffect("墨", "×2"))) }).isTrue()
    assertThat(incomplete { copy(resistances = listOf(TypeEffect(null, "-30"))) }).isTrue()
    assertThat(incomplete { copy(attacks = listOf(Attack(listOf("無", "墨"), name = "おる"))) }).isTrue()
  }

  @Test
  fun anUnknownRarityOrEvolvesFromDoesNotMarkTheCard() {
    val card = JapaneseCard.copy(rarity = "みほんレア", evolvesFrom = listOf("かみのむし")).map()

    assertThat(card.rarity).isNull()
    assertThat(card.pokemon.evolvesFrom).containsExactly(null)
    assertThat(card.pokemon.native?.rarity).isEqualTo("みほんレア")
    assertThat(card.pokemon.native?.evolvesFrom).isNotNull().containsExactly("かみのむし")
    assertThat(card.canonicalIncomplete).isFalse()
  }

  /** `ex` is printed on two kinds of card, so without a translation it is not known which one it is. */
  @Test
  fun exIsWhatItsTranslationSays() {
    fun subtype(english: String?) = JapaneseCard.copy(subtypes = listOf("ex"))
      .english { copy(subtypes = listOfNotNull(english)) }
      .map()

    assertThat(subtype("ex").pokemon.subtypes).containsExactly("ex")
    assertThat(subtype("EX").pokemon.subtypes).containsExactly("EX")
    assertThat(subtype(null).pokemon.subtypes).containsExactly(null)
    assertThat(subtype(null).canonicalIncomplete).isTrue()
  }

  @Test
  fun aPrintedValueThatIsAlreadyEnglishStandsForItself() {
    val card = JapaneseCard.copy(
      supertype = "Pokémon",
      subtypes = listOf("VMAX", "Delta Species", "Z"),
      types = listOf("Fire"),
    )
      .english { copy(supertype = null, subtypes = emptyList()) }
      .map()

    assertThat(card.pokemon.supertype).isEqualTo("Pokémon")
    assertThat(card.pokemon.subtypes).containsExactly("VMAX", "Delta Species", "Z")
    assertThat(card.pokemon.types).containsExactly("Fire")
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun oneOfTwoSpellingsIsUsed() {
    val card = JapaneseCard.copy(subtypes = listOf("メガ"), rarity = "シークレットレア")
      .english { copy(subtypes = listOf("Mega"), rarity = "Secret Rare") }
      .map()

    assertThat(card.pokemon.subtypes).containsExactly("MEGA")
    assertThat(card.rarity).isEqualTo("Rare Secret")
  }

  @Test
  fun noneIsNoRarity() {
    val card = JapaneseCard.copy(rarity = null).english { copy(rarity = "None") }.map()

    assertThat(card.rarity).isNull()
    assertThat(card.pokemon.native?.rarity).isNull()
  }

  @Test
  fun aTranslationWithoutTextsIsNone() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(
      """
        {
          "id": "zz2_ja-4", "name": "ダミー", "language_code": "JA", "supertype": "ポケモン", "subtypes": ["たね"],
          "rules": [], "attacks": [{"name": "ためし", "damage": null}],
          "translation": {"en": {"name": "Dummy", "rules": null, "abilities": null, "attacks": [{"damage": ""}]}}
        }
      """.trimIndent(),
    ).map()

    assertThat(card.pokemon.translation).isNull()
    assertThat(card.pokemon.attacks.single().damage).isNull()
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun entitiesInTheTranslationAreDecodedAndNamesTidied() {
    val card = translatedMoth.english {
      copy(
        name = " Ink  &amp; Paper ",
        flavorText = "Pens &amp; paper",
        rules = listOf("A &lt; B", "C"),
        evolvesFrom = listOf("Paper  Grub"),
      )
    }.map()

    assertThat(card.nameEn).isEqualTo("Ink & Paper")
    assertThat(card.pokemon.evolvesFrom).containsExactly("Paper Grub")
    assertThat(card.pokemon.translation?.flavorText).isEqualTo("Pens & paper")
    assertThat(card.pokemon.translation?.rules).isNotNull().containsExactly("A < B", "C")
  }

  @Test
  fun theExpansionHasItsCodeAndEnglishName() {
    val expansion = ScrydexPokemonCard.Expansion(
      id = "zz2_ja",
      name = "みほん",
      code = "MHN",
      translation = ScrydexExpansion.Translation(ScrydexExpansion.English("Specimen")),
    )

    assertThat(JapaneseCard.copy(expansion = expansion).map().expansion)
      .isEqualTo(ExpansionRefDto("zz2_ja", "みほん", "Specimen", "MHN"))
    assertThat(JapaneseCard.copy(expansion = expansion.copy(code = null, translation = null)).map().expansion)
      .isEqualTo(ExpansionRefDto("zz2_ja", "みほん", nameEn = null, code = null))
  }

  @Test
  fun anAnswerOfScrydex() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(Fixtures.japaneseCard).map()

    assertThat(card.nameEn).isEqualTo("Dummy Card")
    assertThat(card.pokemon.attacks.single().cost).containsExactly("Water")
    assertThat(card.pokemon.translation).isEqualTo(PokemonTranslationDto(attacks = listOf(TranslatedTextDto("Trial"))))
    assertThat(card.canonicalIncomplete).isFalse()
  }

  // Subtypes that Scrydex leaves out. The printed word goes to the same place in the native list.

  @Test
  fun aBasicEnergyWithoutSubtypesIsBasic() {
    val energy = JapaneseCard.copy(name = "基本墨エネルギー", supertype = "エネルギー", subtypes = emptyList(), hp = null)
      .english { copy(name = "Ink Energy", supertype = "Energy", subtypes = emptyList()) }

    val card = energy.map()
    assertThat(card.pokemon.subtypes).containsExactly("Basic")
    assertThat(card.pokemon.native?.subtypes).isNotNull().containsExactly("基本")
    assertThat(card.canonicalIncomplete).isFalse()

    val unknown = energy.copy(name = "墨エネルギー").map()
    assertThat(unknown.pokemon.subtypes).isEmpty()
    assertThat(unknown.canonicalIncomplete).isTrue()
  }

  @Test
  fun aBasicEnergyThatHasASubtypeIsLeftAlone() {
    val card = JapaneseCard.copy(name = "基本墨エネルギー", supertype = "エネルギー", subtypes = listOf("特別"))
      .english { copy(supertype = "Energy", subtypes = listOf("Special")) }
      .map()

    assertThat(card.pokemon.subtypes).containsExactly("Special")
  }

  @Test
  fun anAceSpecIsKnownByItsRarityOrItsRule() {
    val item = JapaneseCard.copy(supertype = "トレーナー", subtypes = listOf("道具"), hp = null)
      .english { copy(supertype = "Trainer", subtypes = listOf("Item")) }
    val rule = "You can't have more than 1 ACE SPEC card in your deck."

    val aceSpecs = listOf(
      item.copy(rarity = "ACE SPEC"),
      item.english { copy(rarity = "ACE SPEC") },
      // Scrydex's rules do not always line up with the printed ones, and this still counts
      item.english { copy(rules = listOf("Throw the ink.", rule)) },
      item.english { copy(rules = listOf("Throw the ink.\n$rule")) },
      item.english { copy(rules = listOf(rule.replace('\'', '’'))) },
    )
    for (card in aceSpecs.map { it.map() }) {
      assertThat(card.pokemon.subtypes).containsExactly("Item", "ACE SPEC")
      assertThat(card.pokemon.native?.subtypes).isNotNull().containsExactly("道具", "ACE SPEC")
      assertThat(card.canonicalIncomplete).isFalse()
    }
    assertThat(item.map().pokemon.subtypes).containsExactly("Item")
  }

  @Test
  fun anAceSpecThatHasTheSubtypeGetsNoSecondOne() {
    val card = JapaneseCard.copy(supertype = "トレーナー", subtypes = listOf("ACE SPEC"), rarity = "ACE SPEC")
      .english { copy(supertype = "Trainer", subtypes = listOf("ACE SPEC")) }
      .map()

    assertThat(card.pokemon.subtypes).containsExactly("ACE SPEC")
  }

  @Test
  fun aRadiantPokemonIsKnownByItsPrintedName() {
    val card = JapaneseCard.copy(name = "かがやくダミー").map()

    assertThat(card.pokemon.subtypes).containsExactly("Basic", "Radiant")
    assertThat(card.pokemon.native?.subtypes).isNotNull().containsExactly("たね", "かがやく")

    val trainer = JapaneseCard.copy(name = "かがやくダミー", supertype = "トレーナー")
      .english { copy(supertype = "Trainer") }
      .map()
    assertThat(trainer.pokemon.subtypes).containsExactly("Basic")
  }

  @Test
  fun theSignsOfJapaneseCardsDoNotCountOnEnglishOnes() {
    val card = EnglishCard.copy(name = "かがやくダミー", rarity = "ACE SPEC").map()

    assertThat(card.pokemon.subtypes).containsExactly("Basic")
  }

  @Test
  fun onlyATrainerMayHaveNoSubtypes() {
    fun incomplete(printed: String, english: String) = JapaneseCard.copy(supertype = printed, subtypes = emptyList())
      .english { copy(supertype = english, subtypes = emptyList()) }
      .map().canonicalIncomplete

    assertThat(incomplete("ポケモン", "Pokémon")).isTrue()
    assertThat(incomplete("エネルギー", "Energy")).isTrue()
    assertThat(incomplete("トレーナー", "Trainer")).isFalse()
  }
}
