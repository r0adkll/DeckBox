package app.deckbox.games.pokemon.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/** Also writes what it draws to `build/renders`, to look at. */
@OptIn(ExperimentalTestApi::class)
class PokemonAttributesTest {

  @Test
  fun `an english card`() = render("english", EnglishCard) {
    assertTexts("HP 330", "Stage 2, ex", "Kindle", "Burning Test", "180+", "Weakness", "×2", "Resistance", "Retreat")
    assertTexts("Attach a Fire Energy from your deck.", "Discard a Q card.")
    assertThat(languages()).isEmpty()
  }

  @Test
  fun `a trainer card`() = render("trainer", TrainerCard) {
    assertTexts("Item", "Search your deck for a card.")
    assertNoTexts("HP", "Weakness", "Retreat")
  }

  @Test
  fun `a japanese card with a full translation`() = render("translated", TranslatedCard) {
    assertTexts("Ancient Trait", "Ancient", "Restart", "Genome Hack", "Slap", "Rule one.", "Flavor.")
    assertNoTexts("リスタート", "ゲノムハック", "ルール一。")
  }

  @Test
  fun `a japanese card with a partial translation`() = render("partly-translated", PartlyTranslatedCard) {
    assertTexts("Restart", "山札を引く。", "ゲノムハック", "Choose a Psychic Energy.", "ルール一。", "Rule two.")
    assertThat(languages()).containsExactly("ja")
  }

  @Test
  fun `a japanese card with no translation`() = render("untranslated", UntranslatedCard) {
    assertTexts("リスタート", "山札を引く。", "ゲノムハック", "Psychicエネルギーを選ぶ。", "ルール二。")
    assertThat(languages()).containsExactly("ja")
  }

  @Test
  fun `a japanese card as printed`() = render("printed", TranslatedCard, CardTextMode.Printed) {
    assertTexts("たね, 謎", "リスタート")
    assertNoTexts("Restart")
  }

  @Test
  fun `an unreadable card`() = render("unreadable", UnreadableCard) { assertTexts("A rule.") }

  private fun render(
    name: String,
    card: Card,
    mode: CardTextMode = CardTextMode.English,
    assertions: ComposeUiTest.() -> Unit,
  ) {
    listOf("light" to false, "dark" to true).forEach { (theme, isDark) ->
      runComposeUiTest {
        setContent {
          DeckBoxTheme(useDarkColors = isDark) {
            Surface(Modifier.testTag(BLOCK)) {
              Column(Modifier.padding(16.dp)) { PokemonGameUi.Attributes(card, mode, Modifier) }
            }
          }
        }

        assertions()

        val image = onNodeWithTag(BLOCK).captureToImage().toAwtImage()
        val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
        assertThat(colors.size, "colours in $name-$theme").isGreaterThan(2)
        val file = File("build/renders/attributes-$name-$theme.png").apply { parentFile.mkdirs() }
        ImageIO.write(image, "png", file)
      }
    }
  }

  private fun ComposeUiTest.assertTexts(vararg texts: String) = texts.forEach { text ->
    onAllNodes(hasText(text), useUnmergedTree = true)[0].assertIsDisplayed()
  }

  private fun ComposeUiTest.assertNoTexts(vararg texts: String) = texts.forEach { text ->
    val nodes = onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes()
    assertThat(nodes, text).isEmpty()
  }

  /** The languages that any shown text is tagged with. */
  private fun ComposeUiTest.languages(): List<String> =
    onAllNodes(hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
      .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
      .flatMap { it.spanStyles }
      .flatMap { span -> span.item.localeList?.map { it.language }.orEmpty() }
      .distinct()

  private companion object {
    const val BLOCK = "block"
  }
}
