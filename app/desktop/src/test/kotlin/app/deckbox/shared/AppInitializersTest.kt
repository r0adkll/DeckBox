package app.deckbox.shared

import app.deckbox.common.compose.imageloading.CoilAppInitializer
import app.deckbox.core.app.AppInitializer
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.session.UserSession
import app.deckbox.features.cards.api.user.UserCardRepository
import app.deckbox.features.cards.test.user.FakeUserCardRepository
import app.deckbox.features.settings.test.FakeSessionSettings
import app.deckbox.shared.di.UserComponent
import app.deckbox.shared.di.UserComponentManager
import app.deckbox.shared.initializer.AppInitializers
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isTrue
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.prefs.Preferences
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers as CoroutineDispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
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
      userComponentManager = UserComponentManager(FakeUserComponentFactory, Dispatchers),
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
      Dispatchers,
    )

    manager.create(UserSession.Anonymous(id = "one"))
    manager.create(UserSession.Anonymous(id = "two"))

    assertThat(created.map { it.coroutineScope.isActive }).containsExactly(false, true)
  }

  @Test
  fun aNewSessionLooksAfterTheUsersCardsWithoutHoldingUpTheStart() {
    val mainThread = Thread.currentThread()
    val createdOn = CompletableDeferred<Thread>()
    val cards = FakeUserCardRepository()
    val hold = CountDownLatch(1)
    val component = object : UserComponent {
      override val currentUserSession = UserSession.Anonymous(id = "one")
      override val coroutineScope = CoroutineScope(Job())
      override val userCards = lazy<UserCardRepository> {
        hold.await()
        createdOn.complete(Thread.currentThread())
        cards
      }
    }
    val manager = UserComponentManager(
      object : UserComponent.Factory {
        override fun create(userSession: UserSession) = component
      },
      Dispatchers,
    )

    // Returns although the repository cannot be created yet
    manager.create(component.currentUserSession)
    hold.countDown()

    runBlocking {
      assertThat(createdOn.await()).isNotEqualTo(mainThread)
      component.coroutineScope.coroutineContext.job.children.forEach { it.join() }
    }
    assertThat(cards.keepCurrentCalls).isEqualTo(1)
  }

  @Test
  fun aDatabaseThatCannotBeOpenedDoesNotStopTheApp() {
    val component = object : UserComponent {
      override val currentUserSession = UserSession.Anonymous(id = "one")
      override val coroutineScope = CoroutineScope(Job())
      override val userCards = lazy<UserCardRepository> { error("The file is newer than this build") }
    }
    val manager = UserComponentManager(
      object : UserComponent.Factory {
        override fun create(userSession: UserSession) = component
      },
      Dispatchers,
    )

    manager.create(component.currentUserSession)

    runBlocking { component.coroutineScope.coroutineContext.job.children.forEach { it.join() } }
    assertThat(component.coroutineScope.isActive).isTrue()
  }

  private object FakeUserComponentFactory : UserComponent.Factory {
    override fun create(userSession: UserSession) = object : UserComponent {
      override val currentUserSession = userSession
      override val coroutineScope = CoroutineScope(Job())
      override val userCards: Lazy<UserCardRepository> = lazyOf(FakeUserCardRepository())
    }
  }
}

private val Dispatchers = DispatcherProvider(
  io = CoroutineDispatchers.IO,
  databaseWrite = CoroutineDispatchers.IO,
  databaseRead = CoroutineDispatchers.IO,
  computation = CoroutineDispatchers.Default,
  main = CoroutineDispatchers.Main,
)
