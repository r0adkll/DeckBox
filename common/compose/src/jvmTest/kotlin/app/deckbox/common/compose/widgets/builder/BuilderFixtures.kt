package app.deckbox.common.compose.widgets.builder

import androidx.compose.material3.Text
import app.deckbox.common.compose.widgets.Fails
import app.deckbox.common.compose.widgets.Japanese
import app.deckbox.common.compose.widgets.Loads
import app.deckbox.common.compose.widgets.NoImage
import app.deckbox.core.cards.stack
import app.deckbox.games.api.CardSuggestion
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import app.deckbox.games.api.Label

/** Words a label as its key and arguments, and draws a symbol as its token in brackets. */
internal val TestSlots = BuilderSlots(
  symbol = { token, modifier -> Text("[$token]", modifier) },
  label = { label -> (listOf(label.key) + label.args).joinToString(" ") },
  tip = { label -> BuilderTipText("${label.key} title", listOf("Line one", "Line two"), "${label.key} action") },
)

internal val Suggestion = CardSuggestion(Label("suggest", listOf("5")), count = 5, card = NoImage.key)

internal val Creatures = section(
  "creatures",
  DeckItem.Group(listOf(listOf(Loads.stack(2), Japanese.stack(1)), listOf(Fails.stack(3)))),
)
internal val EmptyWithTip = section("spells", tip = DeckTip(Label("spells-tip"), "spell-picker", Suggestion))
internal val EmptyWithoutTip = section("other")

internal fun section(id: String, vararg items: DeckItem, tip: DeckTip? = null) =
  DeckSection(id, Label(id), symbol = "$id-symbol", items.toList(), tip, exportName = id)
