package app.deckbox.common.test.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import co.touchlab.sqliter.DatabaseConfiguration
import co.touchlab.sqliter.interop.Logger

actual fun createTestDriver(
  schema: SqlSchema<QueryResult.Value<Unit>>,
  name: String,
  foreignKeys: Boolean,
): SqlDriver {
  return NativeSqliteDriver(
    schema = schema,
    name = name,
    onConfiguration = {
      it.copy(
        inMemory = true,
        // SQLiter prints every SQL error by default. Tests that expect one would interleave that with
        // the test runner's output, which intermittently crashes Gradle's test output handling.
        loggingConfig = DatabaseConfiguration.Logging(logger = SilentLogger),
        extendedConfig = it.extendedConfig.copy(foreignKeyConstraints = foreignKeys),
      )
    },
  )
}

private object SilentLogger : Logger {
  override val vActive: Boolean = false
  override val eActive: Boolean = false
  override fun trace(message: String) = Unit
  override fun vWrite(message: String) = Unit
  override fun eWrite(message: String, exception: Throwable?) = Unit
}
