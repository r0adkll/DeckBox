package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.core.coroutines.LoadState
import assertk.assertThat
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.BeforeTest
import kotlin.test.Test

/** Draws the card widgets in light and dark to `build/renders`, to look at. */
class CardWidgetsRenderTest {

  private val cards = listOf(Loads, NeverEnds, Fails, NoImage, Japanese)

  @BeforeTest
  fun setUp() = useTestImages()

  @Test
  fun tilesInAGrid() = render("card-grid") {
    CardGrid(LoadState.Loaded(cards), onClick = {}, columns = 3, contentPadding = PaddingValues(16.dp)) { card ->
      CardTile(card, onClick = {
      }, count = 2.takeIf { card != Fails }, collected = 4.takeIf { card != NoImage }, showLanguage = true)
    }
  }

  @Test
  fun loadingGrid() = render("card-grid-loading") { CardGrid(LoadState.Loading, onClick = {}, columns = 3) }

  @Test
  fun list() = render("card-list") { CardList(cards, onClick = {}, trailingContent = { Text("2") }) }

  @OptIn(ExperimentalTestApi::class)
  private fun render(name: String, content: @Composable () -> Unit) {
    listOf("light" to false, "dark" to true).forEach { (theme, isDark) ->
      runDesktopComposeUiTest(width = 400, height = 600) {
        setScene(isDark, content)
        waitForIdle()

        val image = onNode(isRoot()).captureToImage().toAwtImage()
        val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
        assertThat(colors.size, "colours in $name-$theme").isGreaterThan(2)
        ImageIO.write(image, "png", File("build/renders/$name-$theme.png").apply { parentFile.mkdirs() })
      }
    }
  }
}
