package app.deckbox.features.decks.test.export

import androidx.compose.ui.graphics.ImageBitmap
import app.deckbox.core.decks.Deck
import app.deckbox.features.decks.api.export.DeckExporter

/**
 * Returns [text] and the image from [image], which is only created when an image export is requested.
 */
class FakeDeckExporter : DeckExporter {

  var text = ""
  val textExports = mutableListOf<Deck>()
  override suspend fun exportAsText(deck: Deck): String {
    textExports += deck
    return text
  }

  var image: () -> ImageBitmap = { ImageBitmap(width = 1, height = 1) }
  val imageExports = mutableListOf<Deck>()
  override suspend fun exportAsImage(deck: Deck): ImageBitmap {
    imageExports += deck
    return image()
  }
}
