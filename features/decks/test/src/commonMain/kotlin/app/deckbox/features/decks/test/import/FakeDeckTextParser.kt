package app.deckbox.features.decks.test.import

import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.DeckTextParser

class FakeDeckTextParser : DeckTextParser {

  var content: DeckSpec.Content = DeckSpec.Content.Empty
  var canLookUp: Boolean = false
  var isLookUpFailed: Boolean = false
  val parsedTexts = mutableListOf<String>()

  override suspend fun parse(game: Game, text: String): DeckSpec {
    parsedTexts += text
    return DeckSpec(originalText = text, content = content, canLookUp = canLookUp, isLookUpFailed = isLookUpFailed)
  }

  /** Answers a [lookUp]. It can suspend to keep it running. */
  var onLookUp: suspend (String) -> DeckSpec = { DeckSpec(originalText = it, content = content) }
  val lookedUpTexts = mutableListOf<String>()

  override suspend fun lookUp(game: Game, text: String): DeckSpec {
    lookedUpTexts += text
    return onLookUp(text)
  }
}
