package app.deckbox.features.settings.ui

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.LocalWindowSizeClass
import app.deckbox.common.compose.format.DeviceFormats
import app.deckbox.common.compose.format.LocalDeviceFormats
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.features.settings.api.ThemeMode
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.network.direct.CreditUsage
import app.deckbox.network.direct.DirectUsage
import app.deckbox.network.direct.KeyCheck
import app.deckbox.network.direct.KeyCheck.FailureReason
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import assertk.assertThat
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** Writes every status to `build/renders`, to compare with the figures in `docs/design/assets/0005`. */
@OptIn(ExperimentalTestApi::class, ExperimentalMaterial3WindowSizeClassApi::class)
class ScrydexPaneRenderTest {

  private val works = KeyCheck.Valid(CreditUsage(used = 1_240, total = 5_000), Instant.parse("2026-12-28T14:02:00Z"))
  private val unreadable = ScrydexKeyState.Unreadable(SecretStorageKind.MacKeychain, canRetry = true)

  @Test
  fun everyStatus() {
    val states = mapOf(
      "no-key" to info(ScrydexKeyState.NoKey),
      "saving" to info(ScrydexKeyState.NoKey).copy(saving = true),
      "checking" to saved(KeyCheck.Checking),
      "works" to saved(works),
      "works-yesterday" to saved(works.copy(checkedAt = Instant.parse("2026-12-27T14:02:00Z"))),
      "past-plan" to saved(works.copy(usage = CreditUsage(used = 5_310, total = 5_000))),
      "not-accepted" to saved(KeyCheck.NotAccepted),
      "cap-reached" to saved(KeyCheck.CreditCapReached),
      "failed" to saved(KeyCheck.Failed(FailureReason.Network)),
      "failed-daily-limit" to saved(KeyCheck.Failed(FailureReason.DailyLimit))
        .copy(usage = DirectUsage(spentToday = 150, limit = 150)),
      "not-checked" to saved(KeyCheck.NotChecked),
      "this-run-only" to saved(works, SecretStorageKind.ThisRunOnly),
      "unreadable-retry" to info(unreadable),
      "retry-failed" to info(unreadable).copy(retryFailed = true),
      "unreadable-damaged" to info(unreadable.copy(canRetry = false)),
      "not-deleted" to info(ScrydexKeyState.NoKey).copy(notDeletedFrom = SecretStorageKind.MacKeychain),
      "no-limit" to saved(works).copy(usage = DirectUsage(spentToday = 37, limit = null)),
    )
    for ((name, info) in states) render(name, info)
  }

  @Test
  fun theFields() {
    render("replacing", saved(works)) {
      onNodeWithText("Replace key").performClick()
      onNode(hasSetTextAction() and hasText("API key")).performTextInput("fake-api-key")
    }
    render("replacing-not-accepted", saved(KeyCheck.NotAccepted)) { onNodeWithText("Replace key").performClick() }
    render("blank-fields", info(ScrydexKeyState.NoKey).copy(missingFields = CredentialField.entries.toSet())) {
      onNodeWithText("Save and check").performClick()
    }
  }

  @Test
  fun theRemovalIsConfirmed() {
    render("confirm-remove", saved(works), DpSize(600.dp, 800.dp)) { onNodeWithText("Remove key").performClick() }
    render("desktop-confirm-remove", saved(works), DpSize(1080.dp, 800.dp)) {
      onNodeWithText("Remove key").performClick()
    }
  }

  @Test
  fun besideTheList() = render("desktop", saved(works), DpSize(1080.dp, 1150.dp))

  private fun saved(check: KeyCheck, storage: SecretStorageKind = SecretStorageKind.MacKeychain) =
    info(ScrydexKeyState.Saved("4f2a", check, storage))

  private fun info(key: ScrydexKeyState) = ScrydexSettingsInfo(key, DirectUsage(spentToday = 37, limit = 150))

  private fun render(
    name: String,
    info: ScrydexSettingsInfo,
    size: DpSize = DpSize(600.dp, 1500.dp),
    prepare: ComposeUiTest.() -> Unit = {},
  ) {
    for (isDark in listOf(false, true)) {
      for (fontScale in listOf(1, 2)) {
        val scene = size.copy(height = size.height * fontScale)
        runDesktopComposeUiTest(width = scene.width.value.toInt(), height = scene.height.value.toInt()) {
          setPane(info, scene, isDark, fontScale.toFloat())
          prepare()
          waitForIdle()

          // Of the whole scene, since a dialog is not part of the pane
          val image = captureToImage().toAwtImage()
          val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
          assertThat(colors.size).isGreaterThan(2)
          val file = "scrydex-$name-${if (isDark) "dark" else "light"}-${fontScale}x.png"
          ImageIO.write(image, "png", File("build/renders/$file").apply { parentFile.mkdirs() })
        }
      }
    }
  }

  private fun ComposeUiTest.setPane(info: ScrydexSettingsInfo, size: DpSize, isDark: Boolean, fontScale: Float) =
    setContent {
      CompositionLocalProvider(
        LocalDensity provides Density(1f, fontScale),
        LocalDeviceFormats provides DeviceFormats("en-GB", December28, TimeZone.UTC),
        LocalWindowSizeClass provides WindowSizeClass.calculateFromSize(size),
      ) {
        DeckBoxTheme(useDarkColors = isDark) {
          Surface(Modifier.testTag(SCENE).requiredSize(size)) {
            SettingsUi(
              screen = SettingsScreen(SettingsScreen.Page.Scrydex),
              state = SettingsUiState(
                panes = SettingsPanes().availableIn(ScrydexCapabilities),
                applicationInfo = testApplicationInfo,
                games = GamesSettingsInfo(games = emptyList(), cardTextMode = null),
                appearance = AppearanceSettingsInfo(ThemeMode.Dark, useDynamicColors = null),
                scrydex = info,
                eventSink = {},
              ),
            )
          }
        }
      }
    }

  private object December28 : Clock {
    override fun now(): Instant = Instant.parse("2026-12-28T18:00:00Z")
  }
}

private const val SCENE = "scene"
