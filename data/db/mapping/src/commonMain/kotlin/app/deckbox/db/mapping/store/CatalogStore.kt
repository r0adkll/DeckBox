package app.deckbox.db.mapping.store

import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transform
import org.mobilenativefoundation.store.store5.Fetcher
import org.mobilenativefoundation.store.store5.FetcherResult
import org.mobilenativefoundation.store.store5.SourceOfTruth
import org.mobilenativefoundation.store.store5.StoreBuilder
import org.mobilenativefoundation.store.store5.StoreReadRequest
import org.mobilenativefoundation.store.store5.StoreReadResponse

/**
 * A Store over the catalog database, with the one loading rule every kind of catalog data follows. Design 0001,
 * section 8, and design 0002, "Direct mode".
 *
 * What is not stored is fetched when it is observed. What is stored is shown as it is, and fetched again behind it only
 * if [refetches] says so. Calls that overlap for one key share a request. There is no memory cache, so that a cleared
 * database is never papered over.
 *
 * @param scope runs the requests. A request ends when nothing waits for it any more.
 * @param read the stored value, or null when it has to be fetched
 */
class CatalogStore<Key : Any, Response : Any, Value : Any>(
  scope: CoroutineScope,
  fetch: suspend (Key) -> Result<Response>,
  private val read: (Key) -> Flow<Value?>,
  write: suspend (Key, Response) -> Unit,
  private val refetches: (Value) -> Boolean,
) {

  private val store = StoreBuilder
    .from(
      fetcher = Fetcher.ofResult { key: Key ->
        fetch(key).fold(
          onSuccess = { FetcherResult.Data(it) },
          onFailure = { FetcherResult.Error.Exception(it) },
        )
      },
      sourceOfTruth = SourceOfTruth.of(reader = read, writer = write),
    )
    .scope(scope)
    .disableCache()
    .build()

  /**
   * The stored value and its changes.
   *
   * Fails with the request's own error if there is no value to show. An error behind a value is logged and otherwise
   * silent, because the value's age already says how old it is (design 0004, section 2).
   */
  fun observe(key: Key): Flow<Value> = flow {
    val refresh = read(key).first()?.let(refetches) ?: false
    var hasValue = false
    val values = store.stream(StoreReadRequest.cached(key, refresh)).transform { response ->
      when (response) {
        is StoreReadResponse.Data -> {
          val value = response.dataOrNull()
          if (value != null) {
            hasValue = true
            emit(value)
          } else if (!hasValue) {
            throw UnreadableResponseException(key)
          }
        }
        is StoreReadResponse.Error -> {
          if (!hasValue) response.throwIfError()
          bark("CatalogStore", LogPriority.WARN) { "Could not refresh $key: ${response.errorMessageOrNull()}" }
        }
        is StoreReadResponse.Loading, is StoreReadResponse.NoNewData -> Unit
      }
    }
    emitAll(values)
  }.distinctUntilChanged()

  /** Fetches [key] however fresh it is. A failure is the request's own error, and what is stored stays. */
  suspend fun refresh(key: Key): Result<Unit> {
    val response = store.stream(StoreReadRequest.fresh(key))
      .first { it is StoreReadResponse.Data || it is StoreReadResponse.Error }
    return when {
      response is StoreReadResponse.Error.Exception -> Result.failure(response.error)
      response.dataOrNull() != null -> Result.success(Unit)
      else -> Result.failure(UnreadableResponseException(key))
    }
  }
}

/** The response was stored, and the value asked for is still not in the database: it was for something else. */
class UnreadableResponseException(key: Any) : IllegalStateException("The response for $key does not contain it")
