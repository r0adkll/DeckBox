package app.deckbox.backend.contract.search

/** The schema of the game with this slug, or null when nothing can be searched in it. Design 0002, "Search". */
fun searchSchemaOf(game: String): SearchSchema? = PokemonSearchSchema.takeIf { it.game == game }
