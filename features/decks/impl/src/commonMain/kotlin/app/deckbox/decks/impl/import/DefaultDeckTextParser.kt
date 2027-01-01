package app.deckbox.decks.impl.import

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.games.Game
import app.deckbox.core.logging.bark
import app.deckbox.core.time.FatherTime
import app.deckbox.core.time.nowInstant
import app.deckbox.decks.impl.DecklistIds
import app.deckbox.expansions.catalog.CatalogExpansionRepository
import app.deckbox.features.cards.api.catalog.CatalogCardRepository
import app.deckbox.features.decks.api.import.CardSpec
import app.deckbox.features.decks.api.import.CardSpec.ParseResult
import app.deckbox.features.decks.api.import.CardSpec.Validation
import app.deckbox.features.decks.api.import.DeckSpec
import app.deckbox.features.decks.api.import.DeckTextParser
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// TODO: This is very hard-coded and prone to breaking. We should find a more robust way of identifying basic energy
//  card sets. OR add robust alerting/messaging so that when this breaks we can patch accordingly
private const val DefaultEnergySetCode = "SVE"

/**
 * Deck lists will tend to add these as a form of basic energy in the lists:
 *
 * `4 Fire Energy 2`
 *
 * which is not easily parcelable. This is a constant to identify these and then replace them with a set code
 * that can be associated with the desired basic energy card.
 *
 * @see DefaultEnergySetCode
 */
private const val GenericEnergySetCode = "Energy"

/** It has no scope, so each screen has its own. See [DeckTextParser]. */
@ContributesBinding(AppScope::class)
@Inject
class DefaultDeckTextParser(
  private val cardRepository: CatalogCardRepository,
  private val expansionRepository: CatalogExpansionRepository,
  private val mode: CatalogMode,
  private val fatherTime: FatherTime,
  private val dispatcherProvider: DispatcherProvider,
) : DeckTextParser {

  /** Cards that were asked for and do not exist. */
  private val notFound = mutableSetOf<CardKey>()

  override suspend fun parse(game: Game, text: String): DeckSpec = withContext(dispatcherProvider.computation) {
    if (text.isEmpty()) return@withContext DeckSpec(text, DeckSpec.Content.Empty)

    val specs = text.split(NewlineRegex).map(::parseLine)
    val lines = specs.mapNotNull { it.result as? ParseResult.Success }.distinct()
    val expansions = findExpansions(game, lines.mapTo(mutableSetOf()) { it.setCode })
    val candidates = lines.associateWith { line ->
      Candidates(line.name, expansions.getValue(line.setCode).map { DecklistIds.cardKey(it, line.setNumber) })
    }
    val cards = findCards(candidates.values)

    DeckSpec(
      originalText = text,
      content = DeckSpec.Content.Parsed(
        specs.map { spec ->
          val line = spec.result as? ParseResult.Success ?: return@map spec
          val candidate = candidates.getValue(line)
          val card = candidate.bestOf(cards)
          spec.copy(
            validation = when {
              candidate.keys.isEmpty() -> Validation.Failure.InvalidSetCode(line.setCode)
              // A deck cannot store a card that this build cannot read
              card == null || card.attributes == CardAttributes.Unreadable ->
                Validation.Failure.InvalidNumber(line.setCode, line.setNumber)
              else -> Validation.Success(card.stack(line.count))
            },
          )
        },
      ),
    )
  }

  /** The expansions that each of [setCodes] can stand for. Several can share a code, such as a subset with its parent. */
  private suspend fun findExpansions(game: Game, setCodes: Set<String>): Map<String, List<ExpansionKey>> {
    val japanese = setCodes.associateWith { DecklistIds.japaneseExpansion(game, it) }
    val englishCodes = setCodes.filter { japanese[it] == null }
    val english = if (englishCodes.isEmpty()) emptyList() else englishExpansions(game, englishCodes)
    return japanese.mapValues { (code, key) -> if (key != null) listOf(key) else english.withCode(code) }
  }

  private suspend fun englishExpansions(game: Game, codes: List<String>): List<Expansion> = try {
    val stored = expansionRepository.observeExpansions(game, ENGLISH).first()
    // The list can be older than an expansion in the text. Only where asking again is free
    val isOutdated = codes.any { stored.value.withCode(it).isEmpty() } &&
      mode.refetches(stored.freshness, fatherTime.nowInstant())
    if (isOutdated && expansionRepository.refreshExpansions(game, ENGLISH).isSuccess) {
      expansionRepository.observeExpansions(game, ENGLISH).first().value
    } else {
      stored.value
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    bark(throwable = e) { "Error loading expansions: $codes" }
    emptyList()
  }

  /** By code, or by id, which an export has where it knows no code. */
  private fun List<Expansion>.withCode(code: String): List<ExpansionKey> =
    filter { it.code.equals(code, ignoreCase = true) }
      .ifEmpty { filter { it.key.id.equals(code, ignoreCase = true) } }
      .map { it.key }

  /** The cards of [candidates], from what is stored and then, all together, from the catalog. */
  private suspend fun findCards(candidates: Collection<Candidates>): Map<CardKey, Card> = try {
    val keys = candidates.flatMap { it.keys }.distinct()
    val stored = storedCards(keys)
    val wanted = candidates.filterNot { it.isSettledBy(stored) }.flatMap { it.keys }.toSet() - stored.keys - notFound
    if (wanted.isEmpty()) {
      stored
    } else {
      val result = cardRepository.refresh(wanted.toList(), withPrices = false)
        .onFailure { bark(throwable = it) { "Error loading cards: $wanted" } }
      storedCards(keys).also { loaded ->
        if (result.isSuccess) notFound += wanted - loaded.keys
      }
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    bark(throwable = e) { "Error reading stored cards" }
    emptyMap()
  }

  private suspend fun storedCards(keys: List<CardKey>): Map<CardKey, Card> =
    if (keys.isEmpty()) emptyMap() else cardRepository.observeCards(keys).first().associate { it.card.key to it.card }

  /** The cards that a line can mean: one for each expansion with its code. */
  private class Candidates(private val name: String?, val keys: List<CardKey>) {

    /** Whether the line's card is among [cards] for sure, so that the candidates that are not need no request. */
    fun isSettledBy(cards: Map<CardKey, Card>): Boolean = keys.all { it in cards } || named(cards) != null

    fun bestOf(cards: Map<CardKey, Card>): Card? = named(cards) ?: keys.firstNotNullOfOrNull { cards[it] }

    private fun named(cards: Map<CardKey, Card>): Card? = name?.let {
      keys.mapNotNull { cards[it] }
        .find { it.name.equals(name, ignoreCase = true) || it.nameEn.equals(name, ignoreCase = true) }
    }
  }

  private fun parseLine(line: String): CardSpec {
    // Some tools, and earlier versions of this app, write each card as a list item
    val parts = line.trim().split(WhitespaceRegex).let { if (it.first() == "*") it.drop(1) else it }
    val count = parts.firstOrNull()?.toIntOrNull()?.takeIf { it > 0 }
    val result = when {
      parts.size < MIN_PARTS -> ParseResult.Error.Invalid
      count == null -> ParseResult.Error.MissingCount
      else -> ParseResult.Success(count, parts.namePart(), parts.setCodePart(), parts.last())
    }
    return CardSpec(line, result)
  }

  private fun List<String>.setCodePart(): String = get(size - 2).let {
    if (it == GenericEnergySetCode) {
      DefaultEnergySetCode
    } else {
      it
    }
  }

  private fun List<String>.namePart(): String? {
    // If the line is 3 parts, then the assumption is that here is no name
    if (size <= MIN_PARTS) return null
    return subList(1, size - 2).joinToString(separator = " ")
  }

  private companion object {
    val NewlineRegex = "\\r?\\n".toRegex()
    val WhitespaceRegex = "\\s+".toRegex()
    const val MIN_PARTS = 3
  }
}
