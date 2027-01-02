package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.CardAttributesDto.Pokemon
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.contract.ExpansionRefDto
import app.deckbox.backend.contract.ImageDto
import app.deckbox.backend.contract.StatDto
import app.deckbox.backend.scrydex.Fixtures
import app.deckbox.backend.scrydex.dto.ScrydexImage
import app.deckbox.backend.scrydex.dto.ScrydexJson
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Attack
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Legality
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import kotlin.test.Test

class EnglishCardTest {

  @Test
  fun everyField() {
    val card = ScrydexJson.decodeFromString<ScrydexPokemonCard>(Fixtures.englishCard).map()

    assertThat(card.copy(variants = emptyList())).isEqualTo(
      CardDto(
        id = "zz1-7",
        game = "pokemon",
        language = "en",
        name = "Inkwell Moth",
        nameEn = "Inkwell Moth",
        number = "7",
        printedNumber = "7/12",
        sortOrder = 7,
        rarity = "Common",
        rarityCode = "C",
        artist = "Nobody",
        rules = emptyList(),
        images = listOf(
          ImageDto(
            type = "front",
            small = "https://images.example/zz1-7/small",
            medium = "https://images.example/zz1-7/medium",
            large = "https://images.example/zz1-7/large",
          ),
        ),
        expansion = ExpansionRefDto("zz1", "Paper Harbor", nameEn = "Paper Harbor", code = "PHB"),
        legalities = mapOf("standard" to "Legal", "expanded" to "Not Legal"),
        variants = emptyList(),
        attributes = Pokemon(
          supertype = "Pokémon",
          subtypes = listOf("Stage 1"),
          types = listOf("Grass"),
          hp = StatDto("70", 70),
          level = null,
          evolvesFrom = listOf("Paper Grub"),
          ancientTrait = null,
          abilities = listOf(Pokemon.Ability("Ability", "Blot", "An invented ability.")),
          attacks = listOf(
            Pokemon.Attack(listOf("Grass", "Colorless"), 2, "Smudge", text = null, damage = "30+"),
            Pokemon.Attack(listOf("Colorless"), 1, "Fold", text = null, damage = null),
          ),
          weaknesses = listOf(Pokemon.TypeEffect("Fire", "×2")),
          resistances = emptyList(),
          retreatCost = listOf("Colorless"),
          convertedRetreatCost = StatDto("1", 1),
          nationalPokedexNumbers = listOf(99901),
          flavorText = "It was never printed.",
          regulationMark = "Q",
          native = null,
          translation = null,
        ),
        canonicalIncomplete = false,
        updatedAt = ReceivedAt,
      ),
    )
  }

  @Test
  fun aCardWithoutALanguageIsEnglish() {
    val card = EnglishCard.copy(languageCode = null).map()

    assertThat(card.language).isEqualTo("en")
    assertThat(card.canonicalIncomplete).isFalse()
  }

  @Test
  fun aStatThatIsNotANumberKeepsItsText() {
    fun hp(raw: String?) = EnglishCard.copy(hp = raw).map().pokemon.hp

    assertThat(hp("*")).isEqualTo(StatDto("*", null))
    assertThat(hp("X")).isEqualTo(StatDto("X", null))
    assertThat(hp("")).isNull()
    assertThat(hp(null)).isNull()
  }

  @Test
  fun anAttackCostIsItsLeadingDigits() {
    fun cost(raw: String?) =
      EnglishCard.copy(attacks = listOf(Attack(name = "Fold", convertedEnergyCost = raw))).map()
        .pokemon.attacks.single().convertedEnergyCost

    assertThat(cost("2")).isEqualTo(2)
    assertThat(cost("2+")).isEqualTo(2)
    assertThat(cost("0")).isEqualTo(0)
    assertThat(cost("X")).isNull()
    assertThat(cost(null)).isNull()
  }

  @Test
  fun aMissingNumberIsThePartOfTheIdAfterTheExpansion() {
    fun number(id: String, expansion: String) = EnglishCard
      .copy(id = id, number = null, expansion = ScrydexPokemonCard.Expansion(id = expansion))
      .map().number

    assertThat(number("zz1-7", "zz1")).isEqualTo("7")
    assertThat(number("zz1-Q-20_A", "zz1-Q")).isEqualTo("20_A")
    assertThat(number("elsewhere-9", "zz1")).isEqualTo("elsewhere-9")
  }

  @Test
  fun aNumberThatIsSentIsKept() {
    assertThat(EnglishCard.copy(id = "zz1-21", number = "6").map().number).isEqualTo("6")
  }

  @Test
  fun freeRetreatIsZeroOnlyForAPokemonWithHp() {
    fun retreat(card: ScrydexPokemonCard) = card.map().pokemon.convertedRetreatCost

    assertThat(retreat(EnglishCard)).isEqualTo(StatDto("0", 0))
    assertThat(retreat(EnglishCard.copy(convertedRetreatCost = "0"))).isEqualTo(StatDto("0", 0))
    assertThat(retreat(EnglishCard.copy(retreatCost = listOf("Colorless")))).isNull()
    assertThat(retreat(EnglishCard.copy(hp = null))).isNull()
    assertThat(retreat(EnglishCard.copy(supertype = "Trainer"))).isNull()
  }

  @Test
  fun legalitiesAreByLowerCaseFormatWithTheStatusAsSent() {
    val card = EnglishCard.copy(
      legalities = listOf(
        Legality("Gym Leader Challenge", "Not Legal"),
        Legality("Standard", null),
        Legality(null, "x"),
      ),
    ).map()

    assertThat(card.legalities).isEqualTo(mapOf("gym leader challenge" to "Not Legal"))
  }

  @Test
  fun namesAreTidied() {
    val card = EnglishCard.copy(name = " Ink  &amp;   Paper ", evolvesFrom = listOf("Paper  Grub ")).map()

    assertThat(card.name).isEqualTo("Ink & Paper")
    assertThat(card.nameEn).isEqualTo("Ink & Paper")
    assertThat(card.pokemon.evolvesFrom).containsExactly("Paper Grub")
  }

  @Test
  fun entitiesInTextsAreDecoded() {
    val card = EnglishCard.copy(
      rules = listOf("Pens &amp; paper"),
      flavorText = "&quot;Ink&quot;",
      abilities = listOf(ScrydexPokemonCard.Ability("Ability", "A &amp; B", "C &lt; D")),
      attacks = listOf(Attack(name = "E &amp; F", text = "It&#39;s ink")),
    ).map()

    assertThat(card.rules).containsExactly("Pens & paper")
    assertThat(card.pokemon.flavorText).isEqualTo("\"Ink\"")
    assertThat(card.pokemon.abilities).containsExactly(Pokemon.Ability("Ability", "A & B", "C < D"))
    assertThat(card.pokemon.attacks.single().name).isEqualTo("E & F")
    assertThat(card.pokemon.attacks.single().text).isEqualTo("It's ink")
  }

  @Test
  fun oneOfTwoSpellingsIsUsed() {
    assertThat(EnglishCard.copy(rarity = "Secret Rare").map().rarity).isEqualTo("Rare Secret")
    assertThat(EnglishCard.copy(rarity = "None").map().rarity).isNull()
    assertThat(EnglishCard.copy(subtypes = listOf("Mega", "EX", "ex")).map().pokemon.subtypes)
      .containsExactly("MEGA", "EX", "ex")
  }

  @Test
  fun aBasicEnergyWithoutSubtypesIsBasic() {
    val energy = EnglishCard.copy(supertype = "Energy", subtypes = emptyList(), hp = null)

    val basic = energy.copy(name = "Basic Ink Energy").map()
    assertThat(basic.pokemon.subtypes).containsExactly("Basic")
    assertThat(basic.canonicalIncomplete).isFalse()

    val other = energy.copy(name = "Double Ink Energy").map()
    assertThat(other.pokemon.subtypes).isEmpty()
    assertThat(other.canonicalIncomplete).isTrue()
  }

  @Test
  fun onlyATrainerMayHaveNoSubtypes() {
    assertThat(EnglishCard.copy(subtypes = emptyList()).map().canonicalIncomplete).isTrue()
    assertThat(EnglishCard.copy(supertype = "Trainer", subtypes = emptyList()).map().canonicalIncomplete).isFalse()
  }

  @Test
  fun aSizeThatAnImageLacksIsTheNearestOne() {
    val images =
      listOf(ScrydexImage(medium = "m"), ScrydexImage(type = "back", small = "s", large = "l"), ScrydexImage())

    assertThat(EnglishCard.copy(images = images).map().images)
      .containsExactly(ImageDto("front", "m", "m", "m"), ImageDto("back", "s", "l", "l"))
  }

  @Test
  fun aCardOfWhichOnlyTheIdIsKnown() {
    val card = ScrydexPokemonCard(id = "zz1-8").map()

    assertThat(card.name).isEqualTo("zz1-8")
    assertThat(card.nameEn).isNull()
    assertThat(card.number).isEqualTo("8")
    assertThat(card.expansion).isEqualTo(ExpansionRefDto("zz1", "zz1"))
    assertThat(card.canonicalIncomplete).isTrue()
  }
}
