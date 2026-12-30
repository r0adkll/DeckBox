package app.deckbox.sharing

import androidx.compose.ui.graphics.toAwtImage
import app.deckbox.core.di.MergeActivityScope
import app.deckbox.core.logging.bark
import app.deckbox.core.model.Deck
import app.deckbox.core.model.DeckShareAction
import app.deckbox.core.model.ShareAction
import app.deckbox.features.decks.api.export.DeckExporter
import app.deckbox.sharing.api.ShareManager
import com.r0adkll.kotlininject.merge.annotations.ContributesBinding
import java.awt.Image
import java.awt.Toolkit
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import me.tatarka.inject.annotations.Inject

/**
 * Desktop has no share sheet, so sharing puts the export on the system clipboard.
 */
@ContributesBinding(MergeActivityScope::class)
@Inject
class PlatformShareManager(
  private val deckExporter: DeckExporter,
) : ShareManager {

  /** Looked up on each use. Replaced in tests, so they leave the user's clipboard alone. */
  internal var clipboard: () -> Clipboard = { Toolkit.getDefaultToolkit().systemClipboard }

  override suspend fun share(shareAction: ShareAction) {
    when (shareAction) {
      is DeckShareAction -> shareDeck(shareAction.deck, shareAction.type)
    }
  }

  private suspend fun shareDeck(deck: Deck, type: DeckShareAction.ExportType) {
    val contents = when (type) {
      DeckShareAction.ExportType.Text -> StringSelection(deckExporter.exportAsText(deck))
      DeckShareAction.ExportType.Image -> ImageSelection(deckExporter.exportAsImage(deck).toAwtImage())
    }

    try {
      clipboard().setContents(contents, null)
    } catch (e: IllegalStateException) {
      // Another application is holding the clipboard
      bark(throwable = e) { "Unable to copy the deck to the clipboard" }
    }
  }

  private class ImageSelection(private val image: Image) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor

    override fun getTransferData(flavor: DataFlavor): Any {
      if (!isDataFlavorSupported(flavor)) throw UnsupportedFlavorException(flavor)
      return image
    }
  }
}
