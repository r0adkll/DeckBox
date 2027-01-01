package app.deckbox.decks.impl.user

import app.cash.turbine.test
import app.deckbox.core.cards.stack
import app.deckbox.core.games.Game
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import app.deckbox.db.mapping.toCard
import assertk.assertThat
import assertk.assertions.isEqualTo
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.first

/** Design 0004, section 4. */
class UserDeckValueTest : UserDeckTestCase() {

  @Test
  fun everyKindOfPriceIsCountedByCopies() = deckTest { repository, databases ->
    val stale = now
    pass(72.hours)
    val japanese = cardDto("sv3_ja-66", "Charizard ex", "Pokémon", "Basic").copy(language = "ja")
    val unpriced = cardDto("sv3-1", "Oddish", "Pokémon", "Basic")
    databases.saveToCatalog(
      charmander.priced(1.25, at = stale),
      switch.priced(0.5, at = now),
      japanese.priced(1_200.0, at = now, currency = "JPY"),
      unpriced.priced(market = null, at = now),
    )
    val id = repository.import(
      Game.Pokemon,
      "Deck",
      listOf(
        charmander.toCard().stack(4),
        japanese.toCard().stack(2),
        unpriced.toCard().stack(3),
        // Not in the catalog
        fireEnergy.toCard().stack(10),
      ),
    )
    repository.addCards(id, listOf(switch.toCard().stack(2)), board = "sideboard")

    assertThat(repository.observeValue(id).first()).isEqualTo(
      Valuation(
        subtotals = listOf(
          Subtotal(Money(600, "USD"), cards = 6),
          Subtotal(Money(2_400, "JPY"), cards = 2),
        ),
        pricedCards = 8,
        unpricedCards = 3,
        notLoadedCards = 10,
        missingCards = 0,
        stalePrices = 4,
        oldestPriceAt = stale,
      ),
    )
  }

  @Test
  fun withoutTheCatalogEveryCardIsNotLoaded_andTheValueFollowsWhatIsStored() = deckTest { repository, databases ->
    val id = repository.import(Game.Pokemon, "Deck", legalDeck)

    repository.observeValue(id).test {
      assertThat(awaitItem()).isEqualTo(Valuation(emptyList(), 0, 0, notLoadedCards = 60, 0, 0, null))

      databases.saveToCatalog(switch.priced(0.5, at = now))
      assertThat(awaitItem().notLoadedCards).isEqualTo(56)

      databases.catalogCleaner.clear()
      assertThat(awaitItem().notLoadedCards).isEqualTo(60)
      assertThat(cancelAndConsumeRemainingEvents().size).isEqualTo(0)
    }
  }

  @Test
  fun aDraftAndAnUnknownDeckAreWorthNothing() = deckTest { repository, _ ->
    val nothing = Valuation(emptyList(), 0, 0, 0, 0, 0, null)

    assertThat(repository.observeValue(repository.createDraft(Game.Pokemon)).first()).isEqualTo(nothing)
    assertThat(repository.observeValue("unknown").first()).isEqualTo(nothing)
  }
}
