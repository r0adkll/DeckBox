package app.deckbox.games.pokemon.impl

/** The codes of [app.deckbox.games.api.ValidationIssue.GameSpecific] that Pokémon's rules report. */
object PokemonIssueCodes {
  /** The deck has no Basic Pokémon. No arguments, and no cards. */
  const val NO_BASIC_POKEMON = "no-basic-pokemon"

  /** Too many ACE SPEC cards. Arguments: how many there are, and the limit. */
  const val ACE_SPEC_LIMIT = "ace-spec-limit"

  /** Too many Radiant Pokémon. Arguments: how many there are, and the limit. */
  const val RADIANT_LIMIT = "radiant-limit"
}
