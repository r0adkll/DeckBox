package app.deckbox.features.decks.api.export

import androidx.compose.ui.graphics.ImageBitmap
import app.deckbox.core.decks.Deck

/** Exports a stored deck from what is stored of its cards. It makes no request but for their images. */
interface DeckExporter {

  /** The deck as text that [the importer][app.deckbox.features.decks.api.import.DeckTextParser] reads. */
  suspend fun exportAsText(deck: Deck): String

  /** The deck's cards in one picture. It fails for a deck without cards. A card whose image fails is left out. */
  suspend fun exportAsImage(deck: Deck): ImageBitmap
}
