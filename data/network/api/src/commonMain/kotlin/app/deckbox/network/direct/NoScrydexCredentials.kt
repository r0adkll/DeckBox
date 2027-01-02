package app.deckbox.network.direct

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Never has a key and keeps none. For app graphs that do not link direct mode. */
object NoScrydexCredentials : ScrydexCredentialStore {

  override val acceptsKeys: Boolean = false

  private val state = MutableStateFlow<ScrydexKeyState>(ScrydexKeyState.NoKey).asStateFlow()

  override fun observe(): StateFlow<ScrydexKeyState> = state

  override val saves: StateFlow<Int> = MutableStateFlow(0)

  override suspend fun credentials(): ScrydexCredentials? = null

  override suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState = ScrydexKeyState.NoKey

  override suspend fun check(): ScrydexKeyState = ScrydexKeyState.NoKey

  override suspend fun retryRead(): ScrydexKeyState = ScrydexKeyState.NoKey

  override suspend fun remove() = Unit
}
