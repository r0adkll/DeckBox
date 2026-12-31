package app.deckbox.games.pokemon.ui

import androidx.compose.runtime.Composable
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.ui.TipText
import app.deckbox.games.pokemon.impl.PokemonIssueCodes
import app.deckbox.games.pokemon.impl.PokemonLabels
import deckbox.games.pokemon.ui.generated.resources.Res
import deckbox.games.pokemon.ui.generated.resources.counter_energy
import deckbox.games.pokemon.ui.generated.resources.counter_other
import deckbox.games.pokemon.ui.generated.resources.counter_pokemon
import deckbox.games.pokemon.ui.generated.resources.counter_trainer
import deckbox.games.pokemon.ui.generated.resources.expansion_other
import deckbox.games.pokemon.ui.generated.resources.expansion_series
import deckbox.games.pokemon.ui.generated.resources.filter_attack_cost
import deckbox.games.pokemon.ui.generated.resources.filter_attack_damage
import deckbox.games.pokemon.ui.generated.resources.filter_evolves_from
import deckbox.games.pokemon.ui.generated.resources.filter_expansion
import deckbox.games.pokemon.ui.generated.resources.filter_group_battle
import deckbox.games.pokemon.ui.generated.resources.filter_group_card
import deckbox.games.pokemon.ui.generated.resources.filter_group_print
import deckbox.games.pokemon.ui.generated.resources.filter_hp
import deckbox.games.pokemon.ui.generated.resources.filter_rarity
import deckbox.games.pokemon.ui.generated.resources.filter_resistances
import deckbox.games.pokemon.ui.generated.resources.filter_retreat_cost
import deckbox.games.pokemon.ui.generated.resources.filter_subtypes
import deckbox.games.pokemon.ui.generated.resources.filter_supertype
import deckbox.games.pokemon.ui.generated.resources.filter_types
import deckbox.games.pokemon.ui.generated.resources.filter_weaknesses
import deckbox.games.pokemon.ui.generated.resources.format_expanded
import deckbox.games.pokemon.ui.generated.resources.format_standard
import deckbox.games.pokemon.ui.generated.resources.format_unlimited
import deckbox.games.pokemon.ui.generated.resources.issue_ace_spec_limit
import deckbox.games.pokemon.ui.generated.resources.issue_no_basic_pokemon
import deckbox.games.pokemon.ui.generated.resources.issue_radiant_limit
import deckbox.games.pokemon.ui.generated.resources.picker_basic_energy
import deckbox.games.pokemon.ui.generated.resources.picker_energy
import deckbox.games.pokemon.ui.generated.resources.picker_evolves_from
import deckbox.games.pokemon.ui.generated.resources.picker_pokemon
import deckbox.games.pokemon.ui.generated.resources.picker_trainer
import deckbox.games.pokemon.ui.generated.resources.related_evolves_from
import deckbox.games.pokemon.ui.generated.resources.related_similar
import deckbox.games.pokemon.ui.generated.resources.section_energy
import deckbox.games.pokemon.ui.generated.resources.section_other
import deckbox.games.pokemon.ui.generated.resources.section_pokemon
import deckbox.games.pokemon.ui.generated.resources.section_trainer
import deckbox.games.pokemon.ui.generated.resources.suggestion_basic_energy
import deckbox.games.pokemon.ui.generated.resources.tip_energy_action
import deckbox.games.pokemon.ui.generated.resources.tip_energy_lines
import deckbox.games.pokemon.ui.generated.resources.tip_energy_title
import deckbox.games.pokemon.ui.generated.resources.tip_pokemon_action
import deckbox.games.pokemon.ui.generated.resources.tip_pokemon_lines
import deckbox.games.pokemon.ui.generated.resources.tip_pokemon_title
import deckbox.games.pokemon.ui.generated.resources.tip_trainer_action
import deckbox.games.pokemon.ui.generated.resources.tip_trainer_lines
import deckbox.games.pokemon.ui.generated.resources.tip_trainer_title
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Every label that is one string. The arguments of the label are those of the string, in the same order. */
private val Labels: Map<String, StringResource> = mapOf(
  PokemonLabels.FORMAT_STANDARD to Res.string.format_standard,
  PokemonLabels.FORMAT_EXPANDED to Res.string.format_expanded,
  PokemonLabels.FORMAT_UNLIMITED to Res.string.format_unlimited,
  PokemonLabels.FILTER_GROUP_CARD to Res.string.filter_group_card,
  PokemonLabels.FILTER_GROUP_PRINT to Res.string.filter_group_print,
  PokemonLabels.FILTER_GROUP_BATTLE to Res.string.filter_group_battle,
  PokemonLabels.FILTER_SUPERTYPE to Res.string.filter_supertype,
  PokemonLabels.FILTER_TYPES to Res.string.filter_types,
  PokemonLabels.FILTER_SUBTYPES to Res.string.filter_subtypes,
  PokemonLabels.FILTER_HP to Res.string.filter_hp,
  PokemonLabels.FILTER_EVOLVES_FROM to Res.string.filter_evolves_from,
  PokemonLabels.FILTER_EXPANSION to Res.string.filter_expansion,
  PokemonLabels.FILTER_RARITY to Res.string.filter_rarity,
  PokemonLabels.FILTER_ATTACK_COST to Res.string.filter_attack_cost,
  PokemonLabels.FILTER_ATTACK_DAMAGE to Res.string.filter_attack_damage,
  PokemonLabels.FILTER_WEAKNESSES to Res.string.filter_weaknesses,
  PokemonLabels.FILTER_RESISTANCES to Res.string.filter_resistances,
  PokemonLabels.FILTER_RETREAT_COST to Res.string.filter_retreat_cost,
  PokemonLabels.SECTION_POKEMON to Res.string.section_pokemon,
  PokemonLabels.SECTION_TRAINER to Res.string.section_trainer,
  PokemonLabels.SECTION_ENERGY to Res.string.section_energy,
  PokemonLabels.SECTION_OTHER to Res.string.section_other,
  PokemonLabels.COUNTER_POKEMON to Res.string.counter_pokemon,
  PokemonLabels.COUNTER_TRAINER to Res.string.counter_trainer,
  PokemonLabels.COUNTER_ENERGY to Res.string.counter_energy,
  PokemonLabels.COUNTER_OTHER to Res.string.counter_other,
  PokemonLabels.PICKER_POKEMON to Res.string.picker_pokemon,
  PokemonLabels.PICKER_TRAINER to Res.string.picker_trainer,
  PokemonLabels.PICKER_ENERGY to Res.string.picker_energy,
  PokemonLabels.PICKER_BASIC_ENERGY to Res.string.picker_basic_energy,
  PokemonLabels.PICKER_EVOLVES_FROM to Res.string.picker_evolves_from,
  PokemonLabels.RELATED_SIMILAR to Res.string.related_similar,
  PokemonLabels.RELATED_EVOLVES_FROM to Res.string.related_evolves_from,
  PokemonLabels.EXPANSION_SERIES to Res.string.expansion_series,
  PokemonLabels.EXPANSION_OTHER to Res.string.expansion_other,
)

private class Tip(
  val title: StringResource,
  val lines: StringArrayResource,
  val action: StringResource,
)

private val Tips: Map<String, Tip> = mapOf(
  PokemonLabels.TIP_POKEMON to Tip(
    Res.string.tip_pokemon_title,
    Res.array.tip_pokemon_lines,
    Res.string.tip_pokemon_action,
  ),
  PokemonLabels.TIP_TRAINER to Tip(
    Res.string.tip_trainer_title,
    Res.array.tip_trainer_lines,
    Res.string.tip_trainer_action,
  ),
  PokemonLabels.TIP_ENERGY to
    Tip(Res.string.tip_energy_title, Res.array.tip_energy_lines, Res.string.tip_energy_action),
)

@Composable
internal fun pokemonLabel(label: Label): String = when (label.key) {
  PokemonLabels.SUGGESTION_BASIC_ENERGY -> {
    val (count, type) = label.args
    pluralStringResource(Res.plurals.suggestion_basic_energy, count.toInt(), count.toInt(), type)
  }
  else -> {
    val resource = requireNotNull(Labels[label.key]) { "Pokémon has no text for the label ${label.key}" }
    stringResource(resource, *label.args.toTypedArray())
  }
}

@Composable
internal fun pokemonTip(label: Label): TipText {
  val tip = requireNotNull(Tips[label.key]) { "Pokémon has no text for the tip ${label.key}" }
  return TipText(
    title = stringResource(tip.title),
    lines = stringArrayResource(tip.lines),
    action = stringResource(tip.action),
  )
}

@Composable
internal fun pokemonMessage(issue: ValidationIssue.GameSpecific): String = when (issue.code) {
  PokemonIssueCodes.NO_BASIC_POKEMON -> stringResource(Res.string.issue_no_basic_pokemon)
  PokemonIssueCodes.ACE_SPEC_LIMIT, PokemonIssueCodes.RADIANT_LIMIT -> {
    val (count, limit) = issue.args.map { it.toInt() }
    val resource = if (issue.code == PokemonIssueCodes.ACE_SPEC_LIMIT) {
      Res.plurals.issue_ace_spec_limit
    } else {
      Res.plurals.issue_radiant_limit
    }
    pluralStringResource(resource, count, count, limit)
  }
  else -> throw IllegalArgumentException("Pokémon has no text for the issue ${issue.code}")
}
