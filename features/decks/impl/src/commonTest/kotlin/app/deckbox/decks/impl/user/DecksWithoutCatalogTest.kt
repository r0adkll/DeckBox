package app.deckbox.decks.impl.user

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema
import app.deckbox.core.games.Game
import app.deckbox.db.mapping.toCard
import app.deckbox.games.api.Validation
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.SearchFilter
import app.deckbox.ui.filter.sheet.matches
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlinx.coroutines.flow.first

/** The test that design 0001 requires (sections 5.2 and "Rollout"): nothing done to the catalog can reach a deck. */
class DecksWithoutCatalogTest : UserDeckTestCase() {

  @Test
  fun afterTheCatalogIsDeletedEveryDeckIsReadableValidAndFilterableWithoutACall() = deckTest { before, databases ->
    databases.saveToCatalog(charmander, switch, fireEnergy)
    val keys = legalDeck.map { it.card.key }
    val cards = databases.catalog.observeCards(keys).first().mapNotNull { it.toCard() }
    val stacks = legalDeck.zip(cards) { stack, card -> stack.copy(card = card) }
    val ids = (1..3).map { before.import(Game.Pokemon, "Deck $it", stacks) }

    databases.catalogCleaner.clear()
    assertThat(databases.catalog.observeCards(keys).first()).isEmpty()

    // As after a restart, so that nothing comes from memory
    val repository = repository(databases)
    assertThat(repository.observeDecks().first().map { it.cardCount }).containsExactly(60, 60, 60)
    ids.forEach { id ->
      val contents = checkNotNull(repository.observeContents(id).first())
      assertThat(contents.cards).isEqualTo(mapOf("main" to stacks))
      assertThat(repository.observeValidation(id).first()).isEqualTo(Validation.Valid)

      val fire = SearchFilter().select(PokemonFieldIds.TYPES, FieldSelection.Values(setOf("Fire")))
      val shown = contents.cards.getValue("main").filter { fire.matches(it.card, PokemonSearchSchema) }
      assertThat(shown.map { it.card.name }).containsExactly("Charmander")
    }
  }
}
