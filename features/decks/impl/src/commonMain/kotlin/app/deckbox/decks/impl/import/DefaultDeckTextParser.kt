package app.deckbox.decks.impl.import

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardAttributes
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.Expansion
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.cards.stack
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.catalog.askedByUser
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
import app.deckbox.features.decks.api.import.LookUpCost
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH
import app.deckbox.network.direct.CreditCosts
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

  /** The text can change during a [lookUp], and two calls must not ask for the same cards. */
  private val mutex = Mutex()

  override suspend fun parse(game: Game, text: String): DeckSpec =
    resolve(game, text, mayRequest = mode == CatalogMode.Backend)

  override suspend fun lookUp(game: Game, text: String): DeckSpec =
    askedByUser { resolve(game, text, mayRequest = true) }

  private suspend fun resolve(game: Game, text: String, mayRequest: Boolean): DeckSpec =
    withContext(dispatcherProvider.computation) {
      if (text.isEmpty()) DeckSpec(text) else mutex.withLock { resolveLines(game, text, mayRequest) }
    }

  private suspend fun resolveLines(game: Game, text: String, mayRequest: Boolean): DeckSpec {
    val specs = text.split(NewlineRegex).map(::parseLine)
    val lines = specs.mapNotNull { it.result as? ParseResult.Success }.distinct()
    val expansions = findExpansions(game, lines.mapTo(mutableSetOf()) { it.setCode }, mayRequest)
    val candidates = lines.associateWith { line ->
      Candidates(line.name, expansions.withCode(line.setCode).map { DecklistIds.cardKey(it, line.setNumber) })
    }
    val found = findCards(candidates.values, mayRequest)
    val cards = found.cards

    // The lines for which a request can still change the outcome
    val open = candidates.filter { (_, candidate) ->
      if (candidate.keys.isEmpty()) !expansions.isCurrent else candidate.missingFrom(cards).any { it !in notFound }
    }.keys
    val validations = candidates.mapValues { (line, candidate) ->
      val card = candidate.bestOf(cards)
      when {
        line in open -> Validation.None
        candidate.keys.isEmpty() -> Validation.Failure.InvalidSetCode(line.setCode)
        card == null && candidate.isShared -> Validation.Failure.InvalidNameAndNumber(line.setCode, line.setNumber)
        // A deck cannot store a card that this build cannot read
        card == null || card.attributes == CardAttributes.Unreadable ->
          Validation.Failure.InvalidNumber(line.setCode, line.setNumber)
        else -> Validation.Success(card.stack(line.count))
      }
    }

    return DeckSpec(
      originalText = text,
      content = DeckSpec.Content.Parsed(
        specs.map { spec -> validations[spec.result]?.let { spec.copy(validation = it) } ?: spec },
      ),
      canLookUp = mode == CatalogMode.Direct && open.isNotEmpty() &&
        validations.none { (line, validation) -> line !in open && validation is Validation.Failure },
      lookUpCost = if (mode == CatalogMode.Direct && open.isNotEmpty()) {
        lookUpCost(open.map(candidates::getValue), expansions, cards)
      } else {
        null
      },
      // A request that worked leaves nothing open
      isLookUpFailed = mayRequest && open.isNotEmpty(),
      lookUpFailure = (expansions.failure ?: found.failure).takeIf { mayRequest && open.isNotEmpty() },
    )
  }

  /**
   * What the requests for the [open] lines cost. An estimate, because the cards of a line whose expansion is not in the
   * list are not known, so each such line counts as one English card. The list is taken to be as long as the stored one,
   * however old that is. Without one it has at least a page.
   */
  private fun lookUpCost(open: List<Candidates>, expansions: Expansions, cards: Map<CardKey, Card>): LookUpCost {
    val (unknown, known) = open.partition { it.keys.isEmpty() }
    val missing = known.flatMap { it.missingFrom(cards) }.toSet() - notFound
    val counts = missing.groupingBy { it.language }.eachCount().toMutableMap()
    if (unknown.isNotEmpty()) counts[ENGLISH] = (counts[ENGLISH] ?: 0) + unknown.size
    val list = if (unknown.isEmpty()) 0 else CreditCosts.expansionList(expansions.englishCount)
    return LookUpCost(
      credits = list + counts.values.sumOf(CreditCosts::cardBatches),
      isMinimum = unknown.isNotEmpty() && expansions.englishCount == 0,
    )
  }

  private suspend fun findExpansions(game: Game, setCodes: Set<String>, mayRequest: Boolean): Expansions {
    val japanese = setCodes.mapNotNull { code -> DecklistIds.japaneseExpansion(game, code)?.let { code to it } }.toMap()
    val englishCodes = setCodes - japanese.keys
    if (englishCodes.isEmpty()) return Expansions(japanese, emptyList(), isCurrent = true)

    fun List<Expansion>.haveAll() = englishCodes.all { withCode(it).isNotEmpty() }
    return try {
      // In direct mode a list that is missing is fetched below, as what the user asked for
      val stored = if (mayRequest && mode == CatalogMode.Backend) {
        expansionRepository.observeExpansions(game, ENGLISH).first()
      } else {
        expansionRepository.observeStoredExpansions(game, ENGLISH).first()
      }
      // The list can be older than an expansion in the text
      val isStale = stored?.freshness?.isStale(fatherTime.nowInstant()) ?: true
      if (isStale && mayRequest && stored?.value?.haveAll() != true) {
        val failure = expansionRepository.refreshExpansions(game, ENGLISH).exceptionOrNull()
        val list = if (failure == null) expansionRepository.observeExpansions(game, ENGLISH).first() else stored
        Expansions(japanese, list?.value.orEmpty(), isCurrent = failure == null, failure)
      } else {
        Expansions(japanese, stored?.value.orEmpty(), isCurrent = !isStale)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      bark(throwable = e) { "Error loading expansions: $englishCodes" }
      Expansions(japanese, emptyList(), isCurrent = false, failure = e)
    }
  }

  /**
   * The expansions that a text can mean.
   *
   * @property japanese by the text that stands for them
   * @property isCurrent whether a code that is not in [english] is known not to exist
   * @property failure why the list could not be fetched
   */
  private class Expansions(
    private val japanese: Map<String, ExpansionKey>,
    private val english: List<Expansion>,
    val isCurrent: Boolean,
    val failure: Throwable? = null,
  ) {
    val englishCount: Int get() = english.size

    /** Several can share a code, such as a subset with its parent. */
    fun withCode(code: String): List<ExpansionKey> = japanese[code]?.let(::listOf) ?: english.withCode(code)
  }

  /** @property failure why others could not be fetched */
  private class FoundCards(val cards: Map<CardKey, Card>, val failure: Throwable? = null)

  /** The stored cards of [candidates], after one request for all that are missing if [mayRequest]. */
  private suspend fun findCards(candidates: Collection<Candidates>, mayRequest: Boolean): FoundCards = try {
    val keys = candidates.flatMap { it.keys }.distinct()
    val stored = storedCards(keys)
    val wanted = candidates.flatMap { it.missingFrom(stored) }.toSet() - notFound
    if (wanted.isEmpty() || !mayRequest) {
      FoundCards(stored)
    } else {
      val result = cardRepository.refresh(wanted.toList(), withPrices = false)
        .onFailure { bark(throwable = it) { "Error loading cards: $wanted" } }
      val loaded = storedCards(keys)
      if (result.isSuccess) notFound += wanted - loaded.keys
      FoundCards(loaded, result.exceptionOrNull())
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    bark(throwable = e) { "Error reading stored cards" }
    FoundCards(emptyMap(), e)
  }

  private suspend fun storedCards(keys: List<CardKey>): Map<CardKey, Card> =
    if (keys.isEmpty()) emptyMap() else cardRepository.observeCards(keys).first().associate { it.card.key to it.card }

  /**
   * The cards that a line can mean: one for each expansion with its code. When there are several, the line means the one
   * with its name, or, without a name, the only one that exists. Otherwise it means none, because a card that is not
   * found is better than the wrong card in the deck. With one expansion the name is not checked.
   */
  private class Candidates(name: String?, val keys: List<CardKey>) {

    private val name = name?.let(::looseName)

    val isShared: Boolean get() = keys.size > 1

    /** The candidates that are not in [cards] and can still change which card the line means. */
    fun missingFrom(cards: Map<CardKey, Card>): List<CardKey> {
      val isSettled = if (name == null) keys.count { it in cards } > 1 else named(cards) != null
      return if (isSettled) emptyList() else keys.filterNot { it in cards }
    }

    fun bestOf(cards: Map<CardKey, Card>): Card? = when {
      !isShared -> keys.firstNotNullOfOrNull { cards[it] }
      name == null -> keys.mapNotNull { cards[it] }.singleOrNull()
      else -> named(cards)
    }

    private fun named(cards: Map<CardKey, Card>): Card? = name?.let {
      keys.mapNotNull { cards[it] }
        .find { card -> looseName(card.name) == name || card.nameEn?.let(::looseName) == name }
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

/** By code, or by id, which an export has where it knows no code. */
private fun List<Expansion>.withCode(code: String): List<ExpansionKey> =
  filter { it.code.equals(code, ignoreCase = true) }
    .ifEmpty { filter { it.key.id.equals(code, ignoreCase = true) } }
    .map { it.key }
