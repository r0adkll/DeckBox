package app.deckbox.games.pokemon.ui

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.ExpansionSummary
import app.deckbox.core.cards.PokemonNativeText
import app.deckbox.core.cards.PokemonTranslation
import app.deckbox.core.cards.Stat
import app.deckbox.core.cards.TranslatedText
import app.deckbox.core.games.Game

private fun card(name: String, language: String, rules: List<String>, attributes: CardAttributes) = Card(
  key = CardKey.of(Game.Pokemon, language, "x-1"),
  name = name,
  nameEn = name.takeIf { language == "en" },
  number = "1",
  printedNumber = null,
  sortOrder = null,
  rarity = null,
  rarityCode = null,
  artist = null,
  rules = rules,
  images = emptyList(),
  expansion = ExpansionSummary(ExpansionKey.of(Game.Pokemon, language, "x"), "x", nameEn = null, code = null),
  legalities = emptyMap(),
  variants = emptyList(),
  attributes = attributes,
)

private val NoAttributes = CardAttributes.Pokemon(
  supertype = null,
  subtypes = emptyList(),
  types = emptyList(),
  hp = null,
  level = null,
  evolvesFrom = emptyList(),
  ancientTrait = null,
  abilities = emptyList(),
  attacks = emptyList(),
  weaknesses = emptyList(),
  resistances = emptyList(),
  retreatCost = emptyList(),
  convertedRetreatCost = null,
  nationalPokedexNumbers = emptyList(),
  flavorText = null,
  regulationMark = null,
)

internal val EnglishCard = card(
  name = "Testmander ex",
  language = "en",
  rules = listOf("When this card is Knocked Out, your opponent takes 2 Prize cards."),
  attributes = NoAttributes.copy(
    supertype = "Pokémon",
    subtypes = listOf("Stage 2", "ex"),
    types = listOf("Fire", "Colorless"),
    hp = Stat("330", 330),
    abilities = listOf(CardAttributes.Pokemon.Ability("Ability", "Kindle", "Attach a {R} Energy from your deck.")),
    attacks = listOf(
      CardAttributes.Pokemon.Attack(listOf("Fire", "Fire"), 2, "Burning Test", "Discard a {Q} card.", "180+"),
      CardAttributes.Pokemon.Attack(emptyList(), 0, "Rest", text = null, damage = null),
    ),
    weaknesses = listOf(CardAttributes.Pokemon.TypeEffect("Water", "×2")),
    resistances = listOf(CardAttributes.Pokemon.TypeEffect("Grass", "-30")),
    retreatCost = listOf("Colorless", "Colorless"),
    flavorText = "It was written for a test.",
  ),
)

internal val TrainerCard = card(
  name = "Test Ball",
  language = "en",
  rules = listOf("Search your deck for a card.", "You may play any number of Item cards during your turn."),
  attributes = NoAttributes.copy(supertype = "Trainer", subtypes = listOf("Item")),
)

private val JapaneseAttributes = NoAttributes.copy(
  supertype = "Pokémon",
  subtypes = listOf("Basic", null),
  types = listOf(null),
  hp = Stat("180", 180),
  ancientTrait = CardAttributes.Pokemon.Ability(type = null, name = "古代", text = "古代の効果。"),
  abilities = listOf(CardAttributes.Pokemon.Ability("特性", "リスタート", "山札を引く。")),
  attacks = listOf(
    CardAttributes.Pokemon.Attack(listOf("Psychic", null), 2, "ゲノムハック", "{P}エネルギーを選ぶ。", "30"),
    CardAttributes.Pokemon.Attack(listOf("Colorless"), 1, "はたく", text = null, damage = "20"),
  ),
  weaknesses = listOf(CardAttributes.Pokemon.TypeEffect(type = null, value = "×2")),
  retreatCost = listOf("Colorless", null),
  flavorText = "説明文。",
  native = PokemonNativeText(
    subtypes = listOf("たね", "謎"),
    types = listOf("超"),
    weaknessTypes = listOf("悪"),
    // Does not line up with the canonical list, so it is not used
    retreatCost = listOf("無色"),
    attackCosts = listOf(listOf("超", "無色"), listOf("無色")),
  ),
)

private fun japaneseCard(translation: PokemonTranslation?) = card(
  name = "テスト",
  language = "ja",
  rules = listOf("ルール一。", "ルール二。"),
  attributes = JapaneseAttributes.copy(translation = translation),
)

internal val UntranslatedCard = japaneseCard(translation = null)

internal val PartlyTranslatedCard = japaneseCard(
  PokemonTranslation(
    abilities = listOf(TranslatedText(name = "Restart", text = null, type = "Ability")),
    attacks = listOf(TranslatedText(name = null, text = "Choose a {P} Energy."), null),
    rules = listOf(null, "Rule two."),
  ),
)

internal val TranslatedCard = japaneseCard(
  PokemonTranslation(
    abilities = listOf(TranslatedText("Restart", "Draw cards.", "Ability")),
    attacks = listOf(TranslatedText("Genome Hack", "Choose a {P} Energy."), TranslatedText("Slap")),
    rules = listOf("Rule one.", "Rule two."),
    ancientTrait = TranslatedText("Ancient", "An ancient effect."),
    flavorText = "Flavor.",
  ),
)

internal val UnreadableCard = card("Mystery", "en", listOf("A rule."), CardAttributes.Unreadable)
