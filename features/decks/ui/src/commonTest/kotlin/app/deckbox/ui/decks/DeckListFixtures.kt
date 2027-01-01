package app.deckbox.ui.decks

import app.deckbox.core.decks.Deck
import app.deckbox.core.games.Game
import app.deckbox.features.decks.api.user.DeckSummary
import app.deckbox.games.api.GameDefinition
import app.deckbox.games.pokemon.impl.PokemonGameDefinition
import kotlin.time.Instant

internal fun deckSummary(
  id: String,
  name: String? = "Deck $id",
  game: Game = Game.Pokemon,
  tags: Set<String> = emptySet(),
  images: List<String> = emptyList(),
  createdAt: Instant = Instant.fromEpochSeconds(0),
  updatedAt: Instant = createdAt,
) = DeckSummary(
  deck = Deck(
    id = id,
    game = game,
    name = name,
    description = null,
    tags = tags,
    format = null,
    createdAt = createdAt,
    updatedAt = updatedAt,
  ),
  cardCount = 60,
  images = images,
)

/** Pokémon once its cards have legalities. Today it has none, so no deck of it has a format tag. */
internal object GameWithLegalities : GameDefinition by PokemonGameDefinition {
  override val capabilities = PokemonGameDefinition.capabilities.copy(hasLegalityData = true)
}
