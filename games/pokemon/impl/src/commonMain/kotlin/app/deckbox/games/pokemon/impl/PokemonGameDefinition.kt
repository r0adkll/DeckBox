package app.deckbox.games.pokemon.impl

import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.FilterPresentation
import app.deckbox.games.api.GameCapabilities
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameKey
import app.deckbox.games.api.Rule
import app.deckbox.games.pokemon.impl.rules.AceSpecRule
import app.deckbox.games.pokemon.impl.rules.BasicRule
import app.deckbox.games.pokemon.impl.rules.DuplicateRule
import app.deckbox.games.pokemon.impl.rules.PrismStarRule
import app.deckbox.games.pokemon.impl.rules.RadiantRule
import app.deckbox.games.pokemon.impl.rules.SizeRule
import dev.zacsweers.metro.ContributesIntoMap

/** Pokémon's rules, formats and filter presentation. Design 0001, section 9. */
@ContributesIntoMap(AppScope::class)
@GameKey(Game.Pokemon)
object PokemonGameDefinition : GameDefinition {
  override val game: Game = Game.Pokemon

  // GAP: Scrydex documents no legalities for Pokémon. This waits for a live key (design 0001, "To verify", item 1).
  override val capabilities = GameCapabilities(
    languages = listOf("en", "ja"),
    hasLegalityData = false,
  )

  override val formats: List<DeckFormat> = listOf(
    pokemonFormat("standard"),
    pokemonFormat("expanded"),
    pokemonFormat("unlimited"),
  )

  override val boards: List<DeckBoard> = listOf(MainBoard)

  override val rules: Set<Rule> = setOf(
    SizeRule,
    BasicRule,
    DuplicateRule,
    AceSpecRule,
    RadiantRule,
    PrismStarRule,
  )

  override val filterPresentation: Map<String, FilterPresentation> = PokemonFilterPresentation
}

/** The one board of a Pokémon deck: exactly 60 cards. */
internal val MainBoard = DeckBoard(id = "main", kind = DeckBoard.Kind.Main, min = 60, max = 60)

// GAP: "legal" is pokemontcg.io's value. Which values Scrydex sends waits for a live key.
private fun pokemonFormat(id: String) = DeckFormat(id = id, labelKey = "format_$id", legalValues = setOf("legal"))
