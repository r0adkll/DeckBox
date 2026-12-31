package app.deckbox.db.mapping

import app.deckbox.backend.contract.CardAttributesDto
import app.deckbox.backend.contract.GradedPriceDto
import app.deckbox.backend.contract.PokemonNativeTextDto
import app.deckbox.backend.contract.PokemonTranslationDto
import app.deckbox.backend.contract.RawPriceDto
import app.deckbox.backend.contract.StatDto
import app.deckbox.backend.contract.TranslatedTextDto
import app.deckbox.backend.contract.TrendDto
import app.deckbox.backend.contract.TrendsDto
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.PokemonNativeText
import app.deckbox.core.cards.PokemonTranslation
import app.deckbox.core.cards.Price
import app.deckbox.core.cards.PriceTrend
import app.deckbox.core.cards.PriceTrends
import app.deckbox.core.cards.Stat
import app.deckbox.core.cards.TranslatedText

/** @param canonicalIncomplete the card's, which the domain keeps on the attributes (design 0001, amendment 3, E1) */
internal fun CardAttributesDto.toDomain(canonicalIncomplete: Boolean): CardAttributes = when (this) {
  is CardAttributesDto.Pokemon -> toDomain(canonicalIncomplete)
  CardAttributesDto.Unknown -> CardAttributes.Unreadable
}

private fun CardAttributesDto.Pokemon.toDomain(canonicalIncomplete: Boolean) = CardAttributes.Pokemon(
  supertype = supertype,
  subtypes = subtypes,
  types = types,
  hp = hp?.toDomain(),
  level = level,
  evolvesFrom = evolvesFrom,
  ancientTrait = ancientTrait?.toDomain(),
  abilities = abilities.map { it.toDomain() },
  attacks = attacks.map {
    CardAttributes.Pokemon.Attack(
      cost = it.cost,
      convertedEnergyCost = it.convertedEnergyCost,
      name = it.name,
      text = it.text,
      damage = it.damage,
    )
  },
  weaknesses = weaknesses.map { it.toDomain() },
  resistances = resistances.map { it.toDomain() },
  retreatCost = retreatCost,
  convertedRetreatCost = convertedRetreatCost?.toDomain(),
  nationalPokedexNumbers = nationalPokedexNumbers,
  flavorText = flavorText,
  regulationMark = regulationMark,
  native = native?.toDomain(),
  translation = translation?.toDomain(),
  canonicalIncomplete = canonicalIncomplete,
)

private fun CardAttributesDto.Pokemon.Ability.toDomain() =
  CardAttributes.Pokemon.Ability(type = type, name = name, text = text)

private fun CardAttributesDto.Pokemon.TypeEffect.toDomain() =
  CardAttributes.Pokemon.TypeEffect(type = type, value = value)

private fun StatDto.toDomain() = Stat(raw = raw, value = value)

private fun PokemonNativeTextDto.toDomain() = PokemonNativeText(
  supertype = supertype,
  subtypes = subtypes,
  types = types,
  weaknessTypes = weaknessTypes,
  resistanceTypes = resistanceTypes,
  retreatCost = retreatCost,
  attackCosts = attackCosts,
  evolvesFrom = evolvesFrom,
  rarity = rarity,
)

private fun PokemonTranslationDto.toDomain() = PokemonTranslation(
  abilities = abilities.map { it?.toDomain() },
  attacks = attacks.map { it?.toDomain() },
  rules = rules,
  ancientTrait = ancientTrait?.toDomain(),
  flavorText = flavorText,
)

private fun TranslatedTextDto.toDomain() = TranslatedText(name = name, text = text, type = type)

internal fun RawPriceDto.toDomain() = Price.Raw(
  condition = condition,
  market = market,
  low = low,
  currency = currency,
  trends = trends?.toDomain(),
  isPerfect = isPerfect,
  isSigned = isSigned,
  isError = isError,
)

internal fun GradedPriceDto.toDomain() = Price.Graded(
  company = company,
  grade = grade,
  market = market,
  low = low,
  mid = mid,
  high = high,
  currency = currency,
  trends = trends?.toDomain(),
  isPerfect = isPerfect,
  isSigned = isSigned,
  isError = isError,
)

private fun TrendsDto.toDomain() = PriceTrends(
  days1 = days1?.toDomain(),
  days7 = days7?.toDomain(),
  days14 = days14?.toDomain(),
  days30 = days30?.toDomain(),
  days90 = days90?.toDomain(),
  days180 = days180?.toDomain(),
)

private fun TrendDto.toDomain() = PriceTrend(priceChange = priceChange, percentChange = percentChange)
