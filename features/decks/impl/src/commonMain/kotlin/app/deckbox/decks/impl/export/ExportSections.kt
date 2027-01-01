package app.deckbox.decks.impl.export

import app.deckbox.core.decks.Deck
import app.deckbox.core.decks.DeckContents
import app.deckbox.features.decks.api.user.UserDeckRepository
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.GameDefinitions
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first

/** The sections of a deck that an export has, in order. It reads what is stored and makes no request. */
@Inject
class ExportSections(
  private val deckRepository: UserDeckRepository,
  private val games: GameDefinitions,
) {

  /** @throws IllegalStateException if the deck is gone or this build does not have its game */
  suspend fun of(deck: Deck): List<DeckSection> {
    val contents = checkNotNull(deckRepository.observeContents(deck.id).first()) { "There is no deck ${deck.id}" }
    return of(contents)
  }

  private fun of(contents: DeckContents): List<DeckSection> {
    val definition = checkNotNull(games[contents.game]) { "This build has no ${contents.game}" }
    return definition.boards
      .flatMap { board -> definition.sections(board, contents.cards[board.id].orEmpty()) }
      // One with neither is not drawn, and so not exported either
      .filter { it.items.isNotEmpty() || it.tip != null }
  }
}
