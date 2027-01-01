package app.deckbox.features.boosterpacks.ui.list

import app.deckbox.core.settings.SortOption
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary

/** A booster pack has no format and is not checked, so it has no legality to sort by. */
internal val BoosterPackSortOptions: List<SortOption> = SortOption.All - SortOption.Legality

/** These packs in the chosen order. Packs that are equal in it keep the order they came in. */
internal fun List<BoosterPackSummary>.orderedBy(order: SortOption): List<BoosterPackSummary> = when (order) {
  SortOption.UpdatedAt, SortOption.Legality -> sortedByDescending { it.boosterPack.updatedAt }
  SortOption.CreatedAt -> sortedBy { it.boosterPack.createdAt }
  SortOption.Alphabetically -> sortedBy { it.boosterPack.name.orEmpty() }
}
