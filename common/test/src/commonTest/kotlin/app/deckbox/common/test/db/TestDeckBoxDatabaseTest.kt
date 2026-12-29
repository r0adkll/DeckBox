package app.deckbox.common.test.db

import app.deckbox.DeckBoxDatabase
import app.deckbox.core.model.SuperType
import app.deckbox.sqldelight.Cards
import app.deckbox.sqldelight.Deck_card_join
import app.deckbox.sqldelight.Decks
import app.deckbox.sqldelight.Expansions
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import kotlin.test.Test
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

class TestDeckBoxDatabaseTest {

  @Test
  fun testDbOpensTheSchema() = testDb { db ->
    assertThat(db.expansionQueries.getAll().executeAsList()).isEmpty()
  }

  @Test
  fun deletingADeckCascadesToItsCardsByDefault() = testDb { db ->
    val deckCard = db.insertDeckWithCard()
    assertThat(db.deckCardJoinQueries.getByDeck(DECK_ID).executeAsList()).containsExactly(deckCard)

    db.deckQueries.delete(DECK_ID)

    assertThat(db.deckCardJoinQueries.getByDeck(DECK_ID).executeAsList()).isEmpty()
  }

  @Test
  fun deletingADeckKeepsItsCardsWithForeignKeysOff() = testDb(foreignKeys = false) { db ->
    val deckCard = db.insertDeckWithCard()

    db.deckQueries.delete(DECK_ID)

    assertThat(db.deckQueries.getAll().executeAsList()).isEmpty()
    assertThat(db.deckCardJoinQueries.getByDeck(DECK_ID).executeAsList()).containsExactly(deckCard)
  }

  private fun DeckBoxDatabase.insertDeckWithCard(): Deck_card_join {
    expansionQueries.insert(expansion)
    cardQueries.insert(card)
    deckQueries.insert(deck)
    return Deck_card_join(deckId = DECK_ID, cardId = card.id, count = 2)
      .also { deckCardJoinQueries.insert(it) }
  }
}

private const val DECK_ID = "deck"

private val timestamp = LocalDateTime(2024, 1, 1, 0, 0)

private val deck = Decks(
  id = DECK_ID,
  name = "Deck",
  description = null,
  tags = null,
  createdAt = timestamp,
  updatedAt = timestamp,
)

private val expansion = Expansions(
  id = "base1",
  name = "Base",
  total = 102,
  printedTotal = 102,
  series = "Base",
  ptcgoCode = null,
  releaseDate = LocalDate(1999, 1, 9),
  updatedAt = timestamp,
  legalitiesUnlimited = null,
  legalitiesStandard = null,
  legalitiesExpanded = null,
  symbol = "",
  logo = "",
)

private val card = Cards(
  id = "base1-4",
  name = "Charizard",
  image_small = "",
  image_large = "",
  supertype = SuperType.POKEMON,
  subtypes = emptyList(),
  level = null,
  hp = null,
  types = null,
  evolvesFrom = null,
  evolvesTo = null,
  rules = null,
  ancientTrait_name = null,
  ancientTrait_text = null,
  ancientTrait_type = null,
  weaknesses = null,
  resistances = null,
  retreatCost = null,
  convertedRetreatCost = null,
  number = "4",
  artist = null,
  rarity = null,
  flavorText = null,
  nationalPokedexNumbers = null,
  legalitiesUnlimited = null,
  legalitiesStandard = null,
  legalitiesExpanded = null,
  expansionId = expansion.id,
)
