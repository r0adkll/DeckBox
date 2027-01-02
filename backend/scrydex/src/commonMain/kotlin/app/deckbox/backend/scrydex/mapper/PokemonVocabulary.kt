package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.search.PokemonFieldIds
import app.deckbox.backend.contract.search.PokemonSearchSchema

internal const val POKEMON = "Pokémon"
internal const val ENERGY = "Energy"
internal const val BASIC = "Basic"
internal const val ACE_SPEC = "ACE SPEC"
internal const val RADIANT = "Radiant"

/**
 * The English for printed values of a closed list, where Scrydex has no translation. Design 0001, section 3.
 *
 * A word that is not here stays unknown, which is better than a wrong one. A printed value that is already one of the
 * [english] values stands for itself.
 */
internal class Vocabulary(
  private val japanese: Map<String, String>,
  private val english: Set<String> = emptySet(),
) {
  operator fun get(printed: String): String? = japanese[printed] ?: printed.takeIf { it in english }

  companion object {
    /** For names and other open values, which have no list. */
    val None = Vocabulary(emptyMap())
  }
}

internal val Supertypes = Vocabulary(
  japanese = mapOf(
    "ポケモン" to POKEMON,
    "トレーナー" to "Trainer",
    "トレーナーズ" to "Trainer",
    "エネルギー" to ENERGY,
  ),
  english = options(PokemonFieldIds.SUPERTYPE),
)

internal val EnergyTypes = Vocabulary(
  japanese = mapOf(
    "草" to "Grass",
    "炎" to "Fire",
    "水" to "Water",
    "雷" to "Lightning",
    "超" to "Psychic",
    "闘" to "Fighting",
    "悪" to "Darkness",
    "鋼" to "Metal",
    "竜" to "Dragon",
    "ドラゴン" to "Dragon",
    "フェアリー" to "Fairy",
    "無" to "Colorless",
    "無色" to "Colorless",
  ),
  english = options(PokemonFieldIds.TYPES),
)

// Scrydex prints some of these in its own words, such as 道具 for グッズ, so both are here
internal val Subtypes = Vocabulary(
  japanese = mapOf(
    "たね" to BASIC,
    "基本" to BASIC,
    "1進化" to "Stage 1",
    "2進化" to "Stage 2",
    "メガ" to "MEGA",
    "タッグチーム" to "TAG TEAM",
    "テラ" to "Tera",
    "スター" to "Star",
    "レジェンド" to "LEGEND",
    "かがやく" to RADIANT,
    "道具" to "Item",
    "グッズ" to "Item",
    "支援" to "Supporter",
    "サポート" to "Supporter",
    "スタジアム" to "Stadium",
    "ポケモンの道具" to "Pokémon Tool",
    "ポケモンのどうぐ" to "Pokémon Tool",
    "特別" to "Special",
    "特殊" to "Special",
  ),
  // Two that the filters do not have. And Scrydex prints "ex" for both EX and ex, so without a translation it is neither.
  english = options(PokemonFieldIds.SUBTYPES) + setOf("Delta Species", "Z") - "ex",
)

private fun options(fieldId: String): Set<String> =
  PokemonSearchSchema.fields.first { it.id == fieldId }.options.toSet()

/** The rarity without the text `None`, which is no rarity. */
internal fun String?.toRarity(): String? = orNullIfBlank().takeUnless { it == "None" }

/**
 * Scrydex has two spellings of some English values, and only the returned one is in the filters. `EX` and `ex` are not
 * such a pair: they are different kinds of card. Design 0001, section 3 (amendment 7, A8).
 */
internal fun oneSpelling(english: String): String = when (english) {
  "Mega" -> "MEGA"
  "Secret Rare" -> "Rare Secret"
  else -> english
}
