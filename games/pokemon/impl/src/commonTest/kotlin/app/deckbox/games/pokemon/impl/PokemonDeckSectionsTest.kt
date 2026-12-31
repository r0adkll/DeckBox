package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.model.Stacked
import app.deckbox.core.model.stack
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test

class PokemonDeckSectionsTest {

  private val charmander = pokemon("Charmander", "sv3pt5-4").stack(4)
  private val charmeleon = pokemon("Charmeleon", "sv3pt5-5", listOf("Stage 1"), "Charmander").stack(2)
  private val charizard = pokemon("Charizard ex", "sv3-125", listOf("Stage 2", "ex"), "Charmeleon").stack(3)
  private val eevee = pokemon("Eevee", "sm1-5").stack()
  private val vaporeon = pokemon("Vaporeon", "sm1-10", listOf("Stage 1"), "Eevee").stack()
  private val flareon = pokemon("Flareon", "sm1-11", listOf("Stage 1"), "Eevee").stack()

  @Test
  fun `sections are pokemon then trainers then energy then other`() {
    val sections = sections(energy("Basic Fire Energy").stack(6), trainer("Ultra Ball").stack(4), charmander)

    assertThat(sections.map { it.id }).containsExactly("pokemon", "trainer", "energy", "other")
    assertThat(sections.map { it.symbol }).containsExactly("Pokémon", "Trainer", "Energy", null)
    assertThat(sections.map { it.exportName }).containsExactly("Pokemon", "Trainers", "Energy", "Other")
    assertThat(sections.map { it.count }).containsExactly(4, 4, 6, 0)
    assertThat(sections.mapNotNull { it.tip }).isEmpty()
  }

  @Test
  fun `an empty section other than other has a tip that opens its picker`() {
    val sections = sections(charmander)

    assertThat(sections.map { it.tip }).containsExactly(
      null,
      DeckTip(Label(PokemonLabels.TIP_TRAINER), "trainer"),
      DeckTip(Label(PokemonLabels.TIP_ENERGY), "energy"),
      null,
    )
    assertThat(sections().first().tip).isEqualTo(DeckTip(Label(PokemonLabels.TIP_POKEMON), "pokemon"))
  }

  @Test
  fun `every card of a deck is in exactly one section`() {
    val sections = PokemonGameDefinition.sections(MainBoard, CharizardCards)

    assertThat(sections.flatMap { section -> section.items.flatMap { it.cards } })
      .containsExactlyInAnyOrder(*CharizardCards.toTypedArray())
  }

  @Test
  fun `evolution lines come first and each kind is sorted by name`() {
    val abra = pokemon("Abra", "sv3pt5-63").stack()
    val zapdos = pokemon("Zapdos", "sv3pt5-145").stack()

    assertThat(pokemonItems(zapdos, eevee, vaporeon, abra, charmeleon, charmander)).containsExactly(
      group(listOf(charmander), listOf(charmeleon)),
      group(listOf(eevee), listOf(vaporeon)),
      DeckItem.Single(abra),
      DeckItem.Single(zapdos),
    )
  }

  @Test
  fun `trainers and energy are sorted by name`() {
    val ultraBall = trainer("Ultra Ball", "sv1-196").stack()
    val arven = trainer("Arven", "sv1-166").stack()
    val water = energy("Basic Water Energy", "sve-3").stack()
    val fire = energy("Basic Fire Energy", "sve-2").stack()

    val (_, trainers, energy) = sections(ultraBall, water, arven, fire)

    assertThat(trainers.items).containsExactly(DeckItem.Single(arven), DeckItem.Single(ultraBall))
    assertThat(energy.items).containsExactly(DeckItem.Single(fire), DeckItem.Single(water))
  }

  @Test
  fun `a line has its stages in order whatever order the deck is in`() {
    val line = group(listOf(charmander), listOf(charmeleon), listOf(charizard))

    permutations(listOf(charmander, charmeleon, charizard)).forEach { cards ->
      assertThat(pokemonItems(*cards.toTypedArray()), cards.joinToString { it.card.name }).containsExactly(line)
    }
  }

  @Test
  fun `a card whose previous stage is not in the deck stands alone`() {
    assertThat(pokemonItems(charmander, charizard))
      .containsExactly(DeckItem.Single(charizard), DeckItem.Single(charmander))
  }

  @Test
  fun `prints and siblings share a stage`() {
    val otherEevee = pokemon("Eevee", "sm1-6").stack(2)

    assertThat(pokemonItems(vaporeon, eevee, flareon, otherEevee))
      .containsExactly(group(listOf(eevee, otherEevee), listOf(vaporeon, flareon)))
  }

  @Test
  fun `siblings and prints without another stage are not a line`() {
    assertThat(pokemonItems(vaporeon, flareon)).containsExactly(DeckItem.Single(flareon), DeckItem.Single(vaporeon))
  }

  @Test
  fun `siblings stay together when the card they evolve from is not in the deck`() {
    val dark = pokemon("Dark Charmeleon", "base5-32", listOf("Stage 1"), "Charmander").stack()

    assertThat(pokemonItems(dark, charizard, charmeleon))
      .containsExactly(group(listOf(dark, charmeleon), listOf(charizard)))
  }

  @Test
  fun `both branches of a split evolution are in one line`() {
    val wurmple = pokemon("Wurmple", "ex1-1").stack()
    val silcoon = pokemon("Silcoon", "ex1-2", listOf("Stage 1"), "Wurmple").stack()
    val cascoon = pokemon("Cascoon", "ex1-3", listOf("Stage 1"), "Wurmple").stack()
    val beautifly = pokemon("Beautifly", "ex1-4", listOf("Stage 2"), "Silcoon").stack()
    val dustox = pokemon("Dustox", "ex1-5", listOf("Stage 2"), "Cascoon").stack()

    assertThat(pokemonItems(dustox, beautifly, cascoon, silcoon, wurmple))
      .containsExactly(group(listOf(wurmple), listOf(cascoon, silcoon), listOf(dustox, beautifly)))
  }

  @Test
  fun `a japanese card is grouped and sorted by its english name`() {
    val hitokage = japanesePokemon("ヒトカゲ", nameEn = "Charmander").stack()
    val lizardo = card(
      name = "リザード",
      id = "sv1_ja-2",
      supertype = "Pokémon",
      subtypes = listOf("Stage 1"),
      evolvesFrom = listOf("Charmander"),
      nameEn = "Charmeleon",
      language = "ja",
    ).stack()

    assertThat(pokemonItems(eevee, vaporeon, charizard, lizardo, hitokage, charmander)).containsExactly(
      group(listOf(hitokage, charmander), listOf(lizardo), listOf(charizard)),
      group(listOf(eevee), listOf(vaporeon)),
    )
  }

  @Test
  fun `an unknown evolves from stands alone`() {
    val unknown = card("リザード", "sv1_ja-2", "Pokémon", listOf("Stage 1"), listOf(null), "Charmeleon", "ja").stack()

    assertThat(pokemonItems(charmander, unknown))
      .containsExactly(DeckItem.Single(charmander), DeckItem.Single(unknown))
  }

  @Test
  fun `a pokemon that evolves from a trainer is in one line with it`() {
    val fossil = trainer("Mysterious Fossil", "base3-62").stack(2)
    val omanyte = pokemon("Omanyte", "base3-52", listOf("Stage 1"), "Mysterious Fossil").stack(3)

    val (pokemon, trainers) = sections(omanyte, fossil)

    assertThat(pokemon.items).containsExactly(group(listOf(fossil), listOf(omanyte)))
    assertThat(trainers.items).isEmpty()
    assertThat(counts(fossil, omanyte)).containsExactly(3, 2, 0)
  }

  @Test
  fun `names that evolve from each other still form a line`() {
    val first = pokemon("First", "x-1", evolvesFrom = "Second").stack()
    val second = pokemon("Second", "x-2", evolvesFrom = "First").stack()
    val self = pokemon("Self", "x-3", evolvesFrom = "Self").stack()

    assertThat(pokemonItems(first, second, self))
      .containsExactly(group(listOf(second), listOf(first)), DeckItem.Single(self))
  }

  @Test
  fun `a deck of incomplete cards has the same sections and counters`() {
    val incomplete = CharizardCards.map { it.copy(card = it.card.incomplete()) }

    fun List<DeckSection>.keys() = map { section -> section.items.map { item -> item.cards.map { it.card.key } } }
    assertThat(PokemonGameDefinition.sections(MainBoard, incomplete).keys())
      .isEqualTo(PokemonGameDefinition.sections(MainBoard, CharizardCards).keys())
    assertThat(counts(*incomplete.toTypedArray())).containsExactly(16, 38, 6)
  }

  @Test
  fun `cards with an unknown supertype are in the other section and counter`() {
    val unreadable = trainer("Arven").unreadable().stack(2)
    val unknown = card("ミュウ", "sv1_ja-3", supertype = null, subtypes = emptyList(), nameEn = null).stack()

    val sections = sections(unknown, unreadable)

    assertThat(sections.last().items).containsExactly(DeckItem.Single(unreadable), DeckItem.Single(unknown))
    assertThat(sections.dropLast(1).flatMap { it.items }).isEmpty()
    assertThat(PokemonGameDefinition.counters(deckOf(charmander, unknown, unreadable))).containsExactly(
      DeckCounter(Label(PokemonLabels.COUNTER_POKEMON), "Pokémon", 4),
      DeckCounter(Label(PokemonLabels.COUNTER_TRAINER), "Trainer", 0),
      DeckCounter(Label(PokemonLabels.COUNTER_ENERGY), "Energy", 0),
      DeckCounter(Label(PokemonLabels.COUNTER_OTHER), null, 3),
    )
  }

  @Test
  fun `a card with an unknown supertype stays in its evolution line`() {
    val unknown = card("Charmeleon", "x-2", supertype = null, listOf("Stage 1"), listOf("Charmander")).stack()

    val sections = sections(unknown, charmander)

    assertThat(sections.first().items).containsExactly(group(listOf(charmander), listOf(unknown)))
    assertThat(sections.last().items).isEmpty()
    assertThat(counts(unknown, charmander)).containsExactly(4, 0, 0, 1)
  }

  @Test
  fun `counters are the copies of each supertype`() {
    assertThat(PokemonGameDefinition.counters(deckOf(CharizardCards))).containsExactly(
      DeckCounter(Label(PokemonLabels.COUNTER_POKEMON), "Pokémon", 16),
      DeckCounter(Label(PokemonLabels.COUNTER_TRAINER), "Trainer", 38),
      DeckCounter(Label(PokemonLabels.COUNTER_ENERGY), "Energy", 6),
    )
  }

  private fun sections(vararg cards: Stacked<Card>) = PokemonGameDefinition.sections(MainBoard, cards.toList())

  private fun pokemonItems(vararg cards: Stacked<Card>) = sections(*cards).first().items

  private fun counts(vararg cards: Stacked<Card>) = PokemonGameDefinition.counters(deckOf(*cards)).map { it.count }

  private fun group(vararg stages: List<Stacked<Card>>) = DeckItem.Group(stages.toList())

  private fun <T> permutations(items: List<T>): List<List<T>> {
    if (items.size < 2) return listOf(items)
    return items.flatMap { first -> permutations(items - first).map { listOf(first) + it } }
  }
}
