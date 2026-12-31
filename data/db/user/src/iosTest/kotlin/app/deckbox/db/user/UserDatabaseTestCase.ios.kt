package app.deckbox.db.user

import app.cash.sqldelight.db.SqlDriver
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.interop.Logger
import kotlin.test.AfterTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

actual abstract class UserDatabaseTestCase {
  private val directory = NSTemporaryDirectory() + "deckbox-user-db-" + NSUUID().UUIDString

  init {
    NSFileManager.defaultManager.createDirectoryAtPath(directory, true, null, null)
  }

  actual fun openDriver(): SqlDriver = openUserDatabase("user-test.db") {
    it.copy(
      extendedConfig = it.extendedConfig.copy(basePath = directory),
      loggingConfig = DatabaseConfiguration.Logging(logger = SilentLogger),
    )
  }

  @AfterTest
  fun deleteFiles() {
    NSFileManager.defaultManager.removeItemAtPath(directory, null)
  }
}

/** SQLiter prints SQL errors by default, and output from tests that expect one can crash Gradle's test handling. */
private object SilentLogger : Logger {
  override val vActive: Boolean = false
  override val eActive: Boolean = false
  override fun trace(message: String) = Unit
  override fun vWrite(message: String) = Unit
  override fun eWrite(message: String, exception: Throwable?) = Unit
}
