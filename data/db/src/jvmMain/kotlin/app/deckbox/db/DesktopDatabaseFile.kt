package app.deckbox.db

import java.io.File

/**
 * Where the desktop app keeps its database. The application component is given one, so that tests can point the
 * graph at a temporary directory instead of the user's data.
 */
data class DesktopDatabaseFile(val file: File) {

  companion object {
    /** The database in the current user's application-data directory. */
    fun default(): DesktopDatabaseFile = DesktopDatabaseFile(File(desktopDataDirectory(), "deckbox.db"))
  }
}

/**
 * DeckBox's directory under the operating system's application-data directory:
 *
 * - macOS: `~/Library/Application Support/DeckBox`
 * - Windows: `%APPDATA%\DeckBox`
 * - Linux and others: `$XDG_DATA_HOME/DeckBox`, or `~/.local/share/DeckBox`
 */
internal fun desktopDataDirectory(
  osName: String = System.getProperty("os.name"),
  userHome: String = System.getProperty("user.home"),
  env: (String) -> String? = System::getenv,
): File {
  // The XDG spec says to ignore a relative path. An empty or relative APPDATA is no more usable.
  fun absoluteEnv(name: String): File? = env(name)?.let(::File)?.takeIf { it.isAbsolute }

  val os = osName.lowercase()
  val base = when {
    os.startsWith("mac") -> File(userHome, "Library/Application Support")
    os.startsWith("windows") -> absoluteEnv("APPDATA") ?: File(userHome, "AppData/Roaming")
    else -> absoluteEnv("XDG_DATA_HOME") ?: File(userHome, ".local/share")
  }
  return File(base, "DeckBox")
}
