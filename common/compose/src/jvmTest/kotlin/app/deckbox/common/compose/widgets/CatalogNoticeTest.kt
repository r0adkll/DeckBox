package app.deckbox.common.compose.widgets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.format.DeviceFormats
import app.deckbox.common.compose.format.LocalDeviceFormats
import app.deckbox.common.compose.theme.DeckBoxTheme
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalTestApi::class)
class CatalogNoticeTest {

  private val events = mutableListOf<String>()
  private val offer = CatalogNotice.RefreshOffered(Instant.parse("2026-12-21T09:30:00Z"), credits = 3)

  @Test
  fun withoutAKeyItLeadsToSettings() = test(CatalogNotice.NoKey) {
    onNodeWithText("Connect Scrydex to browse cards.").assertIsDisplayed().assert(isHeading())
    onNodeWithText("The desktop app uses your own Scrydex key. Your decks and collection work without one.")
      .assertIsDisplayed()
    onNodeWithText("Open settings").performClick()

    assertThat(events).containsExactly("settings")
  }

  @Test
  fun atTheLimitItLeadsToSettings() = test(CatalogNotice.LimitReached) {
    onNodeWithText("Today's credit limit is reached.").assertIsDisplayed().assert(isHeading())
    onNodeWithText(
      "Cards already downloaded are still shown. Raise the limit in Settings, or wait until tomorrow.",
    ).assertIsDisplayed()
    onNodeWithText("Open settings").performClick()

    assertThat(events).containsExactly("settings")
  }

  @Test
  fun withoutACatalogThereIsNothingToDo() = test(CatalogNotice.NotInBuild) {
    onNodeWithText("The card catalog is not available in this build.").assertIsDisplayed().assert(isHeading())
    onNodeWithText("Your decks and collection work without it.").assertIsDisplayed()
    onAllNodes(hasClickAction()).assertCountEquals(0)
  }

  @Test
  fun thereIsNoWayToSettingsThatAreHidden() {
    for (notice in listOf(CatalogNotice.NoKey, CatalogNotice.LimitReached, offer.copy(isLimitReached = true))) {
      test(notice, hasSettings = false) { onNodeWithText("Open settings").assertDoesNotExist() }
    }
  }

  @Test
  fun atTheLimitHiddenSettingsAreNotMentioned() = test(CatalogNotice.LimitReached, hasSettings = false) {
    onNodeWithText("Cards already downloaded are still shown.").assertIsDisplayed()
    onNodeWithText("Settings", substring = true).assertDoesNotExist()
  }

  @Test
  fun inPlaceOfAPriceItSpeaksOfPrices() {
    val limit = "Prices already downloaded are still shown."
    val texts = listOf(
      Triple(CatalogNotice.NotInBuild, true, listOf("Prices are not available in this build.", WorksWithoutIt)),
      Triple(CatalogNotice.NoKey, true, listOf("Connect Scrydex to see prices.", UsesYourKey)),
      Triple(CatalogNotice.LimitReached, true, listOf("$limit Raise the limit in Settings, or wait until tomorrow.")),
      Triple(CatalogNotice.LimitReached, false, listOf("Today's credit limit is reached.", limit)),
    )
    for ((notice, hasSettings, lines) in texts) {
      test(notice, hasSettings = hasSettings, subject = CatalogNoticeSubject.Prices) {
        for (line in lines) onNodeWithText(line).assertIsDisplayed()
        onNodeWithText("cards", substring = true, ignoreCase = true).assertDoesNotExist()
      }
    }
  }

  @Test
  fun whatTakesThePlaceOfTheContentIsAnnounced() {
    val titles = mapOf(
      CatalogNotice.NotInBuild to "The card catalog is not available in this build.",
      CatalogNotice.NoKey to "Connect Scrydex to browse cards.",
      CatalogNotice.LimitReached to "Today's credit limit is reached.",
      offer.copy(isRefreshing = true) to "Refreshing…",
    )
    for ((notice, title) in titles) test(notice) { onNodeWithText(title).assert(isAnnounced) }
  }

  @Test
  fun aRunningRefreshCannotBeTapped() = test(offer.copy(isRefreshing = true)) {
    onNodeWithText("Downloaded 21 Dec").assertIsDisplayed()
    onAllNodes(hasClickAction()).assertCountEquals(0)
  }

  @Test
  fun aFailedRefreshSaysSoUntilItRunsAgain() {
    val message = "Could not refresh. Try again later."
    test(offer.copy(hasFailed = true)) {
      onNodeWithText(message).assertIsDisplayed().assert(isAnnounced)
      onNodeWithText("Refresh · 3 credits").assertIsEnabled()
    }
    for (other in listOf(offer.copy(isRefreshing = true), offer.copy(isLimitReached = true))) {
      test(other.copy(hasFailed = true)) { onNodeWithText(message).assertDoesNotExist() }
    }
  }

  @Test
  fun anOfferHasTheDateAndTheCost() = test(offer) {
    onNodeWithText("Downloaded 21 Dec").assertIsDisplayed()
    onAllNodes(hasClickAction()).assertCountEquals(1)
    onNodeWithText("Refresh · 3 credits").assertIsEnabled().performClick()

    assertThat(events).containsExactly("refresh")
  }

  @Test
  fun anOfferOfOneCreditIsSingular() = test(offer.copy(credits = 1)) {
    onNodeWithText("Refresh · 1 credit").assertIsDisplayed()
  }

  @Test
  fun atTheLimitAnOfferIsDisabledAndSaysWhy() = test(offer.copy(isLimitReached = true)) {
    onNodeWithText("Downloaded 21 Dec").assertIsDisplayed()
    onNodeWithText("Refresh · 3 credits").assertIsNotEnabled()
    onNodeWithText("Today's credit limit is reached.").assertIsDisplayed()
    onNodeWithText("Open settings").performClick()

    assertThat(events).containsExactly("settings")
  }

  @Test
  fun theKeyboardReachesTheAction() {
    for (notice in listOf(CatalogNotice.NoKey, CatalogNotice.LimitReached, offer)) {
      test(notice) {
        for (key in listOf(Key.Tab, Key.Enter)) onNode(isRoot()).performKeyInput { pressKey(key) }
      }
    }

    assertThat(events).containsExactly("settings", "settings", "refresh")
  }

  /** Writes every state to `build/renders`, to compare with `docs/design/assets/0005/scrydex-states.svg`. */
  @Test
  fun render() {
    val notices = mapOf(
      "not-in-build" to CatalogNotice.NotInBuild,
      "refreshing" to offer.copy(isRefreshing = true),
      "no-key" to CatalogNotice.NoKey,
      "limit-reached" to CatalogNotice.LimitReached,
      "refresh-offered" to offer,
      "refresh-failed" to offer.copy(hasFailed = true),
      "refresh-at-limit" to offer.copy(isLimitReached = true),
    )
    for ((name, notice) in notices) {
      for (isDark in listOf(false, true)) {
        for (fontScale in listOf(1f, 2f)) {
          test(notice, isDark, fontScale) {
            val image = onNodeWithTag(SCENE).captureToImage().toAwtImage()
            val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
            assertThat(colors.size).isGreaterThan(2)
            val file = "catalog-$name-${if (isDark) "dark" else "light"}-${fontScale.toInt()}x.png"
            ImageIO.write(image, "png", File("build/renders/$file").apply { parentFile.mkdirs() })
          }
        }
      }
    }
  }

  private fun test(
    notice: CatalogNotice,
    isDark: Boolean = false,
    fontScale: Float = 1f,
    hasSettings: Boolean = true,
    subject: CatalogNoticeSubject = CatalogNoticeSubject.Cards,
    block: ComposeUiTest.() -> Unit,
  ) = runDesktopComposeUiTest(width = 480, height = 800) {
    setContent {
      CompositionLocalProvider(
        LocalDensity provides Density(1f, fontScale),
        LocalDeviceFormats provides DeviceFormats("en-GB", December28, TimeZone.UTC),
      ) {
        DeckBoxTheme(useDarkColors = isDark) {
          Surface(Modifier.testTag(SCENE)) {
            Box(Modifier.padding(16.dp).width(400.dp)) {
              CatalogNotice(
                notice = notice,
                onOpenSettings = if (hasSettings) ({ events += "settings" }) else null,
                onRefresh = { events += "refresh" },
                subject = subject,
              )
            }
          }
        }
      }
    }
    block()
  }

  private object December28 : Clock {
    override fun now(): Instant = Instant.parse("2026-12-28T12:00:00Z")
  }
}

private const val SCENE = "scene"
private const val WorksWithoutIt = "Your decks and collection work without it."
private const val UsesYourKey =
  "The desktop app uses your own Scrydex key. Your decks and collection work without one."

private val isAnnounced = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
