package app.deckbox.decks.impl.export

import coil3.request.ImageRequest

/** Android cannot draw a hardware bitmap onto the software canvas that the exported image is drawn on. */
internal expect fun ImageRequest.Builder.softwareBitmaps(): ImageRequest.Builder
