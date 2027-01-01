package app.deckbox.decks.impl.export

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.decks.Deck
import app.deckbox.features.settings.api.DisplaySettings
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.asPainter
import coil3.request.ImageRequest
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext

/** Draws the cards of a deck side by side, in the order of its sections. */
@Inject
class ImageConverter(
  private val sections: ExportSections,
  private val platformContext: PlatformContext,
  private val settings: DisplaySettings,
  private val dispatcherProvider: DispatcherProvider,
) {
  suspend fun convert(deck: Deck): ImageBitmap {
    val exportConfig = settings.imageExportConfig

    val cards = sections.of(deck).flatMap { section -> section.items.flatMap { it.cards } }
    val layout = ImageLayout(exportConfig, cards.size)
    val images = loadCardImages(layout.cardSize, cards)

    val bitmap = ImageBitmap(layout.size.width.toInt(), layout.size.height.toInt())

    CanvasDrawScope().draw(
      density = Density(1f),
      layoutDirection = LayoutDirection.Ltr,
      canvas = Canvas(bitmap),
      size = layout.size,
    ) {
      images.forEachIndexed { index, image ->
        val position = layout.positionOf(index)

        with(image.painter) {
          translate(position.x, position.y) {
            draw(layout.cardSize)
            renderCardCount(
              count = image.card.count,
              size = layout.cardSize,
              color = Color(0xFF006493),
              textSize = 128.sp,
              padding = PaddingValues(
                horizontal = 64.dp,
                vertical = 88.dp,
              ),
              cornerRadius = 32.dp,
            )
          }
        }
      }
    }

    return bitmap
  }

  private suspend fun loadCardImages(
    size: Size,
    cards: List<Stacked<Card>>,
  ): List<LoadedCard> = withContext(dispatcherProvider.io) {
    val imageLoader = SingletonImageLoader.get(platformContext)

    cards.map { stack ->
      val request = ImageRequest.Builder(platformContext)
        .data(stack.card.frontImage?.small)
        .size(size.width.toInt(), size.height.toInt())
        .softwareBitmaps()
        .build()

      async {
        // The image is null when the request fails, and the card is then left out.
        val painter = imageLoader.execute(request).image?.asPainter(platformContext)
        painter?.let { LoadedCard(stack, it) }
      }
    }.awaitAll().filterNotNull()
  }
}

private class LoadedCard(
  val card: Stacked<Card>,
  val painter: Painter,
)

const val CardAspectRatio = 1.3959184f
