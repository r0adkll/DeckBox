package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.CardDto
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.English
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard.Translation
import kotlin.time.Instant

internal val ReceivedAt = Instant.parse("2001-02-03T04:05:06Z")

/** An invented English card that is complete, with no more than a test needs. */
internal val EnglishCard = ScrydexPokemonCard(
  id = "zz1-7",
  name = "Inkwell Moth",
  number = "7",
  languageCode = "EN",
  supertype = "Pokémon",
  subtypes = listOf("Basic"),
  hp = "70",
  expansion = ScrydexPokemonCard.Expansion(id = "zz1", name = "Paper Harbor"),
)

/** An invented Japanese card that is complete, with no more than a test needs. */
internal val JapaneseCard = ScrydexPokemonCard(
  id = "zz2_ja-3",
  name = "ダミーカード",
  number = "3",
  languageCode = "JA",
  supertype = "ポケモン",
  subtypes = listOf("たね"),
  hp = "50",
  expansion = ScrydexPokemonCard.Expansion(id = "zz2_ja", name = "みほん"),
  translation = Translation(English(name = "Dummy Card", supertype = "Pokémon", subtypes = listOf("Basic"))),
)

internal fun ScrydexPokemonCard.english(change: English.() -> English) =
  copy(translation = Translation((translation?.en ?: English()).change()))

internal fun ScrydexPokemonCard.map(): CardDto = toCardDto(ReceivedAt)

internal val CardDto.pokemon: CardAttributesDto.Pokemon get() = attributes as CardAttributesDto.Pokemon
