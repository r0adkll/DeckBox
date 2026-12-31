package app.deckbox.games.pokemon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.games.api.TextPart
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import deckbox.games.pokemon.ui.generated.resources.Res
import deckbox.games.pokemon.ui.generated.resources.attributes_ability
import deckbox.games.pokemon.ui.generated.resources.attributes_ancient_trait
import deckbox.games.pokemon.ui.generated.resources.attributes_hp
import deckbox.games.pokemon.ui.generated.resources.attributes_resistance
import deckbox.games.pokemon.ui.generated.resources.attributes_retreat
import deckbox.games.pokemon.ui.generated.resources.attributes_weakness
import org.jetbrains.compose.resources.stringResource

/**
 * The attributes block of card detail. Design 0006, section 3.
 *
 * It has no container, and a field without data is left out. A card this build cannot read shows its rules only.
 */
@Composable
internal fun PokemonAttributes(card: Card, textMode: CardTextMode, modifier: Modifier = Modifier) {
  val attributes = remember(card, textMode) { card.attributesText(textMode) }
  Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = modifier,
  ) {
    Header(attributes)
    attributes.ancientTrait?.let { Ability(it, defaultType = stringResource(Res.string.attributes_ancient_trait)) }
    attributes.abilities.forEach { Ability(it, defaultType = stringResource(Res.string.attributes_ability)) }
    attributes.attacks.forEach { Attack(it) }
    attributes.rules.forEach { SymbolText(it, MaterialTheme.typography.bodyMedium) }
    Battle(attributes)
    attributes.flavorText?.let {
      SymbolText(it, MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun Header(attributes: PokemonAttributesText) {
  if (attributes.hp == null && attributes.types.isEmpty() && attributes.subtypes.isEmpty()) return
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    attributes.hp?.let { hp ->
      Text(
        text = stringResource(Res.string.attributes_hp, hp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
      )
    }
    if (attributes.types.isNotEmpty()) SymbolRow(attributes.types)
    if (attributes.subtypes.isNotEmpty()) {
      Text(
        text = buildAnnotatedString {
          attributes.subtypes.forEachIndexed { index, subtype ->
            if (index > 0) append(", ")
            withLanguage(subtype.language) { append(subtype.text) }
          }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun Ability(ability: PokemonAttributesText.Ability, defaultType: String) {
  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.semantics(mergeDescendants = true) {},
  ) {
    SymbolText(
      text = ability.type ?: CardText(defaultType),
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.primary,
    )
    SymbolText(ability.name, MaterialTheme.typography.titleMedium)
    ability.text?.let { SymbolText(it, MaterialTheme.typography.bodyMedium) }
  }
}

@Composable
private fun Attack(attack: PokemonAttributesText.Attack) {
  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.semantics(mergeDescendants = true) {},
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (attack.cost.isNotEmpty()) SymbolRow(attack.cost)
      SymbolText(attack.name, MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
      attack.damage?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
    }
    attack.text?.let { SymbolText(it, MaterialTheme.typography.bodyMedium) }
  }
}

@Composable
private fun Battle(attributes: PokemonAttributesText) {
  val effects = listOf(
    Res.string.attributes_weakness to attributes.weaknesses,
    Res.string.attributes_resistance to attributes.resistances,
  ).filter { (_, effects) -> effects.isNotEmpty() }
  if (effects.isEmpty() && attributes.retreatCost.isEmpty()) return

  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    effects.forEach { (name, effects) ->
      Fact(stringResource(name)) {
        effects.forEach { effect ->
          SymbolRow(listOf(effect.type))
          effect.value?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
      }
    }
    if (attributes.retreatCost.isNotEmpty()) {
      Fact(stringResource(Res.string.attributes_retreat)) { SymbolRow(attributes.retreatCost) }
    }
  }
}

@Composable
private fun Fact(name: String, content: @Composable () -> Unit) {
  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier.semantics(mergeDescendants = true) {},
  ) {
    Text(
      text = name,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      content()
    }
  }
}

/** Symbols that grow with the user's font size, as the text beside them does. */
@Composable
private fun SymbolRow(tokens: List<String>) {
  // By way of pixels, because lint takes the direct conversion for a library-internal one
  val size = with(LocalDensity.current) { 20.sp.toPx().toDp() }
  Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    tokens.forEach { PokemonSymbol(it, Modifier.size(size)) }
  }
}

/** Card text with its symbols drawn in the line. A screen reader reads each as the symbol's name. */
@Composable
private fun SymbolText(
  text: CardText,
  style: TextStyle,
  modifier: Modifier = Modifier,
  color: Color = Color.Unspecified,
) {
  val parts = remember(text) { PokemonGameDefinition.parseText(text.text) }
  val names = parts.filterIsInstance<TextPart.Symbol>().map { it.token }.distinct().associateWith { symbolName(it) }
  Text(
    text = buildAnnotatedString {
      withLanguage(text.language) {
        parts.forEach { part ->
          when (part) {
            is TextPart.Plain -> append(part.text)
            is TextPart.Symbol -> appendInlineContent(part.token, alternateText = names.getValue(part.token))
          }
        }
      }
    },
    inlineContent = names.keys.associateWith { token -> inlineSymbol(token) },
    style = style,
    color = color,
    modifier = modifier,
  )
}

private fun inlineSymbol(token: String) = InlineTextContent(
  Placeholder(width = 1.3.em, height = 1.3.em, PlaceholderVerticalAlign.TextCenter),
) {
  PokemonSymbol(token, Modifier.fillMaxSize().clearAndSetSemantics {})
}

/** Tags printed text with its language, for the right glyphs and pronunciation. Design 0006, section 8. */
private inline fun AnnotatedString.Builder.withLanguage(
  language: String?,
  block: AnnotatedString.Builder.() -> Unit,
) {
  if (language == null) block() else withStyle(SpanStyle(localeList = LocaleList(language))) { block() }
}
