package app.deckbox.sharing

import androidx.compose.ui.graphics.asComposeImageBitmap
import app.deckbox.core.decks.Deck
import app.deckbox.core.games.Game
import app.deckbox.features.decks.test.export.FakeDeckExporter
import app.deckbox.sharing.api.DeckShareAction
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import java.awt.Image
import java.awt.datatransfer.Clipboard
import java.awt.datatransfer.DataFlavor
import kotlin.test.Test
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Bitmap

class PlatformShareManagerTest {

  private val time = Instant.fromEpochSeconds(0)
  private val deck = Deck(
    id = "deck",
    game = Game.Pokemon,
    name = "Deck",
    description = null,
    tags = emptySet(),
    format = null,
    createdAt = time,
    updatedAt = time,
  )

  private val exporter = FakeDeckExporter()
  private val clipboard = Clipboard("test")
  private val shareManager = PlatformShareManager(exporter).also { it.clipboard = { clipboard } }

  @Test
  fun sharingAsTextCopiesTheExportedText() = runTest {
    exporter.text = "4 Charizard ex OBF 125"

    shareManager.share(DeckShareAction(deck, DeckShareAction.ExportType.Text))

    assertThat(exporter.textExports).containsExactly(deck)
    assertThat(clipboard.getData(DataFlavor.stringFlavor)).isEqualTo("4 Charizard ex OBF 125")
  }

  @Test
  fun sharingAsAnImageCopiesTheExportedImage() = runTest {
    // ImageBitmap(3, 2) only works once Compose has opened a window
    val bitmap = Bitmap().apply { allocN32Pixels(3, 2) }
    exporter.image = { bitmap.asComposeImageBitmap() }

    shareManager.share(DeckShareAction(deck, DeckShareAction.ExportType.Image))

    assertThat(exporter.imageExports).containsExactly(deck)
    val image = clipboard.getData(DataFlavor.imageFlavor) as Image
    assertThat(image.getWidth(null) to image.getHeight(null)).isEqualTo(3 to 2)
  }
}
