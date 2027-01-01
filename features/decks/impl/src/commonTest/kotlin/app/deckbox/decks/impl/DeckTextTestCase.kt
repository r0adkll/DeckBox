package app.deckbox.decks.impl

import app.deckbox.common.test.db.TestDatabases
import app.deckbox.common.test.db.testDatabases
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.decks.Deck
import app.deckbox.core.games.Game
import app.deckbox.decks.impl.export.ExportSections
import app.deckbox.decks.impl.export.TextConverter
import app.deckbox.decks.impl.import.DefaultDeckTextParser
import app.deckbox.decks.impl.user.DatabaseUserDeckRepository
import app.deckbox.decks.impl.user.DeckChecks
import app.deckbox.expansions.catalog.StoreCatalogExpansionRepository
import app.deckbox.features.cards.impl.catalog.StoreCatalogCardRepository
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.games.api.GameDefinitions
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import app.deckbox.network.demo.DemoCatalogApi
import app.deckbox.network.test.FakeCatalogApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope

/** Deck text over the real repositories and both real databases, with the demo catalog behind a recording API. */
abstract class DeckTextTestCase {

  protected val time = FakeFatherTime()
  private val demo = DemoCatalogApi(time)
  protected val api = FakeCatalogApi().apply {
    onGetExpansions = { demo.getExpansions(it.game, it.language) }
    onGetCards = { demo.getCards(it.game, it.language, it.ids) }
  }

  protected fun deckTextTest(
    mode: CatalogMode = CatalogMode.Backend,
    block: suspend TestScope.(DeckText) -> Unit,
  ) = testDatabases { databases -> block(DeckText(this, databases, mode)) }

  protected inner class DeckText(
    private val scope: TestScope,
    private val databases: TestDatabases,
    private val mode: CatalogMode,
  ) {
    private val games = GameDefinitions(mapOf(Game.Pokemon to PokemonGameDefinition))
    private val cards = StoreCatalogCardRepository(api, databases.catalog, mode, time, scope.backgroundScope)
    private val expansions = StoreCatalogExpansionRepository(api, databases.catalog, mode, time, scope.backgroundScope)

    val decks = DatabaseUserDeckRepository(databases.userReader, databases.userWriter, cards, DeckChecks(games), time)
    val sections = ExportSections(decks, games)

    /** As for a screen that was just opened. */
    fun newParser() = DefaultDeckTextParser(cards, expansions, mode, time, databases.dispatchers)

    private val parser = newParser()

    suspend fun parse(text: String): DeckSpec = parser.parse(Game.Pokemon, text)

    suspend fun lookUp(text: String): DeckSpec = parser.lookUp(Game.Pokemon, text)

    suspend fun clearCatalog() = databases.catalogCleaner.clear()

    /** A new deck of cards of the demo catalog, in this order. */
    suspend fun deckOf(vararg cards: Pair<String, Int>, name: String = "Deck"): Deck {
      val keys = cards.map { (id, _) -> keyOf(id) }
      this.cards.refresh(keys, withPrices = false).getOrThrow()
      val stored = this.cards.observeCards(keys).first().associate { it.card.key to it.card }
      return deckOf(cards.map { (id, count) -> stored.getValue(keyOf(id)) to count }, name)
    }

    suspend fun deckOf(cards: List<Pair<Card, Int>>, name: String = "Deck"): Deck {
      val id = decks.import(Game.Pokemon, name, cards.map { (card, count) -> card.stack(count) })
      return checkNotNull(decks.observeDeck(id).first())
    }

    suspend fun export(deck: Deck): String = TextConverter(sections).convert(deck)

    /** What is in the deck, whatever the order. */
    suspend fun countsOf(deckId: String): Map<CardKey, Int> =
      decks.observeContents(deckId).first()!!.cards.getValue("main").associate { it.card.key to it.count }
  }

  protected fun keyOf(id: String): CardKey =
    CardKey.of(Game.Pokemon, if (id.substringBefore('-').endsWith("_ja")) "ja" else "en", id)
}
