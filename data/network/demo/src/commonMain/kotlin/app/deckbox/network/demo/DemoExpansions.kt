package app.deckbox.network.demo

import app.deckbox.backend.contract.CardAttributesDto.Pokemon
import kotlinx.datetime.LocalDate

// DEMO DATA. Real card names (but for one), with stats, numbers and texts that are only roughly right and prices that are made up.
// Nothing here was taken from Scrydex.

/** Everything the demo catalog has. */
internal val DemoExpansions: List<DemoExpansion> by lazy {
  listOf(ObsidianFlames, ScarletVioletEnergies, BaseSet, RulerOfTheBlackFlame)
}

private val Modern = mapOf("standard" to "legal", "expanded" to "legal", "unlimited" to "legal")
private val UnlimitedOnly = mapOf("standard" to "not_legal", "expanded" to "not_legal", "unlimited" to "legal")

private val ExRule = "Pokémon ex rule: When your Pokémon ex is Knocked Out, your opponent takes 2 Prize cards."
private val HoloOnly = listOf("holofoil")

private val ObsidianFlames
  get() = demoExpansion(
    id = "sv3",
    name = "Obsidian Flames",
    code = "OBF",
    series = "Scarlet & Violet",
    releaseDate = LocalDate(2023, 8, 11),
    printedTotal = 197,
    legalities = Modern,
    cards = listOf(
      modern(1, "Oddish", "G", 50, "Common", 0.05, attack("Ram", "G", "10"), weakness = "R"),
      modern(2, "Gloom", "G", 80, "Common", 0.06, attack("Drool", "GC", "30"), from = "Oddish", weakness = "R"),
      modern(
        3, "Vileplume", "G", 140, "Rare", 0.12, attack("Solar Beam", "GGC", "120"),
        from = "Gloom", stage = "Stage 2", weakness = "R", retreat = 2,
      ),
      modern(26, "Charmander", "R", 70, "Common", 0.15, attack("Heat Tackle", "R", "30"), weakness = "W"),
      modern(
        27, "Charmeleon", "R", 90, "Common", 0.12, attack("Combustion", "RR", "50"),
        from = "Charmander", weakness = "W", retreat = 2,
      ),
      modern(
        42, "Eiscue ex", "W", 210, "Double Rare", 0.95, attack("Hammer-in", "WWC", "160"),
        weakness = "M", retreat = 2, isEx = true,
      ),
      modern(
        66, "Tyranitar ex", "L", 340, "Double Rare", 1.6, attack("Lightning Rampage", "LC", "150+"),
        from = "Pupitar", stage = "Stage 2", weakness = "F", retreat = 3, isEx = true, subtypes = listOf("Tera"),
      ),
      modern(80, "Cleffa", "P", 30, "Rare", 0.35, attack("Grasping Draw", "", text = "Draw cards."), retreat = 0),
      modern(105, "Larvitar", "F", 70, "Common", 0.05, attack("Corkscrew Punch", "FC", "20"), weakness = "G"),
      modern(
        106, "Pupitar", "F", 90, "Common", 0.05, attack("Rock Throw", "FC", "40"),
        from = "Larvitar", weakness = "G", retreat = 3,
      ),
      // Made up, for a card with two types
      modern(110, "Greavard and Houndstone", "PD", 130, "Rare", 0.2, attack("Night Parade", "PDC", "110"), retreat = 2),
      modern(
        125, "Charizard ex", "D", 330, "Double Rare", 5.4, attack("Burning Darkness", "RR", "180+"),
        from = "Charmeleon", stage = "Stage 2", weakness = "G", retreat = 2, isEx = true, subtypes = listOf("Tera"),
        ability = ability("Infernal Reign", "When you evolve into this Pokémon, attach up to 3 Basic Fire Energy."),
      ),
      modern(
        156, "Revavroom ex", "M", 280, "Double Rare", 0.9, attack("Accelerator Turbo", "MCC", "170"),
        from = "Varoom", weakness = "R", resistance = "G", retreat = 2, isEx = true,
      ),
      modern(
        162, "Pidgey", "C", 60, "Common", 0.08, attack("Gust", "CC", "20"), weakness = "L", resistance = "F",
      ),
      modern(
        163, "Pidgeotto", "C", 80, "Common", 0.08, attack("Flap", "C", "20"),
        from = "Pidgey", weakness = "L", resistance = "F", retreat = 0,
      ),
      modern(
        164, "Pidgeot ex", "C", 280, "Double Rare", 6.8, attack("Blustery Wind", "CC", "120"),
        from = "Pidgeotto", stage = "Stage 2", weakness = "L", resistance = "F", retreat = 0, isEx = true,
        ability = ability("Quick Search", "Once during your turn, search your deck for a card."),
      ),
      trainer(186, "Arven", "Supporter", "Search your deck for an Item card and a Tool card.", "Uncommon", 0.3),
      trainer(188, "Geeta", "Supporter", "Attach up to 2 Basic Energy to 1 of your Pokémon.", "Uncommon", 0.1),
      trainer(189, "Letter of Encouragement", "Item", "Search your deck for 3 Basic Energy.", "Uncommon", 0.1),
      trainer(195, "Poppy", "Supporter", "Move up to 2 Energy between your Pokémon.", "Uncommon", 0.1),
      trainer(196, "Town Store", "Stadium", "Each player may search for a Tool card.", "Uncommon", 0.25),
      trainer(197, "Vengeful Punch", "Pokémon Tool", "Put 4 damage counters on the attacker.", "Uncommon", 0.1),
      // The same card again, with other art
      modern(
        223, "Charizard ex", "D", 330, "Special Illustration Rare", 98.0, attack("Burning Darkness", "RR", "180+"),
        from = "Charmeleon", stage = "Stage 2", weakness = "G", retreat = 2, isEx = true, subtypes = listOf("Tera"),
        ability = ability("Infernal Reign", "When you evolve into this Pokémon, attach up to 3 Basic Fire Energy."),
      ),
      modern(
        225, "Pidgeot ex", "C", 280, "Special Illustration Rare", 41.5, attack("Blustery Wind", "CC", "120"),
        from = "Pidgeotto", stage = "Stage 2", weakness = "L", resistance = "F", retreat = 0, isEx = true,
        ability = ability("Quick Search", "Once during your turn, search your deck for a card."),
      ),
    ),
  )

/** Basic Energy. The deck tips look for `sve-1` to `sve-8`, in this order of types. Later numbers have other art. */
private val ScarletVioletEnergies
  get() = demoExpansion(
    id = "sve",
    name = "Scarlet & Violet Energies",
    code = "SVE",
    series = "Scarlet & Violet",
    releaseDate = LocalDate(2023, 3, 31),
    printedTotal = 24,
    legalities = Modern,
    cards = List(24) { index ->
      val (type, letter) = BasicEnergies[index % BasicEnergies.size]
      trainer(
        number = index + 1,
        name = "Basic $type Energy",
        subtype = "Basic",
        text = "",
        rarity = null,
        // The last print is for sale nowhere: its prices were fetched and there are none
        price = if (index == 23) null else 0.1 + index / BasicEnergies.size,
        supertype = "Energy",
        types = letter,
        variants = if (index < BasicEnergies.size) listOf("normal", "reverseHolofoil") else HoloOnly,
      )
    },
  )

private val BasicEnergies = listOf(
  "Grass" to "G",
  "Fire" to "R",
  "Water" to "W",
  "Lightning" to "L",
  "Psychic" to "P",
  "Fighting" to "F",
  "Darkness" to "D",
  "Metal" to "M",
)

private val BaseHolo = listOf("unlimitedHolofoil", "firstEditionHolofoil")
private val BasePlain = listOf("unlimited", "firstEdition")

private val BaseSet
  get() = demoExpansion(
    id = "base1",
    name = "Base",
    code = "BS",
    series = "Base",
    releaseDate = LocalDate(1999, 1, 9),
    printedTotal = 102,
    legalities = UnlimitedOnly,
    cards = listOf(
      base(
        1, "Alakazam", "P", 80, 48.0, attack("Confuse Ray", "PPP", "30"), from = "Kadabra", stage = "Stage 2",
        weakness = "P", retreat = 3, ability = ability("Damage Swap", "Move damage counters between your Pokémon."),
      ),
      base(
        2, "Blastoise", "W", 100, 140.0, attack("Hydro Pump", "WWW", "40+"), from = "Wartortle", stage = "Stage 2",
        weakness = "L", retreat = 3, ability = ability("Rain Dance", "Attach as many Water Energy as you like."),
      ),
      base(
        4, "Charizard", "R", 120, 410.0, attack("Fire Spin", "RRRR", "100"), from = "Charmeleon", stage = "Stage 2",
        weakness = "W", resistance = "F", retreat = 3, ability = ability("Energy Burn", "All Energy is Fire Energy."),
      ),
      base(
        6, "Gyarados", "W", 100, 38.0, attack("Dragon Rage", "WWW", "50"), attack("Bubblebeam", "WWWW", "40"),
        from = "Magikarp", weakness = "G", resistance = "F", retreat = 3,
      ),
      base(
        10, "Mewtwo", "P", 60, 42.0, attack("Psychic", "PC", "10+"), attack("Barrier", "PP", text = "Prevent damage."),
        weakness = "P", retreat = 3,
      ),
      base(
        15, "Venusaur", "G", 100, 95.0, attack("Solarbeam", "GGGG", "60"), from = "Ivysaur", stage = "Stage 2",
        weakness = "R", retreat = 2, ability = ability("Energy Trans", "Move Grass Energy between your Pokémon."),
      ),
      base(
        16, "Zapdos", "L", 90, 36.0, attack("Thunder", "LLLC", "60"), attack("Thunderbolt", "LLLL", "100"),
        resistance = "F", retreat = 3,
      ),
      base(
        24, "Charmeleon", "R", 80, 4.2, attack("Slash", "CCC", "30"), attack("Flamethrower", "RRC", "50"),
        rarity = "Uncommon", from = "Charmander", weakness = "W",
      ),
      base(
        30, "Ivysaur", "G", 60, 2.6, attack("Vine Whip", "GCC", "30"), attack("Poisonpowder", "GGG", "20"),
        rarity = "Uncommon", from = "Bulbasaur", weakness = "R",
      ),
      base(
        32, "Kadabra", "P", 60, 1.4,
        attack("Recover", "PP", text = "Remove all damage counters."), attack("Super Psy", "PPC", "50"),
        rarity = "Uncommon", from = "Abra", weakness = "P", retreat = 3,
      ),
      base(
        35, "Magikarp", "W", 30, 1.1, attack("Tackle", "C", "10"), attack("Flail", "W", "10×"),
        rarity = "Uncommon", weakness = "L",
      ),
      base(
        42, "Wartortle", "W", 70, 3.1, attack("Withdraw", "WC", text = "Flip a coin."), attack("Bite", "WCC", "40"),
        rarity = "Uncommon", from = "Squirtle", weakness = "L",
      ),
      base(43, "Abra", "P", 30, 0.8, attack("Psyshock", "P", "10"), rarity = "Common", weakness = "P", retreat = 0),
      base(44, "Bulbasaur", "G", 40, 3.8, attack("Leech Seed", "GG", "20"), rarity = "Common", weakness = "R"),
      base(
        46, "Charmander", "R", 50, 5.2, attack("Scratch", "C", "10"), attack("Ember", "RC", "30"),
        rarity = "Common", weakness = "W",
      ),
      base(
        58, "Pikachu", "L", 40, 6.5, attack("Gnaw", "C", "10"), attack("Thunder Jolt", "LC", "30"),
        rarity = "Common", weakness = "F",
      ),
      base(
        63, "Squirtle", "W", 40, 4.4, attack("Bubble", "W", "10"), attack("Withdraw", "WC", text = "Flip a coin."),
        rarity = "Common", weakness = "L",
      ),
      baseTrainer(71, "Computer Search", "Item", "Discard 2 cards to search your deck for a card.", "Rare", 9.5),
      baseTrainer(81, "Energy Retrieval", "Item", "Trade a card for 2 basic Energy cards.", "Uncommon", 0.6),
      baseTrainer(88, "Professor Oak", "Supporter", "Discard your hand, then draw 7 cards.", "Uncommon", 1.2),
      baseTrainer(91, "Bill", "Supporter", "Draw 2 cards.", "Common", 0.4),
      baseTrainer(94, "Potion", "Item", "Remove 2 damage counters.", "Common", 0.5),
      baseTrainer(95, "Switch", "Item", "Switch your Active Pokémon.", "Common", 0.5),
      baseTrainer(96, "Double Colorless Energy", "Special", "Provides 2 Energy.", "Uncommon", 1.9, "Energy", "C"),
      baseTrainer(98, "Fire Energy", "Basic", "", null, 0.3, "Energy", "R"),
      baseTrainer(99, "Grass Energy", "Basic", "", null, 0.3, "Energy", "G"),
      baseTrainer(102, "Water Energy", "Basic", "", null, 0.3, "Energy", "W"),
    ),
  )

private val RulerOfTheBlackFlame
  get() = demoExpansion(
    id = "sv3_ja",
    name = "黒炎の支配者",
    nameEn = "Ruler of the Black Flame",
    code = "SV3",
    series = "Scarlet & Violet",
    language = "ja",
    releaseDate = LocalDate(2023, 7, 28),
    printedTotal = 108,
    legalities = emptyMap(),
    cards = listOf(
      japanese(11, "ヒトカゲ", "Charmander", "R", 70, "Common", 50.0, attack("ヒートタックル", "R", "30"), weakness = "W"),
      japanese(
        12, "リザード", "Charmeleon", "R", 90, "Common", 40.0, attack("ねんしょう", "RR", "50"),
        from = "Charmander", weakness = "W", retreat = 2,
      ),
      japanese(20, "ミニーブ", "Smoliv", "G", 60, "Common", 30.0, attack("たいあたり", "GC", "20"), weakness = "R"),
      japanese(
        24, "コオリッポex", "Eiscue ex", "W", 210, "Double Rare", 120.0, attack("たたきこむ", "WWC", "160"),
        weakness = "M", retreat = 2, isEx = true,
      ),
      japanese(
        31, "ピカチュウ", "Pikachu", "L", 60, "Common", 80.0, attack("かみつく", "LC", "20"), weakness = "F",
        dollarPrice = 0.65,
      ),
      japanese(
        34, "バンギラスex", "Tyranitar ex", "L", 340, "Double Rare", 180.0, attack("いかずちあばれ", "LC", "150+"),
        from = "Pupitar", stage = "Stage 2", weakness = "F", retreat = 3, isEx = true, subtypes = listOf("Tera"),
      ),
      japanese(
        44, "ピィ", "Cleffa", "P", 30, "Rare", 150.0, attack("にぎにぎドロー", "", text = "山札を引く。"), retreat = 0,
      ),
      japanese(52, "ヨーギラス", "Larvitar", "F", 70, "Common", 30.0, attack("スクリューパンチ", "FC", "20"), weakness = "G"),
      japanese(
        53, "サナギラス", "Pupitar", "F", 90, "Common", 30.0, attack("いわなげ", "FC", "40"),
        from = "Larvitar", weakness = "G", retreat = 3,
      ),
      // The English name is not known, so a deck with this card cannot be checked in full
      japanese(60, "ボチとハカドッグ", null, "PD", 130, "Rare", 60.0, attack("たいあたり", "PDC", "110"), retreat = 2),
      japanese(
        66, "リザードンex", "Charizard ex", "D", 330, "Double Rare", 900.0, attack("バーニングダーク", "RR", "180+"),
        from = "Charmeleon", stage = "Stage 2", weakness = "G", retreat = 2, isEx = true, subtypes = listOf("Tera"),
        ability = ability("れんごくしはい", "進化したとき、基本炎エネルギーを3枚までつける。"), dollarPrice = 7.4,
      ),
      japanese(
        80, "ブロロロームex", "Revavroom ex", "M", 280, "Double Rare", 110.0, attack("アクセルターボ", "MCC", "170"),
        from = "Varoom", weakness = "R", resistance = "G", retreat = 2, isEx = true,
      ),
      japanese(
        87, "ポッポ", "Pidgey", "C", 60, "Common", 60.0, attack("かぜおこし", "CC", "20"), weakness = "L", resistance = "F",
      ),
      japanese(
        88, "ピジョン", "Pidgeotto", "C", 80, "Common", 60.0, attack("はばたく", "C", "20"),
        from = "Pidgey", weakness = "L", resistance = "F", retreat = 0,
      ),
      japanese(
        89, "ピジョットex", "Pidgeot ex", "C", 280, "Double Rare", 1_200.0, attack("ふきすさぶ", "CC", "120"),
        from = "Pidgeotto", stage = "Stage 2", weakness = "L", resistance = "F", retreat = 0, isEx = true,
        ability = ability("マッハサーチ", "自分の番に1回、山札からカードを1枚選ぶ。"), dollarPrice = 5.25,
      ),
      japaneseTrainer(98, "はげましレター", "Letter of Encouragement", "Item", "基本エネルギーを3枚選ぶ。"),
      japaneseTrainer(101, "リベンジパンチ", "Vengeful Punch", "Pokémon Tool", "相手にダメカンを4個のせる。"),
      japaneseTrainer(104, "オモダカ", "Geeta", "Supporter", "基本エネルギーを2枚までつける。"),
      japaneseTrainer(106, "ペパー", "Arven", "Supporter", "グッズとどうぐを1枚ずつ選ぶ。"),
      japaneseTrainer(107, "ポピー", "Poppy", "Supporter", "エネルギーを2個まで付け替える。"),
      japaneseTrainer(108, "タウンデパート", "Town Store", "Stadium", "どうぐを1枚選ぶ。"),
    ),
  )

private fun modern(
  number: Int,
  name: String,
  types: String,
  hp: Int,
  rarity: String,
  price: Double?,
  attack: Pokemon.Attack,
  from: String? = null,
  stage: String = if (from == null) "Basic" else "Stage 1",
  weakness: String = "",
  resistance: String = "",
  retreat: Int = 1,
  ability: Pokemon.Ability? = null,
  isEx: Boolean = false,
  subtypes: List<String> = emptyList(),
  nameEn: String? = name,
) = pokemon(
  number = number,
  name = name,
  nameEn = nameEn,
  types = types,
  hp = hp,
  rarity = rarity,
  price = price,
  attacks = listOf(attack),
  stage = stage,
  from = from,
  weakness = weakness,
  resistance = resistance,
  retreat = retreat,
  ability = ability,
  subtypes = subtypes + listOf("ex").filter { isEx },
  variants = if (isEx) HoloOnly else listOf("normal", "reverseHolofoil"),
  regulationMark = "G",
  rules = listOf(ExRule).filter { isEx },
)

private fun base(
  number: Int,
  name: String,
  types: String,
  hp: Int,
  price: Double,
  vararg attacks: Pokemon.Attack,
  rarity: String = "Rare Holo",
  from: String? = null,
  stage: String = if (from == null) "Basic" else "Stage 1",
  weakness: String = "",
  resistance: String = "",
  retreat: Int = 1,
  ability: Pokemon.Ability? = null,
) = pokemon(
  number = number,
  name = name,
  types = types,
  hp = hp,
  rarity = rarity,
  price = price,
  attacks = attacks.toList(),
  stage = stage,
  from = from,
  weakness = weakness,
  resistance = resistance,
  retreat = retreat,
  ability = ability,
  variants = if (rarity == "Rare Holo") BaseHolo else BasePlain,
)

private fun baseTrainer(
  number: Int,
  name: String,
  subtype: String,
  text: String,
  rarity: String?,
  price: Double,
  supertype: String = "Trainer",
  types: String = "",
) = trainer(number, name, subtype, text, rarity, price, supertype = supertype, types = types, variants = BasePlain)

private fun japanese(
  number: Int,
  name: String,
  nameEn: String?,
  types: String,
  hp: Int,
  rarity: String,
  price: Double,
  attack: Pokemon.Attack,
  from: String? = null,
  stage: String = if (from == null) "Basic" else "Stage 1",
  weakness: String = "",
  resistance: String = "",
  retreat: Int = 1,
  ability: Pokemon.Ability? = null,
  isEx: Boolean = false,
  subtypes: List<String> = emptyList(),
  dollarPrice: Double? = null,
) = modern(
  number, name, types, hp, rarity, price, attack, from, stage, weakness, resistance, retreat, ability, isEx, subtypes,
  nameEn,
).copy(rules = listOf("ポケモンexがきぜつしたとき、相手はサイドを2枚とる。").filter { isEx }, dollarPrice = dollarPrice)

private fun japaneseTrainer(number: Int, name: String, nameEn: String, subtype: String, text: String) =
  trainer(number, name, subtype, text, rarity = "Uncommon", price = 50.0, nameEn = nameEn)
