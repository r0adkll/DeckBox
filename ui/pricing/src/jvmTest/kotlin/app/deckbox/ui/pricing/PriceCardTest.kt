package app.deckbox.ui.pricing

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.deckbox.core.coroutines.LoadState
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalTestApi::class)
class PriceCardTest {
  private val events = Events()

  @Test
  fun aTableRowIsOneNode() = runComposeUiTest {
    setCard(loaded())

    assertThat(rows()).containsExactly(
      listOf("Condition", "Market", "Low"),
      listOf("Near Mint", "$915.43", "$868.00"),
      listOf("Lightly Played", "$702.10", "$650.00"),
      listOf("Moderately Played", "$540.00", "no price"),
      listOf("Heavily Played", "$410.25", "$380.00"),
      listOf("Damaged", "no price", "$251.00"),
    )
  }

  @Test
  fun aConditionWithPricesInTwoCurrenciesHasTwoRows() = runComposeUiTest {
    setCard(loaded(TwoCurrencyPrices))

    assertThat(texts().take(4)).containsExactly("Prices", "Checked Dec 28", "¥12,800", "Near Mint · Market price")
    assertThat(rows()).containsExactly(
      listOf("Condition", "Market", "Low"),
      listOf("Near Mint", "¥12,800", "¥11,000"),
      listOf("Near Mint", "$82.50", "no price"),
      listOf("Lightly Played", "$61.00", "$55.00"),
    )
  }

  @Test
  fun withLargeTextARowLabelsItsValuesAndIsStillOneNode() = runComposeUiTest {
    setCard(loaded(), fontScale = 1.31f)

    assertThat(rows().take(2)).containsExactly(
      listOf("Near Mint", "Market", "$915.43", "Low", "$868.00"),
      listOf("Lightly Played", "Market", "$702.10", "Low", "$650.00"),
    )
  }

  /** With amounts short enough to fit their columns in any font, so that only the font scale decides. */
  @Test
  fun rowsStackJustAboveTheThreshold() {
    val short = AllConditions.copy(rows = persistentListOf(RawRow("NM", usd(100), usd(90))))
    mapOf(
      1.3f to listOf("Condition", "Market", "Low"),
      1.31f to listOf("Near Mint", "Market", "$1.00", "Low", "$0.90"),
    ).forEach { (fontScale, firstRow) ->
      runComposeUiTest {
        setCard(loaded(short), fontScale)
        assertThat(rows().first(), "at $fontScale").isEqualTo(firstRow)
      }
    }
  }

  @Test
  fun amountsTooWideForTheirColumnsStackTheRows() = runComposeUiTest {
    setCard(loaded(HighPrices), languageTag = "en-CA")

    assertThat(rows().first()).isEqualTo(listOf("Near Mint", "Market", "US$1,234,567.89", "Low", "US$987,654.32"))
  }

  /** A clipped amount reads as a smaller one. */
  @Test
  fun noAmountIsCutOffAtAnyTextSize() = listOf(1f, 1.3f, 2f, 3f).forEach { fontScale ->
    runDesktopComposeUiTest(width = 400, height = 1600) {
      setCard(loaded(HighPrices), fontScale, languageTag = "en-CA")

      val layouts = onAllNodes(hasText("$", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { node ->
          buildList { val _ = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(this) }
        }
      assertThat(layouts.size, "amounts at $fontScale").isEqualTo(4)
      layouts.forEach {
        assertThat(it.hasVisualOverflow, "${it.layoutInput.text} at $fontScale is cut off").isFalse()
        assertThat(it.lineCount, "lines of ${it.layoutInput.text} at $fontScale").isEqualTo(1)
      }
    }
  }

  @Test
  fun anUnknownConditionIsShownAsDelivered() = runComposeUiTest {
    setCard(loaded(AllConditions.copy(rows = persistentListOf(RawRow("XX", usd(100), null)))))

    assertThat(rows().last()).isEqualTo(listOf("XX", "$1.00", "no price"))
  }

  @Test
  fun theTitleIsAHeadingInEveryState() = PriceCardStates.forEach { (name, state) ->
    if (name == "no-key-nothing-stored") return@forEach
    runComposeUiTest {
      setCard(state)
      onNode(hasText("Prices") and isHeading()).assertExists(name)
    }
  }

  @Test
  fun aStaleDateIsReadInFull() = runComposeUiTest {
    setCard(loaded(StalePrices), languageTag = "en-GB")

    onNodeWithContentDescription("Prices checked 21 December, more than two days ago").assertIsDisplayed()
    onNodeWithText("Checked 21 Dec").assertDoesNotExist()
  }

  @Test
  fun aFreshDateIsPlainText() = runComposeUiTest {
    setCard(loaded(), languageTag = "en-GB")

    onNodeWithText("Checked 28 Dec").assertIsDisplayed()
  }

  @Test
  fun aVariantSaysItsPositionAndIsSelectedLikeARadioButton() = runComposeUiTest {
    setCard(loaded(variants = ThreeVariants))

    onNodeWithContentDescription("Holofoil, 1 of 3")
      .assertIsSelected()
      .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    onNodeWithContentDescription("1st Edition Holofoil, 2 of 3").assertIsNotSelected().performClick()
    assertThat(events.log).containsExactly("select firstEditionHolofoil")
  }

  @Test
  fun theSelectedVariantIsScrolledIntoView() = runComposeUiTest {
    setCard(loaded(NoRows, ThreeVariants, selected = "reverseHolofoil"))

    val chip = onNodeWithContentDescription("Reverse Holofoil, 3 of 3").fetchSemanticsNode()
    assertThat(chip.boundsInRoot.width, "visible width").isEqualTo(chip.size.width.toFloat())
  }

  @Test
  fun theScreenIsNotScrolledToTheSelectedVariant() = runDesktopComposeUiTest(width = 400, height = 300) {
    val scrollState = ScrollState(0)
    setScene {
      Column(Modifier.height(200.dp).verticalScroll(scrollState)) {
        Spacer(Modifier.height(600.dp))
        events.PriceCard(loaded(NoRows, ThreeVariants, selected = "reverseHolofoil"))
      }
    }
    waitForIdle()

    assertThat(scrollState.value).isEqualTo(0)
  }

  @Test
  fun oneVariantHasNoSelector() = runComposeUiTest {
    setCard(loaded())

    onNodeWithContentDescription("Holofoil", substring = true).assertDoesNotExist()
  }

  @Test
  fun theKeyboardReachesVariantsAndTheRefresh() = runComposeUiTest {
    setCard(loaded(StalePrices, ThreeVariants, refresh = RefreshOffer.Offered(1)))

    press(Key.Tab)
    onNodeWithContentDescription("Holofoil, 1 of 3").assertIsFocused()
    press(Key.Tab)
    onNodeWithContentDescription("1st Edition Holofoil, 2 of 3").assertIsFocused()
    press(Key.Enter)
    press(Key.Tab)
    press(Key.Tab)
    onNodeWithText("Refresh prices · 1 credit").assertIsFocused()
    press(Key.Enter)

    assertThat(events.log).containsExactly("select firstEditionHolofoil", "refresh")
  }

  @Test
  fun aMissingNearMintPriceIsADash() = runComposeUiTest {
    setCard(loaded(NoNearMint))

    onNode(hasText("no price") and !hasText("Near Mint")).assertExists()
    onNodeWithText("Near Mint · Market price").assertExists()
  }

  @Test
  fun aCardWithNoPrices() = runComposeUiTest {
    setCard(PriceCardStates.getValue("d-no-prices"))

    onNodeWithText("Scrydex has no prices for this card.").assertExists()
    onNodeWithText("Checked Dec 28").assertExists()
  }

  @Test
  fun aVariantWithNoPricesBesideOnesWithPrices() = runComposeUiTest {
    setCard(PriceCardStates.getValue("e-variant-has-none"))

    onNodeWithText("No prices for this variant.").assertExists()
    onNodeWithText("Other variants have prices.").assertExists()
  }

  @Test
  fun loadingIsAnnouncedOnce() = runComposeUiTest {
    setCard(notStored(LoadState.Loading))

    onNodeWithContentDescription("Loading prices").assertExists()
    assertThat(texts()).containsExactly("Prices")
  }

  @Test
  fun aFailedFetchCanBeRetried() = runComposeUiTest {
    setCard(notStored(LoadState.Error))

    onNodeWithText("Prices could not be loaded.").assertExists()
    onNodeWithText("Retry").performClick()
    assertThat(events.log).containsExactly("retry")
  }

  @Test
  fun aCardReportedMissingDoesNotBlameTheConnection() = runComposeUiTest {
    setCard(notStored(LoadState.Error, RefreshOffer.Offered(1)).copy(isMissing = true))

    assertThat(texts()).containsExactly("Prices", "This card was not found on Scrydex.", "Retry · 1 credit")
    onNodeWithText("Retry · 1 credit").performClick()
    assertThat(events.log).containsExactly("retry")
  }

  @Test
  fun atTheLimitAFailedFetchLeadsToSettings() = runComposeUiTest {
    setCard(notStored(LoadState.Error, RefreshOffer.LimitReached(1)))

    onNodeWithText("Today's credit limit is reached.").assertExists()
    onNodeWithText("Retry").assertDoesNotExist()
    onNodeWithText("Open settings").performClick()
    assertThat(events.log).containsExactly("settings")
  }

  @Test
  fun aRefreshSaysItsCost() = runComposeUiTest {
    setCard(loaded(StalePrices, refresh = RefreshOffer.Offered(3)))

    onNodeWithText("Never refreshed automatically.").assertExists()
    onNodeWithText("Refresh prices · 3 credits").performClick()
    assertThat(events.log).containsExactly("refresh")
  }

  @Test
  fun atTheLimitARefreshIsDisabledAndSaysWhy() = runComposeUiTest {
    setCard(loaded(StalePrices, refresh = RefreshOffer.LimitReached(1)))

    onNodeWithText("Refresh prices · 1 credit").assertIsNotEnabled().performClick()
    onNodeWithText("Today's credit limit is reached.").assertExists()
    assertThat(events.log).isEmpty()
  }

  @Test
  fun withNoKeyStoredPricesHaveNoRefresh() = runComposeUiTest {
    setCard(loaded(StalePrices, refresh = RefreshOffer.NoKey))

    onNodeWithText("Refresh", substring = true).assertDoesNotExist()
    onNodeWithText(CONNECT).assertDoesNotExist()
    onNodeWithText("Near Mint · Market price").assertExists()
  }

  @Test
  fun withNoKeyAndNothingStoredTheSlotReplacesTheCard() = runComposeUiTest {
    setCard(notStored(LoadState.Error, RefreshOffer.NoKey))

    assertThat(texts()).containsExactly(CONNECT)
  }

  private fun ComposeUiTest.setCard(state: PriceCardState, fontScale: Float = 1f, languageTag: String = "en-US") {
    setScene(fontScale = fontScale, languageTag = languageTag) { events.PriceCard(state) }
    waitForIdle()
  }

  /** What is read for each node that has several texts. */
  private fun ComposeUiTest.rows(): List<List<String>> = nodeTexts().filter { it.size > 1 }

  private fun ComposeUiTest.texts(): List<String> = nodeTexts().flatten()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.nodeTexts(): List<List<String>> =
  onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
    .map { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
