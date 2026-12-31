package app.deckbox.features.settings.api

/** What this build supports. It decides which settings are shown: one that does not apply is absent, not disabled. */
data class SettingsCapabilities(
  /** Whether the theme can follow the system's colours. */
  val dynamicColor: Boolean,
  val dataSource: DataSource,
  /** Whether the user enters their own Scrydex key. */
  val keyEntry: Boolean,
  /** Whether an exported file can be shared as well as saved. */
  val shareExport: Boolean,
)

/** Where card data comes from. */
sealed interface DataSource {
  data class Backend(val host: String) : DataSource
  data object Direct : DataSource
}
