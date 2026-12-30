package app.deckbox.common.compose.imageloading

import okio.Path

/** Where the image cache is kept on disk. Each platform's application component provides one. */
data class ImageCacheDirectory(val path: Path)
