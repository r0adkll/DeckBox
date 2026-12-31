package app.deckbox.shared

import app.deckbox.common.compose.imageloading.CoilAppInitializer
import app.deckbox.core.app.AppInitializer
import app.deckbox.core.session.UserSession
import app.deckbox.features.settings.test.FakeSessionSettings
import app.deckbox.shared.di.UserComponent
import app.deckbox.shared.di.UserComponentManager
import app.deckbox.shared.initializer.AppInitializers
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import java.io.File
import java.nio.file.Files
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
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

  @Test
  fun initializersRunFromTheHighestPriorityToTheLowest() {
    val order = mutableListOf<String>()
    fun initializer(name: String, priority: Int) = object : AppInitializer {
      override val priority = priority
      override fun onInitialize() {
        order += name
      }
    }

    AppInitializers(
      userComponentManager = UserComponentManager(FakeUserComponentFactory),
      sessionSettings = FakeSessionSettings(),
      initializers = setOf(
        initializer("lowest", AppInitializer.LOWEST_PRIORITY),
        initializer("highest", AppInitializer.HIGHEST_PRIORITY),
        initializer("default", AppInitializer.DEFAULT_PRIORITY),
      ),
    ).initialize()

    assertThat(order).containsExactly("highest", "default", "lowest")
  }

  @Test
  fun theSessionIdIsTheSameAfterARestart() {
    fun launch(): String? {
      initializeDesktopApp(File(directory, "deckbox.db"), imageCacheDirectory = File(directory, "images"))
      return Preferences.userRoot().node("app.deckbox").get("anonymous_session_id", null)
    }

    val first = launch()

    assertThat(first).isNotNull().isNotEmpty()
    assertThat(launch()).isEqualTo(first)
  }

  @Test
  fun replacingASessionCancelsItsCoroutineScope() {
    val created = mutableListOf<UserComponent>()
    val manager = UserComponentManager(
      object : UserComponent.Factory {
        override fun create(userSession: UserSession) =
          FakeUserComponentFactory.create(userSession).also(created::add)
      },
    )

    manager.create(UserSession.Anonymous(id = "one"))
    manager.create(UserSession.Anonymous(id = "two"))

    assertThat(created.map { it.coroutineScope.isActive }).containsExactly(false, true)
  }

  private object FakeUserComponentFactory : UserComponent.Factory {
    override fun create(userSession: UserSession) = object : UserComponent {
      override val currentUserSession = userSession
      override val coroutineScope = CoroutineScope(Job())
    }
  }
}
