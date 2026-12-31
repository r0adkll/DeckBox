package app.deckbox.games.pokemon.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Expansion
import app.deckbox.core.decks.DeckContents
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.model.Stacked
import app.deckbox.games.api.DeckBoard
import app.deckbox.games.api.DeckCounter
import app.deckbox.games.api.DeckFormat
import app.deckbox.games.api.DeckSection
import app.deckbox.games.api.ExpansionGroup
import app.deckbox.games.api.FilterPresentation
import app.deckbox.games.api.GameCapabilities
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.api.GameKey
import app.deckbox.games.api.Picker
import app.deckbox.games.api.RelatedCards
import app.deckbox.games.api.Rule
import app.deckbox.games.api.TextPart
import app.deckbox.games.pokemon.impl.rules.AceSpecRule
import app.deckbox.games.pokemon.impl.rules.BasicRule
import app.deckbox.games.pokemon.impl.rules.DuplicateRule
import app.deckbox.games.pokemon.impl.rules.PrismStarRule
import app.deckbox.games.pokemon.impl.rules.RadiantRule
import app.deckbox.games.pokemon.impl.rules.SizeRule
import app.deckbox.games.pokemon.impl.rules.allCards
import dev.zacsweers.metro.ContributesIntoMap

/** Pokémon's rules, formats and presentation data. Design 0001, section 9 and design 0006, section 3. */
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
    pokemonFormat("standard", PokemonLabels.FORMAT_STANDARD),
    pokemonFormat("expanded", PokemonLabels.FORMAT_EXPANDED),
    pokemonFormat("unlimited", PokemonLabels.FORMAT_UNLIMITED),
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

  override val pickers: List<Picker> = PokemonPickers

  override fun pickers(card: Card): List<Picker> = pokemonPickers(card)

  override fun picker(id: String): Picker? = pokemonPicker(id)

  // Pokémon has one board, so there is nothing to tell apart
  override fun sections(board: DeckBoard, cards: List<Stacked<Card>>): List<DeckSection> = pokemonSections(cards)

  override fun counters(contents: DeckContents): List<DeckCounter> = pokemonCounters(contents.allCards)

  override fun groupExpansions(expansions: List<Expansion>): List<ExpansionGroup> = groupBySeries(expansions)

  override fun related(card: Card): List<RelatedCards> = pokemonRelated(card)

  override fun parseText(text: String): List<TextPart> = parsePokemonText(text)
}

/** The one board of a Pokémon deck: exactly 60 cards. */
internal val MainBoard = DeckBoard(id = "main", kind = DeckBoard.Kind.Main, min = 60, max = 60)

// GAP: "legal" is pokemontcg.io's value. Which values Scrydex sends waits for a live key.
private fun pokemonFormat(id: String, labelKey: String) = DeckFormat(id, labelKey, legalValues = setOf("legal"))
