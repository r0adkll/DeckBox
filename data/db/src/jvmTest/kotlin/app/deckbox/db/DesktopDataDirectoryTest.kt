package app.deckbox.db

import assertk.assertThat
import assertk.assertions.isEqualTo
import java.io.File
import kotlin.test.Test

class DesktopDataDirectoryTest {

  private val home = File("home").absolutePath
  private val custom = File("custom").absolutePath

  @Test
  fun macOsUsesApplicationSupport() {
    assertThat(directory("Mac OS X")).isEqualTo(File(home, "Library/Application Support/DeckBox"))
  }

  @Test
  fun windowsUsesAppData() {
    assertThat(directory("Windows 11", "APPDATA" to custom)).isEqualTo(File(custom, "DeckBox"))
    assertThat(directory("Windows 11")).isEqualTo(File(home, "AppData/Roaming/DeckBox"))
  }

  @Test
  fun linuxUsesXdgDataHome() {
    assertThat(directory("Linux", "XDG_DATA_HOME" to custom)).isEqualTo(File(custom, "DeckBox"))
  }

  @Test
  fun linuxIgnoresAnUnsetEmptyOrRelativeXdgDataHome() {
    val fallback = File(home, ".local/share/DeckBox")

    assertThat(directory("Linux")).isEqualTo(fallback)
    assertThat(directory("Linux", "XDG_DATA_HOME" to "")).isEqualTo(fallback)
    assertThat(directory("Linux", "XDG_DATA_HOME" to "relative")).isEqualTo(fallback)
  }

  private fun directory(osName: String, vararg env: Pair<String, String>): File =
    desktopDataDirectory(osName, home, env.toMap()::get)
}
