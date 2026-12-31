package app.deckbox.games.pokemon.impl

/**
 * The codes of [app.deckbox.games.api.ValidationIssue.GameSpecific] that Pokémon's rules report. The `ui` module has a
 * message for each one in [all].
 */
object PokemonIssueCodes {
  /** The deck has no Basic Pokémon. No arguments, and no cards. */
  const val NO_BASIC_POKEMON = "no-basic-pokemon"

  /** Too many ACE SPEC cards. Arguments: how many there are, and the limit. */
  const val ACE_SPEC_LIMIT = "ace-spec-limit"

  /** Too many Radiant Pokémon. Arguments: how many there are, and the limit. */
  const val RADIANT_LIMIT = "radiant-limit"

  val all: Set<String> = setOf(NO_BASIC_POKEMON, ACE_SPEC_LIMIT, RADIANT_LIMIT)
}
