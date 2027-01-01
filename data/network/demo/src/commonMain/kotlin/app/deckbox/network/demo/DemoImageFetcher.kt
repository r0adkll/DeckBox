package app.deckbox.network.demo

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okio.Buffer

/** Draws the placeholder images of demo data. It leaves every other URL to the other fetchers. */
class DemoImageFetcher private constructor(private val url: String, private val options: Options) : Fetcher {

  override suspend fun fetch(): FetchResult {
    val image = DemoImages.draw(url) ?: throw IllegalArgumentException("Not a demo image: $url")
    return SourceFetchResult(
      source = ImageSource(Buffer().write(image), options.fileSystem),
      mimeType = "image/bmp",
      dataSource = DataSource.MEMORY,
    )
  }

  class Factory : Fetcher.Factory<Uri> {
    override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
      if (data.scheme == DemoImages.SCHEME) DemoImageFetcher(data.toString(), options) else null
  }
}
