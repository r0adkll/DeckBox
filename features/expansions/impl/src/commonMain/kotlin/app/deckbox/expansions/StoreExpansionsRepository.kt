package app.deckbox.expansions

import app.deckbox.core.di.AppScope
import app.deckbox.core.logging.bark
import app.deckbox.core.model.Expansion
import app.deckbox.expansions.db.ExpansionsDao
import app.deckbox.network.PokemonTcgApi
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.transform
import org.mobilenativefoundation.store.store5.Fetcher
import org.mobilenativefoundation.store.store5.FetcherResult
import org.mobilenativefoundation.store.store5.SourceOfTruth
import org.mobilenativefoundation.store.store5.StoreBuilder
import org.mobilenativefoundation.store.store5.StoreReadRequest
import org.mobilenativefoundation.store.store5.StoreReadResponse
import org.mobilenativefoundation.store.store5.impl.extensions.get

@SingleIn(AppScope::class)
@Inject
@ContributesBinding(AppScope::class)
class StoreExpansionsRepository(
  private val expansionsDao: ExpansionsDao,
  api: PokemonTcgApi,
) : ExpansionsRepository {

  private val store = StoreBuilder
    .from(
      fetcher = ExpansionFetcher(api),
      sourceOfTruth = ExpansionSourceOfTruth(expansionsDao),
    )
    .build()

  override suspend fun getExpansion(id: String): Expansion {
    val response = store.get(ExpansionKey.ById(id)) as ExpansionResponse.Single
    return response.expansion
  }

  override suspend fun getExpansions(): List<Expansion> {
    val response = store.get(ExpansionKey.All) as ExpansionResponse.All
    return response.expansions
  }

  override suspend fun getExpansions(ptcgCodes: Set<String>): List<Expansion> {
    if (ptcgCodes.isEmpty()) return emptyList()
    val response = store.get(ExpansionKey.ByPtcgCodes(ptcgCodes)) as ExpansionResponse.All
    return response.expansions
  }

  override fun observeExpansions(): Flow<List<Expansion>> {
    return store.stream(StoreReadRequest.cached(ExpansionKey.All, refresh = true))
      .transform { response ->
        bark { "${response.origin}, data: ${response.dataOrNull()}" }
        when (response) {
          is StoreReadResponse.Data -> emit((response.value as ExpansionResponse.All).expansions)
          // The fetch can fail before the saved expansions are read, so check for them before giving up
          is StoreReadResponse.Error -> if (expansionsDao.getExpansions().isEmpty()) response.throwIfError()
          else -> Unit
        }
      }
  }
}

class ExpansionFetcher(
  private val api: PokemonTcgApi,
) : Fetcher<ExpansionKey, ExpansionResponse> {
  override val name: String = "ExpansionFetcher"

  override fun invoke(key: ExpansionKey): Flow<FetcherResult<ExpansionResponse>> = flow {
    when (key) {
      is ExpansionKey.All -> api.getExpansions()
        .map { ExpansionResponse.All(it) }
        .asFetcherResult()
        .also { emit(it) }
      is ExpansionKey.ByPtcgCodes -> api.getExpansions(key.codes)
        .map { ExpansionResponse.All(it) }
        .asFetcherResult()
        .also { emit(it) }
      is ExpansionKey.ById -> api.getExpansion(key.id)
        .map { ExpansionResponse.Single(it) }
        .asFetcherResult()
        .also { emit(it) }
    }
  }

  override val fallback: Fetcher<ExpansionKey, ExpansionResponse>? = null
}

class ExpansionSourceOfTruth(
  private val expansionsDao: ExpansionsDao,
) : SourceOfTruth<ExpansionKey, ExpansionResponse, ExpansionResponse> {
  override suspend fun delete(key: ExpansionKey) {
    when (key) {
      ExpansionKey.All -> expansionsDao.deleteExpansions()
      is ExpansionKey.ById -> expansionsDao.deleteExpansion(key.id)
      is ExpansionKey.ByPtcgCodes -> Unit // Do nothing here
    }
  }

  override suspend fun deleteAll() {
    expansionsDao.deleteExpansions()
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  override fun reader(key: ExpansionKey): Flow<ExpansionResponse?> {
    return when (key) {
      ExpansionKey.All -> expansionsDao.observeExpansions()
        .map { ExpansionResponse.All(it) }
        .mapLatest {
          if (it.expansions.isEmpty()) null else it
        }
      is ExpansionKey.ById -> expansionsDao.observeExpansion(key.id)
        .onEach { bark { "Expansion Found($key): $it" } }
        .map { ExpansionResponse.Single(it) }
      is ExpansionKey.ByPtcgCodes -> expansionsDao.observeExpansions(key.codes)
        .map { ExpansionResponse.All(it) }
        .mapLatest {
          if (it.expansions.isEmpty()) null else it
        }
    }
  }

  override suspend fun write(key: ExpansionKey, value: ExpansionResponse) {
    when (value) {
      is ExpansionResponse.All -> expansionsDao.insertExpansions(value.expansions)
      is ExpansionResponse.Single -> expansionsDao.insertExpansions(listOf(value.expansion))
    }
  }
}

fun <T : Any> Result<T>.asFetcherResult(): FetcherResult<T> = when {
  isSuccess -> FetcherResult.Data(this.getOrThrow())
  else -> this.exceptionOrNull()?.let { FetcherResult.Error.Exception(it) } as? FetcherResult<T>
    ?: FetcherResult.Error.Message("Unable to fetch expansions") as FetcherResult<T>
}

sealed interface ExpansionKey {
  data object All : ExpansionKey
  data class ById(val id: String) : ExpansionKey
  data class ByPtcgCodes(val codes: Set<String>) : ExpansionKey
}

sealed interface ExpansionResponse {
  data class All(val expansions: List<Expansion>) : ExpansionResponse
  data class Single(val expansion: Expansion) : ExpansionResponse
}
