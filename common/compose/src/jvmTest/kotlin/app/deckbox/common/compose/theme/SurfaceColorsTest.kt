package app.deckbox.common.compose.theme

import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isGreaterThan
import assertk.assertions.isLessThan
import kotlin.test.Test

/** What dialogs, sheets, menus and bars are drawn on. Material's own are purple where a theme does not set them. */
class SurfaceColorsTest {

  private val schemes = mapOf("light" to DeckBoxLightColors, "dark" to DeckBoxDarkColors)

  @Test
  fun everySurfaceIsAsNeutralAsTheSurfaceItself() = forEachSurface { name, color, _ ->
    assertThat(color.tint, name).isLessThan(6.5f / 255f)
  }

  @Test
  fun textIsReadableOnEverySurface() = forEachSurface { name, color, scheme ->
    assertThat(contrast(color, scheme.onSurface), name).isGreaterThan(4.5f)
    assertThat(contrast(color, scheme.onSurfaceVariant), name).isGreaterThan(4.5f)
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun aDialogUsesTheSurfaceOfTheTheme() {
    for ((name, scheme) in schemes) {
      runDesktopComposeUiTest {
        var container = Color.Unspecified
        setContent {
          DeckBoxTheme(useDarkColors = name == "dark") { container = AlertDialogDefaults.containerColor }
        }
        assertThat(container, name).isEqualTo(scheme.surfaceContainerHigh)
      }
    }
  }

  private fun forEachSurface(check: (name: String, color: Color, scheme: ColorScheme) -> Unit) {
    for ((theme, scheme) in schemes) {
      mapOf(
        "surface" to scheme.surface,
        "surfaceDim" to scheme.surfaceDim,
        "surfaceBright" to scheme.surfaceBright,
        "surfaceContainerLowest" to scheme.surfaceContainerLowest,
        "surfaceContainerLow" to scheme.surfaceContainerLow,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh,
        "surfaceContainerHighest" to scheme.surfaceContainerHighest,
      ).forEach { (role, color) -> check("$theme $role", color, scheme) }
    }
  }

  /** The distance between the strongest and the weakest channel: 0 is grey. Material's light dialog has 10 of 255. */
  private val Color.tint: Float get() = maxOf(red, green, blue) - minOf(red, green, blue)

  private fun contrast(a: Color, b: Color): Float {
    val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
    return (light + 0.05f) / (dark + 0.05f)
  }
}
