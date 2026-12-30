package app.deckbox.common.compose.imageloading

import app.deckbox.core.app.AppInitializer
import app.deckbox.core.di.MergeAppScope
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor2.KtorNetworkFetcherFactory
import coil3.util.Logger
import com.r0adkll.kotlininject.merge.annotations.ContributesMultibinding
import me.tatarka.inject.annotations.Inject
import okio.FileSystem

/** Configures the singleton [ImageLoader] that every image in the app is loaded with. */
@ContributesMultibinding(MergeAppScope::class)
@Inject
class CoilAppInitializer : AppInitializer {

  override fun onInitialize() {
    SingletonImageLoader.setSafe { context ->
      ImageLoader.Builder(context)
        .logger(CoilLogger)
        .memoryCache {
          MemoryCache.Builder()
            .maxSizePercent(context, MEMORY_CACHE_PERCENT)
            .build()
        }
        .diskCache {
          DiskCache.Builder()
            // The app's own cache directory on Android and its sandbox on iOS.
            .directory(FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "deckbox_image_cache")
            .maxSizeBytes(DISK_CACHE_BYTES)
            .build()
        }
        .components {
          // Not the API's HttpClient: its HttpCache plugin would hold every image in memory a second time.
          add(KtorNetworkFetcherFactory())
        }
        .build()
    }
  }

  companion object {
    private const val MEMORY_CACHE_PERCENT = 0.25
    const val DISK_CACHE_BYTES = 250L * 1024L * 1024L // 250 MB
  }
}

private object CoilLogger : Logger {
  override var minLevel: Logger.Level = Logger.Level.Warn

  override fun log(tag: String, level: Logger.Level, message: String?, throwable: Throwable?) {
    bark(
      tag = tag,
      priority = when (level) {
        Logger.Level.Verbose -> LogPriority.VERBOSE
        Logger.Level.Debug -> LogPriority.DEBUG
        Logger.Level.Info -> LogPriority.INFO
        Logger.Level.Warn -> LogPriority.WARN
        Logger.Level.Error -> LogPriority.ERROR
      },
      throwable = throwable,
    ) {
      message.orEmpty()
    }
  }
}
