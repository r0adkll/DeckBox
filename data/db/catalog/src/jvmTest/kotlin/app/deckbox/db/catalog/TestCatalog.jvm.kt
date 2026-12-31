package app.deckbox.db.catalog

import java.io.File
import java.nio.file.Files

actual class TestCatalogFiles private constructor(private val root: File) :
  CatalogFiles by DesktopCatalogFiles(File(root, "DeckBox")) {

  actual constructor() : this(Files.createTempDirectory("catalog-test").toFile())

  actual fun cleanUp() {
    root.deleteRecursively()
  }
}
