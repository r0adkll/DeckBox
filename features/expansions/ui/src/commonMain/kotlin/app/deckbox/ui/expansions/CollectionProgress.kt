package app.deckbox.ui.expansions

import androidx.compose.runtime.Composable
import app.deckbox.core.cards.Expansion
import deckbox.features.expansions.ui.generated.resources.Res
import deckbox.features.expansions.ui.generated.resources.collection_count_of_total
import deckbox.features.expansions.ui.generated.resources.collection_count_of_unknown
import org.jetbrains.compose.resources.stringResource

/** What collection progress is out of, or null when the catalog does not say. */
internal val Expansion.progressTotal: Int? get() = (printedTotal ?: total)?.takeIf { it > 0 }

/** @param count how many different cards of the expansion the user owns */
@Composable
internal fun Expansion.progressText(count: Int): String = when (val total = progressTotal) {
  null -> stringResource(Res.string.collection_count_of_unknown, count)
  else -> stringResource(Res.string.collection_count_of_total, count, total)
}
