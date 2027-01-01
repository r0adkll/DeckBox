package app.deckbox.features.decks.test.import

import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.DeckTextParser

class FakeDeckTextParser : DeckTextParser {

  var content: DeckSpec.Content = DeckSpec.Content.Empty
  val parsedTexts = mutableListOf<String>()

  override suspend fun parse(game: Game, text: String): DeckSpec {
    parsedTexts += text
    return DeckSpec(originalText = text, content = content)
  }
}
