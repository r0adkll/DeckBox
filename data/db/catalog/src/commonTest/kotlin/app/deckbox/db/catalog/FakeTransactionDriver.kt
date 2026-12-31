package app.deckbox.db.catalog

import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement

/** A driver that can only start a transaction. */
internal class FakeTransactionDriver : SqlDriver {
  private var transaction: Transacter.Transaction? = null

  override fun newTransaction(): QueryResult<Transacter.Transaction> {
    val new = object : Transacter.Transaction() {
      override val enclosingTransaction: Transacter.Transaction? = null
      override fun endTransaction(successful: Boolean): QueryResult<Unit> = QueryResult.Unit
    }
    transaction = new
    return QueryResult.Value(new)
  }

  override fun currentTransaction(): Transacter.Transaction? = transaction
  override fun close() = Unit

  override fun <R> executeQuery(
    identifier: Int?,
    sql: String,
    mapper: (SqlCursor) -> QueryResult<R>,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<R> = error("Not supported")

  override fun execute(
    identifier: Int?,
    sql: String,
    parameters: Int,
    binders: (SqlPreparedStatement.() -> Unit)?,
  ): QueryResult<Long> = error("Not supported")

  override fun addListener(vararg queryKeys: String, listener: Query.Listener) = Unit
  override fun removeListener(vararg queryKeys: String, listener: Query.Listener) = Unit
  override fun notifyListeners(vararg queryKeys: String) = Unit
}
