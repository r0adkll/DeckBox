package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.test.fixtures.testPokemonCard
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardImage
import coil3.ColorImage
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import kotlinx.coroutines.awaitCancellation

internal const val IMAGE_COLOR = 0xFF00C853.toInt()

private const val LOADS = "test:loads"
private const val NEVER_ENDS = "test:never-ends"
private const val FAILS = "test:fails"

internal val Loads = testPokemonCard("base1-4", name = "Charizard").withImage(LOADS)
internal val NeverEnds = testPokemonCard("base1-5", name = "Clefairy").withImage(NEVER_ENDS)
internal val Fails = testPokemonCard("base1-6", name = "Gyarados").withImage(FAILS)
internal val NoImage = testPokemonCard("base1-7", name = "Hitmonchan").copy(images = emptyList())
internal val Japanese = testPokemonCard("sv3_ja-66", name = "リザードンex", language = "ja")
  .copy(nameEn = "Charizard ex").withImage(LOADS)

private fun Card.withImage(url: String) = copy(images = listOf(CardImage(CardImage.FRONT, url, "medium", "large")))

/** Answers the URLs of the cards above at once, in place of the app's image loader. */
@OptIn(DelicateCoilApi::class)
internal fun useTestImages() {
  val fetchers = Fetcher.Factory<Uri> { url, _, _ ->
    Fetcher {
      when (url.toString()) {
        LOADS -> ImageFetchResult(ColorImage(IMAGE_COLOR, 100, 140), isSampled = false, DataSource.MEMORY)
        NEVER_ENDS -> awaitCancellation()
        else -> error("No image at $url")
      }
    }
  }
  SingletonImageLoader.setUnsafe(
    ImageLoader.Builder(PlatformContext.INSTANCE).components { add(fetchers) }.build(),
  )
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setScene(isDark: Boolean = false, content: @Composable () -> Unit) = setContent {
  DeckBoxTheme(useDarkColors = isDark) {
    Surface(Modifier.size(400.dp, 600.dp), content = content)
  }
}

/** The parts of a text that are tagged as Japanese. */
internal fun AnnotatedString.japaneseText(): List<String> = spanStyles
  .filter { it.item.localeList == LocaleList("ja") }
  .map { text.substring(it.start, it.end) }
