package app.deckbox.db.catalog

import android.app.Application
import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.deckbox.core.di.AppScope
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import java.io.IOException

actual interface CatalogDatabasePlatformComponent {

  @SingleIn(AppScope::class)
  @Provides
  fun provideAndroidCatalogFiles(application: Application): CatalogFiles = AndroidCatalogFiles(application)
}

internal class AndroidCatalogFiles(private val context: Context) : CatalogFiles {

  override fun names(): List<String> = context.databaseList().toList()

  override fun delete(name: String) {
    context.deleteDatabase(name)
    if (context.getDatabasePath(name).exists()) throw IOException("Could not delete $name")
  }

  override fun open(name: String, schema: SqlSchema<QueryResult.Value<Unit>>): SqlDriver = AndroidSqliteDriver(
    schema = schema,
    context = context,
    name = name,
    callback = object : AndroidSqliteDriver.Callback(schema) {
      override fun onConfigure(db: SupportSQLiteDatabase) {
        db.enableWriteAheadLogging()
        db.setForeignKeyConstraintsEnabled(true)
      }
    },
  )
}
