package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.File
import java.nio.file.Files
import java.util.Properties

actual interface CatalogDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideDesktopCatalogFiles(directory: DesktopCatalogDirectory): CatalogFiles =
    DesktopCatalogFiles(directory.file)
}

/**
 * Where the desktop app keeps the catalog database: DeckBox's directory in the OS application-data directory. The
 * application component is given one, so that tests can point the graph at a temporary directory.
 */
data class DesktopCatalogDirectory(val file: File) {

  companion object {
    fun default(): DesktopCatalogDirectory = DesktopCatalogDirectory(desktopDataDirectory())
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

internal class DesktopCatalogFiles(private val directory: File) : CatalogFiles {

  override fun names(): List<String> = directory.list().orEmpty().toList()

  // The database goes last: without its journals it is still a database, and a journal alone is not
  override fun delete(name: String) = listOf("-wal", "-shm", "-journal", "").forEach { suffix ->
    Files.deleteIfExists(File(directory, name + suffix).toPath())
  }

  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver {
    Files.createDirectories(directory.absoluteFile.toPath())
    return JdbcSqliteDriver(
      url = "jdbc:sqlite:${File(directory, name).absolutePath}",
      // Applied to every connection. A file has one per thread, and WAL lets them read while one writes.
      properties = Properties().apply {
        put("foreign_keys", "true")
        put("journal_mode", "WAL")
      },
      schema = schema,
    )
  }
}
