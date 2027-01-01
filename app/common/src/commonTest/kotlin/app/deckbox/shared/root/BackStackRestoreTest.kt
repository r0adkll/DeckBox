package app.deckbox.shared.root

import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.withCompositionLocal
import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.TextMatch
import app.deckbox.common.screens.BoosterPackBuilderScreen
import app.deckbox.common.screens.BoosterPackPickerScreen
import app.deckbox.common.screens.BrowseScreen
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.expansions.screen.ExpansionDetailScreen
import app.deckbox.expansions.screen.ExpansionsScreen
import app.deckbox.features.boosterpacks.api.screen.BoosterPackScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen
import app.deckbox.features.cards.api.screen.CardDetailPagerScreen.PagedCards
import app.deckbox.features.cards.api.screen.CardDetailScreen
import app.deckbox.features.cards.api.screen.FavoritesScreen
import app.deckbox.features.collection.api.screen.CardCollectionEditorScreen
import app.deckbox.features.decks.api.screen.DeckBuilderScreen
import app.deckbox.features.decks.api.screen.DeckPickerScreen
import app.deckbox.features.decks.api.screen.DeckTextImporterScreen
import app.deckbox.features.decks.api.screen.DecksScreen
import assertk.assertThat
import assertk.assertions.isEqualTo
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.backstack.rememberSaveableBackStack
import com.slack.circuit.foundation.rememberDefaultCircuitSaver
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.test.presenterTestOf
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

/** Saves and restores the back stack with the saver of the entry points, on every platform. */
class BackStackRestoreTest : SavedStateTestCase() {

  @Test
  fun keysOfAGameSurvive() = Game.entries.forEach { game ->
    testRestores(
      DecksScreen(game),
      BoosterPackScreen(game),
      ExpansionsScreen(game),
      BrowseScreen(game),
      BrowseScreen(game, deckId = "deck", board = "main", pickerId = "evolves-from:Mr. Mime"),
      BrowseScreen(game, packId = "pack"),
      DeckPickerScreen(game),
      BoosterPackPickerScreen(game),
      DeckTextImporterScreen(game),
      FavoritesScreen(game),
    )
  }

  @Test
  fun keysOfACardSurvive() = ids.forEach { id ->
    val key = CardKey.of(Game.Pokemon, "ja", id)
    testRestores(
      DecksScreen(Game.Pokemon),
      CardDetailScreen(key, cardName = "Name"),
      CardDetailScreen(key, cardName = "Name", cardImageLarge = "large", deckId = "deck", packId = "pack"),
      CardDetailScreen(key, cardName = "Name", isSwipedTo = true),
      CardCollectionEditorScreen(key),
    )
  }

  @Test
  fun keysOfAnExpansionSurvive() = ids.forEach { id ->
    testRestores(
      ExpansionsScreen(Game.Lorcana),
      ExpansionDetailScreen(ExpansionKey.of(Game.Lorcana, "en", id)),
    )
  }

  @Test
  fun pagersSurvive() = ids.forEach { id ->
    val card = CardDetailScreen(CardKey.of(Game.Pokemon, "en", id), cardName = "Name")
    testRestores(
      DecksScreen(Game.Pokemon),
      CardDetailPagerScreen(PagedCards.AsDeck(card, "deck")),
      CardDetailPagerScreen(PagedCards.AsBoosterPack(card, "pack")),
      CardDetailPagerScreen(PagedCards.AsExpansion(card, ExpansionKey.of(Game.Pokemon, "en", id))),
      CardDetailPagerScreen(PagedCards.AsFavorites(card, Game.Pokemon)),
      CardDetailPagerScreen(PagedCards.AsSearch(card, Game.Pokemon, "ja", CardQuery())),
      CardDetailPagerScreen(PagedCards.AsSearch(card, Game.Pokemon, "ja", query)),
    )
  }

  @Test
  fun buildersKeepTheirId() = testRestores(
    DecksScreen(Game.Pokemon),
    DeckBuilderScreen("a-b_c:d"),
    BoosterPackBuilderScreen("a-b_c:d"),
  )

  /** Restores [screens], root first, in place of [firstBackStack]. */
  private fun testRestores(vararg screens: Screen) = runTest {
    val before = SaveableStateRegistry(restoredValues = null, canBeSaved = { true })
    var saved = emptyMap<String, List<Any?>>()
    present(before) { stack ->
      stack.pop()
      screens.forEach { stack.push(it) }
      saved = before.performSave()
    }

    val after = SaveableStateRegistry(restoredValues = throughProcessDeath(saved), canBeSaved = { true })
    present(after) { stack ->
      assertThat(stack.map { it.screen }.reversed()).isEqualTo(screens.toList())
    }
  }

  private suspend fun present(registry: SaveableStateRegistry, block: (SaveableBackStack) -> Unit) {
    presenterTestOf(
      presentFunction = {
        withCompositionLocal(LocalSaveableStateRegistry provides registry) {
          State(rememberSaveableBackStack(remember { firstBackStack() }, rememberDefaultCircuitSaver()))
        }
      },
    ) {
      block(awaitItem().stack)
      cancelAndIgnoreRemainingEvents()
    }
  }

  private class State(val stack: SaveableBackStack) : CircuitUiState

  private companion object {
    val query = CardQuery(
      text = TextMatch("Mr. \"Mime\" é", TextMatch.Mode.Contains),
      clauses = listOf(
        Clause.AnyOf("types", listOf("Fire", "Water")),
        Clause.Not(Clause.Equals("supertype", "Trainer")),
      ),
    )

    /** Every character that an id may contain and a key could mistake for its own separator. */
    val ids = listOf("sv3-125", "sv10_ja-1", "promo:1", "a-b_c:d", ":", "en:base1-4")
  }
}
