package app.deckbox.features.settings.api.screen

import app.deckbox.common.screens.BaseScreen
import app.deckbox.core.parcelize.Parcelize

/** Settings, opened at [page]. If this build does not have that page, the list of pages shows instead. */
@Parcelize
data class SettingsScreen(val page: Page = Page.Root) : BaseScreen(name = "Settings.$page") {

  enum class Page { Root, Games, Appearance, Scrydex, Data, About, Diagnostics }
}
