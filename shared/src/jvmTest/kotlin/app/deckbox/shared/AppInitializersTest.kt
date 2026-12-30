package app.deckbox.shared

import app.deckbox.common.compose.imageloading.CoilAppInitializer
import assertk.assertThat
import assertk.assertions.isEqualTo
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import okio.Path.Companion.toOkioPath

class AppInitializersTest {

  private val directory = Files.createTempDirectory("deckbox-initializers-test").toFile()

  @OptIn(DelicateCoilApi::class)
  @AfterTest
  fun tearDown() {
    SingletonImageLoader.reset()
    directory.deleteRecursively()
  }

  @Test
  fun initializeConfiguresTheSingletonImageLoader() {
    val images = File(directory, "images")
    initializeDesktopApp(databaseFile = File(directory, "deckbox.db"), imageCacheDirectory = images)

    val diskCache = SingletonImageLoader.get(PlatformContext.INSTANCE).diskCache

    assertThat(diskCache?.directory).isEqualTo(images.toOkioPath())
    assertThat(diskCache?.maxSize).isEqualTo(CoilAppInitializer.DISK_CACHE_BYTES)
  }
}
