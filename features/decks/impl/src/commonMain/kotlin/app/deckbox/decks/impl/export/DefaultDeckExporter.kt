package app.deckbox.decks.impl.export

import androidx.compose.ui.graphics.ImageBitmap
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.UserScope
import app.deckbox.core.model.Deck
import app.deckbox.features.decks.api.export.DeckExporter
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext

@ContributesBinding(UserScope::class)
@Inject
class DefaultDeckExporter(
  private val textConverter: TextConverter,
  private val imageConverter: ImageConverter,
  private val dispatcherProvider: DispatcherProvider,
) : DeckExporter {

  override suspend fun exportAsText(deck: Deck): String = withContext(dispatcherProvider.computation) {
    textConverter.convert(deck)
  }

  override suspend fun exportAsImage(deck: Deck): ImageBitmap = withContext(dispatcherProvider.computation) {
    imageConverter.convert(deck)
  }
}
