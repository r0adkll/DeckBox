package app.deckbox.games.pokemon.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.AddCard
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.common.compose.widgets.builder.BuilderMark
import app.deckbox.common.compose.widgets.builder.SectionBuilder
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardImage
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.core.cards.stack
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.games.Game
import app.deckbox.games.api.ui.LocalGameUi
import app.deckbox.games.api.ui.rememberBuilderSlots
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/**
 * The builder widgets with Pokémon's own sections, counters and wording. Draws them in light and dark, and with text of
 * twice the size, to `build/renders`, to look at.
 */
@OptIn(ExperimentalTestApi::class)
class PokemonBuilderRenderTest {

  @BeforeTest
  fun setUp() = useDrawnImages()

  @Test
  fun `a deck in English`() = render("builder-english", EnglishDeck) {
    onNodeWithText("POKÉMON").assertIsDisplayed()
    onNodeWithContentDescription("Charizard ex").assertIsDisplayed()
  }

  @Test
  fun `a deck with Japanese cards`() = render("builder-japanese", JapaneseDeck) {
    onNodeWithText("リザードンex", substring = true).assertIsDisplayed()
    onNodeWithText("謎のカード, Japanese").assertIsDisplayed()
    onNodeWithText("OTHER").assertIsDisplayed()
  }

  @Test
  fun `a deck of Pokémon with tips and a suggestion`() = render("builder-tips", EnglishDeck.take(3)) {
    onNodeWithText("Adding Trainer Cards").assertIsDisplayed()
    onNodeWithText("Add 14 Fire Energy").assertIsDisplayed()
  }

  @Test
  fun `a booster pack`() = render("builder-pack", EnglishDeck.take(5), isPack = true) {
    onNodeWithText("TRAINER").assertIsDisplayed()
    onNodeWithText("ENERGY").assertDoesNotExist()
  }

  @Test
  fun `a deck being edited`() = render("builder-editing", EnglishDeck, before = {
    onNodeWithContentDescription("Edit cards").performClick()
  }) {
    onNodeWithContentDescription("Add a copy of Charizard ex").assertIsDisplayed()
  }

  @Test
  fun `the counters of a deck`() = render("builder-counters", JapaneseDeck, before = {
    onNodeWithContentDescription("Cards").performClick()
  }) {
    onNodeWithContentDescription("Trainer").assertIsDisplayed()
  }

  private fun render(
    name: String,
    cards: List<Stacked<Card>>,
    isPack: Boolean = false,
    before: ComposeUiTest.() -> Unit = {},
    assertions: ComposeUiTest.() -> Unit,
  ) = listOf(
    Triple("light", false, 1f),
    Triple("dark", true, 1f),
    Triple("light-large-text", false, 2f),
  ).forEach { (variant, isDark, fontScale) ->
    runDesktopComposeUiTest(width = 400, height = if (fontScale > 1f) 3600 else 1500) {
      setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale), LocalGameUi provides PokemonGameUi) {
          DeckBoxTheme(useDarkColors = isDark) { Builder(cards, isPack) }
        }
      }
      before()
      waitForIdle()

      val image = onNode(isRoot()).captureToImage().toAwtImage()
      ImageIO.write(image, "png", File("build/renders/$name-$variant.png").apply { parentFile.mkdirs() })
      assertions()
    }
  }

  @Composable
  private fun Builder(cards: List<Stacked<Card>>, isPack: Boolean) {
    val definition = PokemonGameDefinition
    val sections = definition.sections(definition.boards.single(), cards)
    SectionBuilder(
      sections = LoadState.Loaded(sections.toImmutableList()),
      counters = definition.counters(DeckContents(Game.Pokemon, format = null, mapOf("main" to cards)))
        .toImmutableList(),
      slots = rememberBuilderSlots(),
      title = AnnotatedString("Obsidian Flames"),
      name = TextFieldValue("Obsidian Flames"),
      onNameChange = {},
      onNavClick = {},
      onCardClick = {},
      onAddCardClick = {},
      onRemoveCardClick = {},
      onTipClick = if (isPack) null else ({}),
      suggestedCards = listOf(FireEnergy).associateBy { it.key }.toImmutableMap(),
      mark = if (isPack) null else BuilderMark.Problems,
      columns = if (isPack) 4 else 3,
      cardSpacing = if (isPack) 8.dp else 16.dp,
      errorMessage = "",
      onRetry = {},
      floatingActionButton = { isScrolled ->
        ExtendedFloatingActionButton(
          text = { Text("Add cards") },
          icon = { Icon(Icons.Rounded.AddCard, contentDescription = null) },
          onClick = {},
          expanded = !isScrolled,
        )
      },
    )
  }
}

private const val FIRE = 0xC0392B
private const val PLAIN = 0x8E7F6D
private const val TRAINER = 0x2E6DA4

private fun builderCard(
  id: String,
  name: String,
  supertype: String?,
  color: Int,
  evolvesFrom: String? = null,
  nameEn: String? = name,
  types: List<String> = emptyList(),
): Card = EnglishCard.copy(
  key = CardKey.of(Game.Pokemon, if ("_ja" in id) "ja" else "en", id),
  name = name,
  nameEn = nameEn,
  images = listOf(drawnImage(name, color).let { CardImage(CardImage.FRONT, it, it, it) }),
  attributes = (TrainerCard.attributes as CardAttributes.Pokemon).copy(
    supertype = supertype,
    types = types,
    evolvesFrom = listOfNotNull(evolvesFrom),
  ),
)

private val FireEnergy = builderCard("sve-2", "Basic Fire Energy", "Energy", FIRE)

private val EnglishDeck: List<Stacked<Card>> = listOf(
  builderCard("sv3-26", "Charmander", "Pokémon", FIRE, types = listOf("Fire")).stack(4, collected = 2),
  builderCard("sv3-27", "Charmeleon", "Pokémon", FIRE, "Charmander", types = listOf("Fire")).stack(1),
  builderCard("sv3-125", "Charizard ex", "Pokémon", FIRE, "Charmeleon", types = listOf("Fire")).stack(3),
  builderCard("sv3-46", "Eiscue", "Pokémon", PLAIN).stack(2),
  builderCard("sv3-186", "Arven", "Trainer", TRAINER).stack(4),
  builderCard("sv3-196", "Poké Ball", "Trainer", TRAINER).stack(4),
  FireEnergy.stack(8),
)

/** An evolution line in Japanese, one that mixes languages, and a card whose English values are not known. */
private val JapaneseDeck: List<Stacked<Card>> = listOf(
  builderCard("sv3_ja-11", "ヒトカゲ", "Pokémon", FIRE, nameEn = "Charmander").stack(3),
  builderCard("sv3-26", "Charmander", "Pokémon", FIRE).stack(1),
  builderCard("sv3_ja-12", "リザード", "Pokémon", FIRE, "Charmander", "Charmeleon").stack(1),
  builderCard("sv3_ja-66", "リザードンex", "Pokémon", FIRE, "Charmeleon", "Charizard ex").stack(3),
  builderCard("sv3_ja-24", "コオリッポex", "Pokémon", PLAIN, nameEn = "Eiscue ex").stack(2),
  builderCard("sv3_ja-101", "リベンジパンチ", "Trainer", TRAINER, nameEn = "Vengeful Punch").stack(2),
  FireEnergy.stack(8),
  builderCard("sv3_ja-109", "謎のカード", supertype = null, PLAIN, nameEn = null).stack(1),
)
