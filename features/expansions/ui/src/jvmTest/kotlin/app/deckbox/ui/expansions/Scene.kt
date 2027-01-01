package app.deckbox.ui.expansions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.CatalogNotice
import app.deckbox.common.compose.widgets.CatalogStatus
import app.deckbox.core.games.Game
import app.deckbox.games.api.ui.LocalGameUis
import app.deckbox.games.pokemon.ui.PokemonGameUi
import com.slack.circuit.overlay.ContentWithOverlays
import java.io.File
import javax.imageio.ImageIO

private const val SCREEN = "screen"

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.setScene(isDark: Boolean = false, content: @Composable () -> Unit) = setContent {
  CompositionLocalProvider(LocalGameUis provides mapOf(Game.Pokemon to PokemonGameUi)) {
    DeckBoxTheme(useDarkColors = isDark) {
      ContentWithOverlays {
        Box(Modifier.requiredSize(400.dp, 800.dp).testTag(SCREEN)) { content() }
      }
    }
  }
}

val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

/** The title of the notice for each reason. */
val blockedTitles = mapOf(
  CatalogStatus(CatalogNotice.NotInBuild) to "The card catalog is not available in this build.",
  CatalogStatus(CatalogNotice.NoKey) to "Connect Scrydex to browse cards.",
  CatalogStatus(CatalogNotice.LimitReached) to "Today's credit limit is reached.",
)

/** The parts of a text that are tagged as Japanese. */
fun SemanticsNodeInteraction.japaneseText(): List<String> =
  fetchSemanticsNode().config[SemanticsProperties.Text].flatMap { text ->
    text.spanStyles
      .filter { it.item.localeList == LocaleList("ja") }
      .map { text.substring(it.start, it.end) }
  }

/** Writes what the scene draws to `build/renders`. */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.render(name: String) {
  val image = onNodeWithTag(SCREEN).captureToImage().toAwtImage()
  ImageIO.write(image, "png", File("build/renders/$name.png").apply { parentFile.mkdirs() })
}
