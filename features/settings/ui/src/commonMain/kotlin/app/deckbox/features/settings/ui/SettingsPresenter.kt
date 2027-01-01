package app.deckbox.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.deckbox.common.screens.UrlScreen
import app.deckbox.core.app.ApplicationInfo
import app.deckbox.core.di.UiScope
import app.deckbox.features.settings.api.GameSettings
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.features.settings.api.SettingsCapabilities
import app.deckbox.features.settings.api.ThemeSettings
import app.deckbox.features.settings.api.screen.SettingsScreen
import app.deckbox.features.settings.ui.SettingsUiEvent.AppearanceEvent
import app.deckbox.features.settings.ui.SettingsUiEvent.GamesEvent
import app.deckbox.features.settings.ui.SettingsUiEvent.ScrydexEvent
import app.deckbox.games.api.GameDefinitions
import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.ScrydexCredentialStore
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.popUntil
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.Inject

internal const val SCRYDEX_PRICING_URL = "https://scrydex.com/pricing"

@CircuitInject(SettingsScreen::class, UiScope::class)
@Inject
class SettingsPresenter(
  private val screen: SettingsScreen,
  private val navigator: Navigator,
  capabilities: SettingsCapabilities,
  private val applicationInfo: ApplicationInfo,
  private val settingsPanes: SettingsPanes,
  private val themeSettings: ThemeSettings,
  private val gameSettings: GameSettings,
  private val scrydexCredentialStore: ScrydexCredentialStore,
  private val directModeUsage: DirectModeUsage,
  gameDefinitions: GameDefinitions,
) : Presenter<SettingsUiState> {

  /** Without a store that accepts a key, the build has no key entry to show. */
  private val capabilities = capabilities.copy(
    keyEntry = capabilities.keyEntry && scrydexCredentialStore.acceptsKeys,
  )

  /** What each game offers to switch on. English is first. */
  private val offeredLanguages = gameDefinitions.all
    .associate { it.game to (listOf(ENGLISH) + it.capabilities.languages).distinct() }

  @Composable
  override fun present(): SettingsUiState {
    val panes = remember { settingsPanes.availableIn(capabilities) }
    val shownPage = remember { ShownPage(screen.page) }

    val themeMode by themeSettings.observeThemeMode().collectAsState()
    val useDynamicColors by themeSettings.observeUseDynamicColors().collectAsState()

    val scope = rememberCoroutineScope()
    val scrydex = remember { ScrydexConnection(scrydexCredentialStore, directModeUsage, scope) }

    return SettingsUiState(
      panes = panes,
      applicationInfo = applicationInfo,
      games = gamesSettingsInfo(),
      appearance = AppearanceSettingsInfo(
        themeMode = themeMode,
        useDynamicColors = useDynamicColors.takeIf { capabilities.dynamicColor },
      ),
      scrydex = if (capabilities.keyEntry) scrydex.info(shownPage) else null,
    ) { event ->
      when (event) {
        SettingsUiEvent.Back -> navigator.pop()
        SettingsUiEvent.Close -> navigator.popUntil { it !is SettingsScreen }
        is SettingsUiEvent.PaneClick -> navigator.goTo(SettingsScreen(event.pane.page))
        is SettingsUiEvent.PageShown -> shownPage.page = event.page
        is GamesEvent.LanguageEnabled ->
          gameSettings.setLanguageEnabled(event.game, event.language, event.enabled)
        is GamesEvent.CardText -> gameSettings.cardTextMode = event.mode
        is AppearanceEvent.Theme -> themeSettings.themeMode = event.mode
        is AppearanceEvent.DynamicColors -> themeSettings.useDynamicColors = event.enabled
        is ScrydexEvent.Save -> scrydex.save(event)
        ScrydexEvent.CheckAgain -> scrydex.checkAgain()
        ScrydexEvent.TryAgain -> scrydex.tryAgain()
        ScrydexEvent.RemoveKey -> scrydex.remove()
        is ScrydexEvent.DailyLimit -> scrydex.setDailyLimit(event.credits)
        ScrydexEvent.OpenPricing -> navigator.goTo(UrlScreen(SCRYDEX_PRICING_URL))
      }
    }
  }

  @Composable
  private fun gamesSettingsInfo(): GamesSettingsInfo {
    val cardTextMode by gameSettings.observeCardTextMode().collectAsState()
    val games = offeredLanguages.map { (game, languages) ->
      val enabled by gameSettings.observeEnabledLanguages(game).collectAsState()
      GameLanguages(
        game = game,
        languages = languages.map { code ->
          LanguageOption(code, enabled = code in enabled, locked = code == ENGLISH)
        },
      )
    }
    val hasSecondLanguage = games.any { game -> game.languages.any { it.enabled && !it.locked } }
    return GamesSettingsInfo(games, cardTextMode.takeIf { hasSecondLanguage })
  }
}
