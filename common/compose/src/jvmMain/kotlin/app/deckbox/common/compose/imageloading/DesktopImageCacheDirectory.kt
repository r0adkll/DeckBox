package app.deckbox.common.compose.imageloading

import java.io.File
import okio.Path.Companion.toOkioPath

/** The image cache in the current user's cache directory. */
fun desktopImageCacheDirectory(): ImageCacheDirectory =
  ImageCacheDirectory(File(desktopCacheDirectory(), "images").toOkioPath())

/**
 * DeckBox's directory under the operating system's per-user cache directory:
 *
 * - macOS: `~/Library/Caches/DeckBox`
 * - Windows: `%LOCALAPPDATA%\DeckBox`
 * - Linux and others: `$XDG_CACHE_HOME/DeckBox`, or `~/.cache/DeckBox`
 */
internal fun desktopCacheDirectory(
  osName: String = System.getProperty("os.name"),
  userHome: String = System.getProperty("user.home"),
  env: (String) -> String? = System::getenv,
): File {
  // The XDG spec says to ignore a relative path. An empty or relative LOCALAPPDATA is no more usable.
  fun absoluteEnv(name: String): File? = env(name)?.let(::File)?.takeIf { it.isAbsolute }

  val os = osName.lowercase()
  val base = when {
    os.startsWith("mac") -> File(userHome, "Library/Caches")
    os.startsWith("windows") -> absoluteEnv("LOCALAPPDATA") ?: File(userHome, "AppData/Local")
    else -> absoluteEnv("XDG_CACHE_HOME") ?: File(userHome, ".cache")
  }
  return File(base, "DeckBox")
}
