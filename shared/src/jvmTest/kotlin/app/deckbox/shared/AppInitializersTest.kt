package app.deckbox.shared

import app.deckbox.common.compose.imageloading.CoilAppInitializer
import assertk.assertThat
import assertk.assertions.isEqualTo
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

class AppInitializersTest {

  @OptIn(DelicateCoilApi::class)
  @AfterTest
  fun tearDown() {
    SingletonImageLoader.reset()
  }

  @Test
  fun initializeConfiguresTheSingletonImageLoader() {
    // Never opened: the initializers do not use the database.
    initializeDesktopApp(databaseFile = File("unused.db"))

    val imageLoader = SingletonImageLoader.get(PlatformContext.INSTANCE)

    assertThat(imageLoader.diskCache?.maxSize).isEqualTo(CoilAppInitializer.DISK_CACHE_BYTES)
  }
}
