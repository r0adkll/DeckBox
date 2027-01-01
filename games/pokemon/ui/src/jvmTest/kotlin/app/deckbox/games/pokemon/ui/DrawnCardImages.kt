package app.deckbox.games.pokemon.ui

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.URLDecoder
import java.net.URLEncoder
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

private const val SCHEME = "drawn"
private const val WIDTH = 245
private const val HEIGHT = 342

/** The URL of an image of [color] with [name] on it. */
internal fun drawnImage(name: String, color: Int) = "$SCHEME:$color/" + URLEncoder.encode(name, Charsets.UTF_8)

/** Draws the images of [drawnImage], in place of the app's image loader. */
@OptIn(DelicateCoilApi::class)
internal fun useDrawnImages() {
  val fetchers = Fetcher.Factory<Uri> { url, _, _ ->
    Fetcher { ImageFetchResult(draw(url.toString()).asImage(), isSampled = false, DataSource.MEMORY) }
  }
  SingletonImageLoader.setUnsafe(
    ImageLoader.Builder(PlatformContext.INSTANCE)
      .components { add(fetchers) }
      // At once, so that no picture is taken before its images are there
      .coroutineContext(Dispatchers.Unconfined)
      .build(),
  )
}

private fun draw(url: String): Bitmap {
  val (color, name) = url.removePrefix("$SCHEME:").split('/', limit = 2)
  val image = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)
  image.createGraphics().apply {
    this.color = Color(color.toInt())
    fillRect(0, 0, WIDTH, HEIGHT)
    this.color = Color.WHITE
    font = Font(Font.SANS_SERIF, Font.BOLD, 28)
    URLDecoder.decode(name, Charsets.UTF_8).chunked(14).forEachIndexed { line, text ->
      drawString(text, 14, 44 + line * 34)
    }
    dispose()
  }
  val png = ByteArrayOutputStream().also { ImageIO.write(image, "png", it) }.toByteArray()
  return Bitmap.makeFromImage(Image.makeFromEncoded(png))
}
