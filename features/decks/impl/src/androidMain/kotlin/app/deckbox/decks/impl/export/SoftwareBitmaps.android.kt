package app.deckbox.decks.impl.export

import coil3.request.ImageRequest
import coil3.request.allowHardware

internal actual fun ImageRequest.Builder.softwareBitmaps(): ImageRequest.Builder = allowHardware(false)
