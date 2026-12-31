package app.deckbox.core.model

import app.deckbox.core.settings.SortOption

fun List<Deck>.orderDecksBy(order: SortOption): List<Deck> {
  return when (order) {
    SortOption.UpdatedAt -> sortedByDescending { it.updatedAt }
    SortOption.CreatedAt -> sortedBy { it.createdAt }
    SortOption.Alphabetically -> sortedBy { it.name }
    SortOption.Legality -> sortedBy { it.legalities }
  }
}

fun List<BoosterPack>.orderBoosterPacksBy(order: SortOption): List<BoosterPack> {
  return when (order) {
    SortOption.UpdatedAt -> sortedByDescending { it.updatedAt }
    SortOption.CreatedAt -> sortedBy { it.createdAt }
    SortOption.Alphabetically -> sortedBy { it.name }
    SortOption.Legality -> sortedBy { it.legalities }
  }
}
