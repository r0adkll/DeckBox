package app.deckbox.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.ui.SettingsUiEvent.ScrydexEvent
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import app.deckbox.network.direct.ScrydexKeyNotDeletedException
import app.deckbox.network.direct.ScrydexKeyState
import app.deckbox.network.direct.SecretStorageKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The part of [SettingsPresenter] behind the Scrydex pane. Design 0005, sections 4 and 5. */
@Stable
internal class ScrydexConnection(
  private val credentialStore: ScrydexCredentialStore,
  private val directModeUsage: DirectModeUsage,
  private val scope: CoroutineScope,
) {
  // So that the first frame does not show another state
  private val firstKey = credentialStore.observe().value
  private val firstUsage = directModeUsage.observe().value

  private var runningSaves by mutableIntStateOf(0)
  private var missingFields by mutableStateOf(emptySet<CredentialField>())
  private var notDeletedFrom by mutableStateOf<SecretStorageKind?>(null)

  private var retryFailed by mutableStateOf(false)

  /** A check costs a credit and a read can make the system prompt, so a second click must not repeat one. */
  private var question: Job? = null

  @Composable
  fun info(shownPage: ShownPage): ScrydexSettingsInfo {
    val key by shownPage.collectWhileShown(SettingsScreen.Page.Scrydex, firstKey) { credentialStore.observe() }
    val usage by shownPage.collectWhileShown(SettingsScreen.Page.Scrydex, firstUsage) { directModeUsage.observe() }
    LaunchedEffect(key) { retryFailed = false }
    return ScrydexSettingsInfo(
      key = key,
      usage = usage,
      saving = runningSaves > 0,
      missingFields = missingFields,
      notDeletedFrom = notDeletedFrom,
      retryFailed = retryFailed,
    )
  }

  fun save(event: ScrydexEvent.Save) {
    val credentials = event.credentials
    missingFields = buildSet {
      if (credentials.teamId.isBlank()) add(CredentialField.TeamId)
      if (credentials.apiKey.isBlank()) add(CredentialField.ApiKey)
    }
    if (missingFields.isNotEmpty()) return

    notDeletedFrom = null
    retryFailed = false
    runningSaves++
    scope.launch {
      try {
        credentialStore.save(credentials)
      } finally {
        runningSaves--
      }
    }
  }

  fun checkAgain() = ask { credentialStore.check() }

  fun tryAgain() = ask {
    retryFailed = false
    val before = credentialStore.observe().value
    // Another state has its own text
    retryFailed = credentialStore.retryRead() == before && before is ScrydexKeyState.Unreadable
  }

  fun remove() {
    scope.launch {
      notDeletedFrom = try {
        credentialStore.remove()
        null
      } catch (e: ScrydexKeyNotDeletedException) {
        e.storage
      }
    }
  }

  fun setDailyLimit(credits: Int?) {
    directModeUsage.dailyCreditLimit = credits
  }

  private fun ask(question: suspend () -> Unit) {
    if (this.question?.isActive == true) return
    this.question = scope.launch { question() }
  }
}
