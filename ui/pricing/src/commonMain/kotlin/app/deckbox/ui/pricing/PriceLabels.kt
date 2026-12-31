package app.deckbox.ui.pricing

import androidx.compose.runtime.Composable
import deckbox.ui.pricing.generated.resources.Res
import deckbox.ui.pricing.generated.resources.condition_dm
import deckbox.ui.pricing.generated.resources.condition_hp
import deckbox.ui.pricing.generated.resources.condition_lp
import deckbox.ui.pricing.generated.resources.condition_mp
import deckbox.ui.pricing.generated.resources.condition_nm
import deckbox.ui.pricing.generated.resources.variant_first_edition_holofoil
import deckbox.ui.pricing.generated.resources.variant_first_edition_shadowless_holofoil
import deckbox.ui.pricing.generated.resources.variant_holofoil
import deckbox.ui.pricing.generated.resources.variant_normal
import deckbox.ui.pricing.generated.resources.variant_reverse_holofoil
import deckbox.ui.pricing.generated.resources.variant_unlimited_holofoil
import deckbox.ui.pricing.generated.resources.variant_unlimited_shadowless_holofoil
import org.jetbrains.compose.resources.stringResource

/** The label of a condition code such as `NM`. A code that is not known is shown as delivered. Design 0004, Appendix C. */
@Composable
fun conditionLabel(code: String): String = ConditionLabels[code]?.let { stringResource(it) } ?: code

/**
 * The label of a variant's name such as `reverseHolofoil`. A name that is not known is split at its capitals and
 * title-cased. Design 0004, section 2 and Appendix C.
 */
@Composable
fun variantLabel(name: String): String = VariantLabels[name]?.let { stringResource(it) } ?: titleCased(name)

/** `reverseHolofoil` as "Reverse Holofoil". Capitals in a row stay together. */
internal fun titleCased(name: String): String = name
  .replace(WordStart, " ")
  .split(' ', '_', '-')
  .filter { it.isNotEmpty() }
  .joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }
  .ifEmpty { name }

/** Where a condition's row goes in a table: the known ones from best to worst, then any other. */
internal fun conditionRank(code: String): Int =
  ConditionLabels.keys.indexOf(code).let { if (it < 0) ConditionLabels.size else it }

private val WordStart = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

/** In the order of a price table. */
private val ConditionLabels = linkedMapOf(
  "NM" to Res.string.condition_nm,
  "LP" to Res.string.condition_lp,
  "MP" to Res.string.condition_mp,
  "HP" to Res.string.condition_hp,
  "DM" to Res.string.condition_dm,
)

/**
 * The variants seen in Scrydex's documentation for Pokémon, and `firstEditionHolofoil`. Scrydex publishes no list. A
 * name whose title case reads well needs no entry until the app is translated.
 */
private val VariantLabels = mapOf(
  "normal" to Res.string.variant_normal,
  "holofoil" to Res.string.variant_holofoil,
  "reverseHolofoil" to Res.string.variant_reverse_holofoil,
  "unlimitedHolofoil" to Res.string.variant_unlimited_holofoil,
  "unlimitedShadowlessHolofoil" to Res.string.variant_unlimited_shadowless_holofoil,
  "firstEditionHolofoil" to Res.string.variant_first_edition_holofoil,
  "firstEditionShadowlessHolofoil" to Res.string.variant_first_edition_shadowless_holofoil,
)
