package app.deckbox.common.compose.imageloading

import coil3.compose.AsyncImagePainter

/** True until the request ends, including before it has started. False for both success and failure. */
val AsyncImagePainter.State.isLoading: Boolean
  get() = this is AsyncImagePainter.State.Empty || this is AsyncImagePainter.State.Loading
