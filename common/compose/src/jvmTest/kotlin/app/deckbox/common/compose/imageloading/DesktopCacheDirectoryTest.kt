package app.deckbox.common.compose.imageloading

import assertk.assertThat
import assertk.assertions.isEqualTo
import java.io.File
import kotlin.test.Test

class DesktopCacheDirectoryTest {

  private val home = File("home").absolutePath
  private val custom = File("custom").absolutePath

  @Test
  fun macOsUsesCaches() {
    assertThat(directory("Mac OS X")).isEqualTo(File(home, "Library/Caches/DeckBox"))
  }

  @Test
  fun windowsUsesLocalAppData() {
    assertThat(directory("Windows 11", "LOCALAPPDATA" to custom)).isEqualTo(File(custom, "DeckBox"))
    assertThat(directory("Windows 11")).isEqualTo(File(home, "AppData/Local/DeckBox"))
  }

  @Test
  fun linuxUsesXdgCacheHome() {
    assertThat(directory("Linux", "XDG_CACHE_HOME" to custom)).isEqualTo(File(custom, "DeckBox"))
  }

  @Test
  fun linuxIgnoresAnUnsetEmptyOrRelativeXdgCacheHome() {
    val fallback = File(home, ".cache/DeckBox")

    assertThat(directory("Linux")).isEqualTo(fallback)
    assertThat(directory("Linux", "XDG_CACHE_HOME" to "")).isEqualTo(fallback)
    assertThat(directory("Linux", "XDG_CACHE_HOME" to "relative")).isEqualTo(fallback)
  }

  private fun directory(osName: String, vararg env: Pair<String, String>): File =
    desktopCacheDirectory(osName, home, env.toMap()::get)
}
