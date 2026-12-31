package app.deckbox.games.pokemon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CatchingPokemon
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.icons.rounded.Energy
import app.deckbox.common.compose.icons.rounded.Wrench
import app.deckbox.common.compose.widgets.GenericSymbol
import deckbox.games.pokemon.ui.generated.resources.Res
import deckbox.games.pokemon.ui.generated.resources.supertype_energy
import deckbox.games.pokemon.ui.generated.resources.supertype_pokemon
import deckbox.games.pokemon.ui.generated.resources.supertype_trainer
import deckbox.games.pokemon.ui.generated.resources.type_colorless
import deckbox.games.pokemon.ui.generated.resources.type_darkness
import deckbox.games.pokemon.ui.generated.resources.type_dragon
import deckbox.games.pokemon.ui.generated.resources.type_fairy
import deckbox.games.pokemon.ui.generated.resources.type_fighting
import deckbox.games.pokemon.ui.generated.resources.type_fire
import deckbox.games.pokemon.ui.generated.resources.type_grass
import deckbox.games.pokemon.ui.generated.resources.type_lightning
import deckbox.games.pokemon.ui.generated.resources.type_metal
import deckbox.games.pokemon.ui.generated.resources.type_psychic
import deckbox.games.pokemon.ui.generated.resources.type_water
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * @property disc colour behind the icon. Null for an icon that has the colour of the text beside it
 * @property tint of the icon on its [disc], which is the same in every theme
 */
private class PokemonSymbol(
  val name: StringResource,
  val icon: () -> ImageVector,
  val disc: Color? = null,
  val tint: Color = Color.White,
)

/** By token: the energy types and the supertypes of the search schema. */
private val Symbols: Map<String, PokemonSymbol> = mapOf(
  "Colorless" to
    PokemonSymbol(Res.string.type_colorless, EnergyIcons::Colorless, Color(0xFFE7E3D4), tint = Color(0xFF41474D)),
  "Darkness" to PokemonSymbol(Res.string.type_darkness, EnergyIcons::Darkness, Color(0xFF122640)),
  "Dragon" to PokemonSymbol(Res.string.type_dragon, EnergyIcons::Dragon, Color(0xFF947718)),
  "Fairy" to PokemonSymbol(Res.string.type_fairy, EnergyIcons::Fairy, Color(0xFFFC5897)),
  "Fighting" to PokemonSymbol(Res.string.type_fighting, EnergyIcons::Fighting, Color(0xFFCD2C13)),
  "Fire" to PokemonSymbol(Res.string.type_fire, EnergyIcons::Fire, Color(0xFFE11119)),
  "Grass" to PokemonSymbol(Res.string.type_grass, EnergyIcons::Grass, Color(0xFF1D8520)),
  "Lightning" to PokemonSymbol(Res.string.type_lightning, EnergyIcons::Lightning, Color(0xFFF6DD0A)),
  "Metal" to PokemonSymbol(Res.string.type_metal, EnergyIcons::Metal, Color(0xFF767D86)),
  "Psychic" to PokemonSymbol(Res.string.type_psychic, EnergyIcons::Psychic, Color(0xFF67267C)),
  "Water" to PokemonSymbol(Res.string.type_water, EnergyIcons::Water, Color(0xFF0F61C0)),
  "Pokémon" to PokemonSymbol(Res.string.supertype_pokemon, { Icons.Rounded.CatchingPokemon }),
  "Trainer" to PokemonSymbol(Res.string.supertype_trainer, { Icons.Rounded.Wrench }),
  "Energy" to PokemonSymbol(Res.string.supertype_energy, { Icons.Rounded.Energy }),
)

internal fun isPokemonSymbol(token: String): Boolean = token in Symbols

/** What a screen reader says for [token]. An unknown one is read as it is. */
@Composable
internal fun symbolName(token: String): String = Symbols[token]?.let { stringResource(it.name) } ?: token

@Composable
internal fun PokemonSymbol(token: String, modifier: Modifier = Modifier) {
  val symbol = Symbols[token]
  when {
    symbol == null -> GenericSymbol(token, modifier)
    symbol.disc == null -> Icon(symbol.icon(), contentDescription = symbolName(token), modifier = modifier)
    else -> Box(
      contentAlignment = Alignment.Center,
      modifier = modifier
        .size(24.dp)
        .background(symbol.disc, CircleShape),
    ) {
      Icon(
        imageVector = symbol.icon(),
        contentDescription = symbolName(token),
        tint = symbol.tint,
        modifier = Modifier.fillMaxSize(ICON_SCALE),
      )
    }
  }
}

private const val ICON_SCALE = 0.7f
