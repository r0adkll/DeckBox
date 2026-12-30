package app.deckbox.network.api

import app.deckbox.core.logging.bark
import app.deckbox.core.model.Card
import app.deckbox.core.model.Expansion
import app.deckbox.core.model.Legalities
import app.deckbox.core.model.Legality
import app.deckbox.core.model.SuperType
import app.deckbox.core.model.Type
import app.deckbox.network.ApiJson
import app.deckbox.network.PagedResponse
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toLocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

internal object ModelMapper {

  fun toPagedResponse(response: CardResponse): PagedResponse<Card> {
    val cards = toCards(response.cards)
    return PagedResponse(
      data = cards,
      page = response.page,
      pageSize = response.pageSize,
      // The database pages compare this with the number of cards they stored, so skipped ones don't count
      count = cards.size,
      totalCount = response.totalCount,
    )
  }

  fun toCards(items: List<JsonElement>): List<Card> {
    return mapReadable(items) { to(ApiJson.decodeFromJsonElement<CardModel>(it)) }
  }

  fun to(model: CardModel): Card {
    return Card(
      id = model.id,
      name = model.name,
      supertype = SuperType.find(model.supertype),
      subtypes = model.subtypes ?: emptyList(),
      level = model.level,
      hp = model.hp,
      types = model.types?.map { Type.find(it) },
      evolvesFrom = model.evolvesFrom,
      evolvesTo = model.evolvesTo,
      rules = model.rules,
      ancientTrait = model.ancientTrait?.let { to(it) },
      abilities = model.abilities?.map { to(it) },
      attacks = model.attacks?.map { to(it) },
      weaknesses = model.weaknesses?.map { to(it) },
      resistances = model.resistances?.map { to(it) },
      retreatCost = model.retreatCost?.map { Type.find(it) },
      convertedRetreatCost = model.convertedRetreatCost,
      number = model.number,
      expansion = to(model.set),
      artist = model.artist,
      rarity = model.rarity,
      flavorText = model.flavorText,
      nationalPokedexNumbers = model.nationalPokedexNumbers,
      legalities = model.legalities?.let { to(it) },
      image = Card.Image(
        small = model.images.small,
        large = model.images.large,
      ),
      tcgPlayer = model.tcgplayer?.let { to(it) },
      cardMarket = model.cardmarket?.let { to(it) },
    )
  }

  private fun to(model: AbilityModel): Card.Ability {
    return Card.Ability(
      name = model.name,
      text = model.text,
      type = model.type,
    )
  }

  private fun to(model: AttackModel): Card.Attack {
    return Card.Attack(
      cost = model.cost?.map { Type.find(it) },
      name = model.name,
      text = model.text,
      damage = model.damage,
      convertedEnergyCost = model.convertedEnergyCost,
    )
  }

  private fun to(model: EffectModel): Card.Effect {
    return Card.Effect(Type.find(model.type), model.value)
  }

  fun toExpansions(items: List<JsonElement>): List<Expansion> {
    return mapReadable(items) { to(ApiJson.decodeFromJsonElement<CardSetModel>(it)) }
  }

  /**
   * Skips and logs the items that can't be decoded or mapped, so that one of them doesn't fail the whole list.
   * If none can be read the response is not what we expect, and that is still a failure.
   */
  private fun <T> mapReadable(items: List<JsonElement>, map: (JsonElement) -> T): List<T> {
    var firstError: Exception? = null
    val mapped = items.mapNotNull { item ->
      try {
        map(item)
      } catch (e: Exception) {
        firstError = firstError ?: e
        val id = (item as? JsonObject)?.get("id")
        bark(throwable = e) { "Skipping an unreadable item(id = $id)" }
        null
      }
    }
    if (mapped.isEmpty()) firstError?.let { throw it }
    return mapped
  }

  fun to(model: CardSetModel): Expansion {
    val releaseDate = model.releaseDate.apiToLocalDate()
    return Expansion(
      id = model.id,
      name = model.name,
      series = model.series,
      printedTotal = model.printedTotal ?: model.total,
      total = model.total,
      legalities = model.legalities?.let { to(it) },
      ptcgoCode = model.ptcgoCode,
      releaseDate = releaseDate,
      updatedAt = model.updatedAt?.apiToLocalDateTimeOrNull() ?: releaseDate.atTime(0, 0),
      images = Expansion.Images(
        symbol = model.images.symbol,
        logo = model.images.logo,
      ),
    )
  }

  private fun to(model: LegalitiesModel): Legalities {
    return Legalities(
      unlimited = Legality.from(model.unlimited),
      standard = Legality.from(model.standard),
      expanded = Legality.from(model.expanded),
    )
  }

  private fun to(model: TcgPlayerModel): Card.TcgPlayer {
    return Card.TcgPlayer(
      url = model.url,
      updatedAt = model.updated?.apiToLocalDate()
        // TODO abstract this cause testability blows
        ?: Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
      prices = model.prices?.let { prices ->
        Card.TcgPlayer.Prices(
          normal = prices.normal?.let(::to),
          holofoil = prices.holofoil?.let(::to),
          reverseHolofoil = prices.reverseHolofoil?.let(::to),
          firstEditionHolofoil = prices.firstEditionHolofoil?.let(::to),
          firstEditionNormal = prices.firstEditionNormal?.let(::to),
        )
      },
    )
  }

  private fun to(model: TcgPlayerModel.PriceModel): Card.TcgPlayer.Price {
    return Card.TcgPlayer.Price(
      low = model.low,
      mid = model.mid,
      high = model.high,
      market = model.market,
      directLow = model.directLow,
    )
  }

  private fun to(model: CardMarketModel): Card.CardMarket {
    return Card.CardMarket(
      url = model.url,
      updatedAt = model.updatedAt?.apiToLocalDateOrNull()
        // TODO abstract this cause testability blows
        ?: Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
      prices = model.prices?.let { prices ->
        Card.CardMarket.Prices(
          averageSellPrice = prices.averageSellPrice,
          lowPrice = prices.lowPrice,
          trendPrice = prices.trendPrice,
          germanProLow = prices.germanProLow,
          suggestedPrice = prices.suggestedPrice,
          reverseHoloSell = prices.reverseHoloSell,
          reverseHoloLow = prices.reverseHoloLow,
          reverseHoloTrend = prices.reverseHoloTrend,
          lowPriceExPlus = prices.lowPriceExPlus,
          avg1 = prices.avg1,
          avg7 = prices.avg7,
          avg30 = prices.avg30,
          reverseHoloAvg1 = prices.reverseHoloAvg1,
          reverseHoloAvg7 = prices.reverseHoloAvg7,
          reverseHoloAvg30 = prices.reverseHoloAvg30,
        )
      },
    )
  }

  private fun String.apiToLocalDate(): LocalDate = replace("/", "-").toLocalDate()

  private fun String.apiToLocalDateOrNull(): LocalDate? = try {
    apiToLocalDate()
  } catch (e: IllegalArgumentException) {
    bark(throwable = e) { "Malformed date: $this" }
    null
  }

  private fun String.apiToLocalDateTimeOrNull(): LocalDateTime? = try {
    replace("/", "-").replace(" ", "T").toLocalDateTime()
  } catch (e: IllegalArgumentException) {
    bark(throwable = e) { "Malformed date and time: $this" }
    null
  }
}
