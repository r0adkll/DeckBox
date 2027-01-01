package app.deckbox.decks.impl.export

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import app.deckbox.core.settings.ImageExportConfig
import kotlin.math.min

/** Where each of [count] cards goes in the exported image, row by row. */
internal class ImageLayout(private val config: ImageExportConfig, count: Int) {

  init {
    require(count > 0) { "There is nothing to draw" }
  }

  private val columns = min(count, config.maxColumns)
  private val rows = (count + columns - 1) / columns

  val cardSize = Size(config.widthPx.toFloat(), config.widthPx * CardAspectRatio)

  val size = Size(
    width = columns * cardSize.width + (columns - 1) * config.horizontalSpacing,
    height = rows * cardSize.height + (rows - 1) * config.verticalSpacing,
  )

  fun positionOf(index: Int) = Offset(
    x = (index % columns) * (cardSize.width + config.horizontalSpacing),
    y = (index / columns) * (cardSize.height + config.verticalSpacing),
  )
}
