package app.deckbox.common.compose.widgets.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.widgets.CardCornerRadius
import app.deckbox.common.compose.widgets.CardEditor
import app.deckbox.common.compose.widgets.CardTile
import app.deckbox.common.compose.widgets.spokenName
import app.deckbox.common.compose.widgets.stringResourceOfName
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Stacked
import app.deckbox.games.api.CardSuggestion
import app.deckbox.games.api.DeckItem
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.DeckTip
import deckbox.common.compose.generated.resources.Res
import deckbox.common.compose.generated.resources.builder_add_copy
import deckbox.common.compose.generated.resources.builder_not_checked
import deckbox.common.compose.generated.resources.builder_remove_copy
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.jetbrains.compose.resources.stringResource

internal const val DEFAULT_BUILDER_COLUMNS = 3
internal val DefaultBuilderCardSpacing = 16.dp
private val HorizontalPadding = 16.dp

/**
 * The cards of a deck or booster pack in the sections its game arranged them in. Design 0006, section 3 ("Deck
 * sections").
 *
 * An empty section is drawn with its tip, and not at all when it has none or when tips are off.
 *
 * @param onTipClick opens the [DeckTip.pickerId] of a tip. Null turns tips off, as in the booster pack builder
 * @param suggestedCards the cards of the sections' suggestions that are already stored. Only these are drawn, and only
 * their suggestions can be tapped
 * @param onSuggestionClick adds [CardSuggestion.count] copies of the suggested card
 * @param isEditing whether the cards show their add and remove buttons
 * @param uncheckedCards drawn with an outline and "Not checked" below, because the deck check could not judge them
 * @param headerContent items above the first section
 */
@Composable
fun SectionList(
  sections: ImmutableList<DeckSection>,
  slots: BuilderSlots,
  onCardClick: (Stacked<Card>) -> Unit,
  modifier: Modifier = Modifier,
  isEditing: Boolean = false,
  onCardLongClick: ((Stacked<Card>) -> Unit)? = null,
  onAddCardClick: (Stacked<Card>) -> Unit = {},
  onRemoveCardClick: (Stacked<Card>) -> Unit = {},
  onTipClick: ((DeckTip) -> Unit)? = null,
  suggestedCards: ImmutableMap<CardKey, Card> = persistentMapOf(),
  onSuggestionClick: (CardSuggestion) -> Unit = {},
  uncheckedCards: ImmutableSet<CardKey> = persistentSetOf(),
  state: LazyGridState = rememberLazyGridState(),
  columns: Int = DEFAULT_BUILDER_COLUMNS,
  cardSpacing: Dp = DefaultBuilderCardSpacing,
  contentPadding: PaddingValues = PaddingValues(),
  headerContent: LazyGridScope.() -> Unit = {},
) {
  val showTips = onTipClick != null
  val items = remember(sections, showTips) { builderItems(sections, showTips) }

  BoxWithConstraints(modifier) {
    val listWidth = maxWidth
    val cardWidth = (listWidth - cardSpacing * (columns - 1) - HorizontalPadding * 2) / columns

    val cardContent: @Composable (Stacked<Card>, Modifier) -> Unit = { stack, cardModifier ->
      EditableCard(
        stack = stack,
        isEditing = isEditing,
        isUnchecked = stack.card.key in uncheckedCards,
        onClick = { onCardClick(stack) },
        onLongClick = onCardLongClick?.let { { it(stack) } },
        onAddClick = { onAddCardClick(stack) },
        onRemoveClick = { onRemoveCardClick(stack) },
        modifier = cardModifier,
      )
    }

    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = state,
      contentPadding = PaddingValues(
        start = HorizontalPadding,
        top = contentPadding.calculateTopPadding(),
        end = HorizontalPadding,
        bottom = contentPadding.calculateBottomPadding(),
      ),
      horizontalArrangement = Arrangement.spacedBy(cardSpacing),
      verticalArrangement = Arrangement.spacedBy(cardSpacing),
    ) {
      headerContent()
      items(
        items = items,
        key = { it.id },
        span = { GridItemSpan(if (it is BuilderItem.Single) 1 else maxLineSpan) },
        contentType = { it::class },
      ) { item ->
        // The full width of the list, over its padding
        val fullWidth = Modifier.requiredWidth(listWidth)
        when (item) {
          is BuilderItem.SectionHeader -> SectionHeader(item.section, slots, fullWidth)
          is BuilderItem.Single -> cardContent(item.card, Modifier)
          is BuilderItem.Group -> CardGroup(
            group = item.group,
            contentPadding = PaddingValues(horizontal = HorizontalPadding),
            modifier = fullWidth,
          ) { stack -> cardContent(stack, Modifier.width(cardWidth)) }
          is BuilderItem.Tip -> SectionTip(
            tip = item.tip,
            symbol = item.section.symbol,
            position = item.position,
            slots = slots,
            suggestedCard = item.tip.suggestion?.let { suggestedCards[it.card] },
            onClick = { onTipClick?.invoke(item.tip) },
            onSuggestionClick = { item.tip.suggestion?.let(onSuggestionClick) },
            modifier = fullWidth,
          )
        }
      }
    }
  }
}

@Composable
private fun EditableCard(
  stack: Stacked<Card>,
  isEditing: Boolean,
  isUnchecked: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)?,
  onAddClick: () -> Unit,
  onRemoveClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (isUnchecked) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
      Box(Modifier.uncheckedOutline()) {
        EditableCard(stack, isEditing, isUnchecked = false, onClick, onLongClick, onAddClick, onRemoveClick)
      }
      Text(
        text = stringResource(Res.string.builder_not_checked),
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp),
      )
    }
    return
  }
  CardEditor(
    count = stack.count,
    isEditing = isEditing,
    onAddClick = onAddClick,
    onRemoveClick = onRemoveClick,
    addContentDescription = stringResourceOfName(Res.string.builder_add_copy, stack.card.spokenName()),
    removeContentDescription = stringResourceOfName(Res.string.builder_remove_copy, stack.card.spokenName()),
  ) {
    CardTile(
      card = stack.card,
      onClick = onClick,
      onLongClick = onLongClick,
      count = stack.count.takeIf { it > 1 },
      collected = stack.collected,
      // A deck or booster pack can mix languages
      showLanguage = true,
      modifier = modifier,
    )
  }
}

/** A dashed line just outside a card. It is told apart by its shape and not by its colour. Design 0006, section 8. */
@Composable
private fun Modifier.uncheckedOutline(): Modifier {
  val color = MaterialTheme.colorScheme.onSurface
  return drawBehind {
    val outset = 3.dp.toPx()
    drawRoundRect(
      color = color,
      topLeft = Offset(-outset, -outset),
      size = Size(size.width + outset * 2, size.height + outset * 2),
      cornerRadius = CornerRadius(CardCornerRadius.toPx() + outset),
      style = Stroke(
        width = 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
      ),
    )
  }
}

@Composable
private fun SectionHeader(section: DeckSection, slots: BuilderSlots, modifier: Modifier = Modifier) {
  CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = modifier
        .semantics(mergeDescendants = true) { heading() }
        .padding(horizontal = HorizontalPadding, vertical = 8.dp),
    ) {
      section.symbol?.let { symbol ->
        // The label says it
        Box(Modifier.padding(end = 6.dp).clearAndSetSemantics {}) { slots.symbol(symbol, Modifier) }
      }
      Text(
        text = slots.label(section.label).uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = section.count.toString(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

/** A row or tile of a [SectionList]. Design 0006, Appendix B. */
internal sealed interface BuilderItem {
  /** Unique in the list, and the same while the item changes. */
  val id: String

  data class SectionHeader(val section: DeckSection) : BuilderItem {
    override val id: String get() = "${section.id}/header"
  }

  data class Single(val card: Stacked<Card>) : BuilderItem {
    override val id: String get() = card.card.key.value
  }

  data class Group(val group: DeckItem.Group) : BuilderItem {
    override val id: String get() = "group/${group.cards.first().card.key.value}"
  }

  /** @property position of [section] on its board */
  data class Tip(val section: DeckSection, val tip: DeckTip, val position: Int) : BuilderItem {
    override val id: String get() = "${section.id}/tip"
  }
}

internal fun builderItems(sections: List<DeckSection>, showTips: Boolean): List<BuilderItem> = buildList {
  sections.forEachIndexed { position, section ->
    val tip = section.tip.takeIf { showTips && section.items.isEmpty() }
    if (section.items.isNotEmpty() || tip != null) add(BuilderItem.SectionHeader(section))
    if (tip != null) add(BuilderItem.Tip(section, tip, position))
    section.items.forEach { item ->
      add(
        when (item) {
          is DeckItem.Single -> BuilderItem.Single(item.card)
          is DeckItem.Group -> BuilderItem.Group(item)
        },
      )
    }
  }
}
