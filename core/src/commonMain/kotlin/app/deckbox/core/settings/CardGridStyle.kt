package app.deckbox.core.settings

enum class CardGridStyle(
  override val storageKey: String,
) : EnumSetting {
  Large("large"),
  Small("small"),
  Compact("compact"),
  ;

  companion object : EnumSettingProvider<CardGridStyle> {
    val All: List<CardGridStyle> by lazy { values().toList() }

    override fun fromStorageKey(key: String?): CardGridStyle {
      return entries.find { it.storageKey == key } ?: Small
    }
  }
}

fun CardGridStyle.columnsForStyles(isLarge: Boolean = false): Int {
  return if (isLarge) {
    when (this) {
      CardGridStyle.Large -> 5
      CardGridStyle.Small -> 6
      CardGridStyle.Compact -> 8
    }
  } else {
    when (this) {
      CardGridStyle.Large -> 3
      CardGridStyle.Small -> 4
      CardGridStyle.Compact -> 5
    }
  }
}
