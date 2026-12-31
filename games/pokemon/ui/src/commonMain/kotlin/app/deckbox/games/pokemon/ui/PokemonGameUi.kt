package app.deckbox.games.pokemon.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.games.api.GameKey
import app.deckbox.games.api.Label
import app.deckbox.games.api.ValidationIssue
import app.deckbox.games.api.ui.GameIdentity
import app.deckbox.games.api.ui.GameUi
import app.deckbox.games.api.ui.TipText
import deckbox.games.pokemon.ui.generated.resources.Res
import deckbox.games.pokemon.ui.generated.resources.game_name
import dev.zacsweers.metro.ContributesIntoMap

/** Pokémon's symbols, attributes block and wording. Design 0006, section 3. */
@ContributesIntoMap(AppScope::class)
@GameKey(Game.Pokemon)
object PokemonGameUi : GameUi {
  override val game: Game = Game.Pokemon

  override val identity: GameIdentity = GameIdentity(name = Res.string.game_name)

  @Composable
  override fun Symbol(token: String, modifier: Modifier) = PokemonSymbol(token, modifier)

  override fun knows(token: String): Boolean = isPokemonSymbol(token)

  @Composable
  override fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier) =
    PokemonAttributes(card, textMode, modifier)

  @Composable
  override fun label(label: Label): String = pokemonLabel(label)

  @Composable
  override fun tip(label: Label): TipText = pokemonTip(label)

  @Composable
  override fun message(issue: ValidationIssue.GameSpecific): String = pokemonMessage(issue)
}
