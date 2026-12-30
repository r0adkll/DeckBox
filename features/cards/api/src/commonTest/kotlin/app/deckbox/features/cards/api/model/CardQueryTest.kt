package app.deckbox.features.cards.api.model

import app.deckbox.core.model.RangeValue
import app.deckbox.core.model.SearchField
import app.deckbox.core.model.SearchFilter
import app.deckbox.core.model.SuperType
import app.deckbox.core.model.Type
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import kotlin.test.Test

class CardQueryTest {

  // region Search text

  @Test
  fun `text without a filter searches by name`() {
    assertThat(CardQuery(query = "Charizard").q).isEqualTo("name:Charizard")
  }

  @Test
  fun `text containing a space is quoted`() {
    assertThat(CardQuery(query = "Boss's Orders").q).isEqualTo("name:\"Boss's Orders\"")
  }

  @Test
  fun `wildcards in text are passed through`() {
    assertThat(CardQuery(query = "char*").q).isEqualTo("name:char*")
  }

  @Test
  fun `each search field queries its own api field`() {
    val expected = mapOf(
      SearchField.NAME to "name:draw",
      SearchField.TEXT to "flavorText:draw",
      SearchField.ABILITY_NAME to "abilities.name:draw",
      SearchField.ABILITY_TEXT to "abilities.text:draw",
      SearchField.ATTACK_NAME to "attacks.name:draw",
      SearchField.ATTACK_TEXT to "attacks.text:draw",
    )

    val actual = SearchField.values().associateWith { field ->
      CardQuery(query = "draw", filter = SearchFilter(field = field)).q
    }

    assertThat(actual).isEqualTo(expected)
  }

  @Test
  fun `blank text is left out of the query`() {
    val filter = SearchFilter(types = setOf(Type.FIRE))

    assertThat(CardQuery(query = "  ", filter = filter).q).isEqualTo("types:fire")
  }

  // endregion

  // region Option filters

  @Test
  fun `single type`() {
    assertThat(queryFor(SearchFilter(types = setOf(Type.FIRE)))).isEqualTo("types:fire")
  }

  @Test
  fun `multiple types are combined with OR`() {
    assertThat(queryFor(SearchFilter(types = setOf(Type.FIRE, Type.WATER, Type.COLORLESS))))
      .isEqualTo("(types:fire OR types:water OR types:colorless)")
  }

  @Test
  fun `supertypes use their display text in lowercase`() {
    assertThat(queryFor(SearchFilter(superTypes = setOf(SuperType.POKEMON)))).isEqualTo("supertype:pokémon")
    assertThat(queryFor(SearchFilter(superTypes = setOf(SuperType.TRAINER, SuperType.ENERGY))))
      .isEqualTo("(supertype:trainer OR supertype:energy)")
  }

  @Test
  fun `subtypes keep their case and are quoted when they contain a space`() {
    assertThat(queryFor(SearchFilter(subTypes = setOf("VMAX")))).isEqualTo("subtypes:VMAX")
    assertThat(queryFor(SearchFilter(subTypes = setOf("Basic", "Stage 1"))))
      .isEqualTo("(subtypes:Basic OR subtypes:\"Stage 1\")")
  }

  @Test
  fun `rarities keep their case and are quoted when they contain a space`() {
    assertThat(queryFor(SearchFilter(rarity = setOf("Rare Holo VMAX")))).isEqualTo("rarity:\"Rare Holo VMAX\"")
    assertThat(queryFor(SearchFilter(rarity = setOf("Common", "Double Rare"))))
      .isEqualTo("(rarity:Common OR rarity:\"Double Rare\")")
  }

  @Test
  fun `expansions are matched by id`() {
    assertThat(queryFor(SearchFilter(expansions = setOf("sv3")))).isEqualTo("set.id:sv3")
    assertThat(queryFor(SearchFilter(expansions = setOf("sv3", "sv3pt5")))).isEqualTo("(set.id:sv3 OR set.id:sv3pt5)")
  }

  @Test
  fun `weaknesses are matched by type`() {
    assertThat(queryFor(SearchFilter(weaknesses = setOf(Type.GRASS)))).isEqualTo("weaknesses.type:grass")
    assertThat(queryFor(SearchFilter(weaknesses = setOf(Type.GRASS, Type.METAL))))
      .isEqualTo("(weaknesses.type:grass OR weaknesses.type:metal)")
  }

  @Test
  fun `resistances are matched by type`() {
    assertThat(queryFor(SearchFilter(resistances = setOf(Type.FIGHTING)))).isEqualTo("resistances.type:fighting")
    assertThat(queryFor(SearchFilter(resistances = setOf(Type.FIGHTING, Type.PSYCHIC))))
      .isEqualTo("(resistances.type:fighting OR resistances.type:psychic)")
  }

  @Test
  fun `evolves from`() {
    assertThat(queryFor(SearchFilter(evolvesFrom = "Charmeleon"))).isEqualTo("evolvesFrom:Charmeleon")
    assertThat(queryFor(SearchFilter(evolvesFrom = "Mr. Mime"))).isEqualTo("evolvesFrom:\"Mr. Mime\"")
  }

  @Test
  fun `evolves to`() {
    assertThat(queryFor(SearchFilter(evolvesTo = "Charizard"))).isEqualTo("evolvesTo:Charizard")
    assertThat(queryFor(SearchFilter(evolvesTo = "Mr. Rime"))).isEqualTo("evolvesTo:\"Mr. Rime\"")
  }

  // endregion

  // region Range filters

  @Test
  fun `hp range for every modifier`() {
    assertRangeQueries("hp") { SearchFilter(hp = it) }
  }

  @Test
  fun `retreat cost range for every modifier`() {
    assertRangeQueries("convertedRetreatCost") { SearchFilter(retreatCost = it) }
  }

  // The api field is `attacks.convertedEnergyCost`, so this query is well-formed but matches no cards.
  @Test
  fun `attack cost range for every modifier - documents current behaviour of using the singular attack field`() {
    assertRangeQueries("attack.convertedEnergyCost") { SearchFilter(attackCost = it) }
  }

  // The api field is `attacks.damage`.
  @Test
  fun `attack damage range for every modifier - documents current behaviour of using the singular attack field`() {
    assertRangeQueries("attack.damage") { SearchFilter(attackDamage = it) }
  }

  @Test
  fun `range follows the filters before it`() {
    val filter = SearchFilter(
      types = setOf(Type.FIRE),
      hp = RangeValue(200, RangeValue.Modifier.GTE),
      retreatCost = RangeValue(2, RangeValue.Modifier.LT),
    )

    assertThat(CardQuery(query = "Charizard", filter = filter).q)
      .isEqualTo("name:Charizard types:fire hp:[200 TO *] convertedRetreatCost:{* TO 2}")
  }

  @Test
  fun `range of zero with a modifier is kept`() {
    assertThat(queryFor(SearchFilter(hp = RangeValue(0, RangeValue.Modifier.GT)))).isEqualTo("hp:{0 TO *}")
  }

  @Test
  fun `exactly zero is dropped - documents current behaviour that free retreat cannot be searched`() {
    assertThat(queryFor(SearchFilter(retreatCost = RangeValue(0)))).isEqualTo("")
  }

  // endregion

  // region Combinations

  @Test
  fun `every filter together is separated by single spaces in a fixed order`() {
    val filter = SearchFilter(
      field = SearchField.ATTACK_NAME,
      types = setOf(Type.FIRE, Type.DARKNESS),
      superTypes = setOf(SuperType.POKEMON),
      subTypes = setOf("Stage 2", "ex"),
      expansions = setOf("sv3"),
      rarity = setOf("Double Rare"),
      retreatCost = RangeValue(2, RangeValue.Modifier.LTE),
      attackCost = RangeValue(2),
      attackDamage = RangeValue(180, RangeValue.Modifier.GTE),
      hp = RangeValue(300, RangeValue.Modifier.GT),
      evolvesFrom = "Charmeleon",
      evolvesTo = "Mega Charizard",
      weaknesses = setOf(Type.GRASS),
      resistances = setOf(Type.FIGHTING),
    )

    assertThat(CardQuery(query = "Burning Darkness", filter = filter).q).isEqualTo(
      listOf(
        "attacks.name:\"Burning Darkness\"",
        "(subtypes:\"Stage 2\" OR subtypes:ex)",
        "(types:fire OR types:darkness)",
        "supertype:pokémon",
        "rarity:\"Double Rare\"",
        "set.id:sv3",
        "weaknesses.type:grass",
        "resistances.type:fighting",
        "hp:{300 TO *}",
        "convertedRetreatCost:[* TO 2]",
        "attack.convertedEnergyCost:2",
        "attack.damage:[180 TO *]",
        "evolvesFrom:Charmeleon",
        "evolvesTo:\"Mega Charizard\"",
      ).joinToString(" "),
    )
  }

  @Test
  fun `quotes inside a value are not escaped - documents current behaviour`() {
    assertThat(CardQuery(query = "the \"best\" card").q).isEqualTo("name:\"the \"best\" card\"")
  }

  @Test
  fun `blank evolves from produces a field with no value - documents current behaviour`() {
    assertThat(queryFor(SearchFilter(evolvesFrom = ""))).isEqualTo("evolvesFrom:")
  }

  // endregion

  // region Query options

  @Test
  fun `default options have paging only`() {
    assertThat(CardQuery().asQueryOptions()).isEqualTo(mapOf("page" to "1", "pageSize" to "250"))
  }

  @Test
  fun `options carry paging order and query`() {
    val query = CardQuery(query = "Pikachu", orderBy = OrderByReleaseDate, page = 3, pageSize = 50)

    assertThat(query.asQueryOptions()).isEqualTo(
      mapOf(
        "page" to "3",
        "pageSize" to "50",
        "orderBy" to "-set.releaseDate",
        "q" to "name:Pikachu",
      ),
    )
  }

  @Test
  fun `query override is sent as is`() {
    assertThat(CardQuery(queryOverride = "name:\"Charizard\" -id:sv3-125").q)
      .isEqualTo("name:\"Charizard\" -id:sv3-125")
  }

  // `put` returns null for a new key, so the elvis branch meant for "no override" runs as well.
  // The key still uses the override, so it does not describe the query that is sent.
  @Test
  fun `query override loses to text or a filter - documents current behaviour`() {
    val query = CardQuery(
      query = "Pikachu",
      filter = SearchFilter(types = setOf(Type.LIGHTNING)),
      queryOverride = "set.id:sve",
    )

    assertThat(query.q).isEqualTo("name:Pikachu types:lightning")
    assertThat(query.key).isEqualTo("Pikachuset.id:sve")
  }

  @Test
  fun `empty filter sends an empty query - documents current behaviour`() {
    assertThat(CardQuery(filter = SearchFilter()).asQueryOptions())
      .isEqualTo(mapOf("page" to "1", "pageSize" to "250", "q" to ""))
  }

  // endregion

  // region Cache key

  @Test
  fun `key of an empty query is the default key`() {
    assertThat(CardQuery().key).isEqualTo("DEFAULT")
  }

  @Test
  fun `key joins the text order and generated query`() {
    val query = CardQuery(
      query = "Pikachu",
      orderBy = OrderByReleaseDate,
      filter = SearchFilter(hp = RangeValue(60, RangeValue.Modifier.LTE)),
    )

    assertThat(query.key).isEqualTo("Pikachu-set.releaseDatename:Pikachu hp:[* TO 60]")
  }

  @Test
  fun `key uses the query override`() {
    assertThat(CardQuery(queryOverride = "set.id:sve").key).isEqualTo("set.id:sve")
  }

  @Test
  fun `key ignores the page but not the filter`() {
    val query = CardQuery(query = "Pikachu", filter = SearchFilter(types = setOf(Type.LIGHTNING)))

    assertThat(query.copy(page = 2).key).isEqualTo(query.key)
    assertThat(query.copy(filter = SearchFilter(types = setOf(Type.FIRE))).key).isNotEqualTo(query.key)
  }

  // endregion

  // region Builder

  @Test
  fun `buildQuery wraps the built query with paging`() {
    val options = buildQuery(page = 2, pageSize = 100) {
      appendOrList("id", listOf("sv3-125", "sv3-164"))
    }

    // Unlike CardQuery the builder does not trim the trailing separator
    assertThat(options).isEqualTo(
      mapOf("page" to "2", "pageSize" to "100", "q" to "(id:sv3-125 OR id:sv3-164) "),
    )
  }

  @Test
  fun `appendOrList with no options appends nothing`() {
    assertThat(buildString { appendOrList("id", emptyList()) }).isEqualTo("")
  }

  // endregion

  private val CardQuery.q: String? get() = asQueryOptions()["q"]

  private fun queryFor(filter: SearchFilter): String? = CardQuery(filter = filter).q

  private fun assertRangeQueries(field: String, filter: (RangeValue) -> SearchFilter) {
    val actual = RangeValue.Modifier.values().associateWith { queryFor(filter(RangeValue(3, it))) }

    assertThat(actual).isEqualTo(
      mapOf(
        RangeValue.Modifier.LT to "$field:{* TO 3}",
        RangeValue.Modifier.LTE to "$field:[* TO 3]",
        RangeValue.Modifier.GT to "$field:{3 TO *}",
        RangeValue.Modifier.GTE to "$field:[3 TO *]",
        RangeValue.Modifier.NONE to "$field:3",
      ),
    )
  }
}
