package app.deckbox.db.catalog

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.nio.file.Files
import java.util.Properties

/** Host tests have no Android SQLite, so this stands in for [AndroidCatalogFiles] with the JDBC driver. */
actual class TestCatalogFiles : CatalogFiles {
  private val root = Files.createTempDirectory("catalog-test").toFile()

  actual override fun names(): List<String> = root.list().orEmpty().toList()

  actual override fun delete(name: String) =
    listOf("-wal", "-shm", "-journal", "").forEach { File(root, name + it).delete() }

  actual override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver = JdbcSqliteDriver(
    url = "jdbc:sqlite:${File(root, name).absolutePath}",
    properties = Properties().apply {
      put("foreign_keys", "true")
      put("journal_mode", "WAL")
    },
    schema = schema,
  )

  actual fun cleanUp() {
    root.deleteRecursively()
  }
}
