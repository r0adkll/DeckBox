package app.deckbox.shared.root

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.common.test.time.FakeFatherTime
import app.deckbox.core.games.Game
import app.deckbox.network.demo.DemoCatalogApi
import app.deckbox.network.demo.DemoImageFetcher
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

/** Temporary, as the demo catalog is (#440). */
@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class DemoCardTileTest {

  @Test
  fun aTileShowsADemoImage() {
    val card = runBlocking { DemoCatalogApi(FakeFatherTime()).getCard(Game.Pokemon, "en", "sv3-125").getOrThrow() }
    SingletonImageLoader.setUnsafe(
      ImageLoader.Builder(PlatformContext.INSTANCE).components { add(DemoImageFetcher.Factory()) }.build(),
    )

    runComposeUiTest {
      setContent { CardTile(card.images.single().small, card.name, onClick = {}, Modifier.width(122.dp)) }

      // Its panel is white just under the top edge, where a card back is blue
      waitUntil {
        val pixels = onNodeWithContentDescription(card.name).captureToImage().toPixelMap()
        pixels[pixels.width / 2, pixels.height / 3].toArgb() == -1
      }
    }
  }
}
