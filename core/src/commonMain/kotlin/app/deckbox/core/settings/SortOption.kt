package app.deckbox.core.settings

enum class SortOption(
  override val storageKey: String,
) : EnumSetting {
  UpdatedAt("updated-at"),
  CreatedAt("created-at"),
  Alphabetically("alphabetically"),
  Legality("legality"),
  ;

  companion object : EnumSettingProvider<SortOption> {
    val All: List<SortOption> by lazy {
      entries
    }

    override fun fromStorageKey(key: String?): SortOption {
      return entries.find { it.storageKey == key } ?: UpdatedAt
    }
  }
}
