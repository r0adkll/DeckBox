package app.deckbox.features.decks.api.import

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.games.Game

/**
 * Reads deck text. Use one instance for as long as the user edits a text: it remembers which cards were not found, so
 * that they are not asked for again at each change.
 */
interface DeckTextParser {

  /**
   * Finds the cards of a deck list of [game], one line at a time.
   *
   * Expansions and cards that are stored cost no request. For the others it makes one request for the list of expansions
   * and one for every 100 cards of a language, and never one for each card. In direct mode these spend the user's
   * credits, so do not call this at every key press.
   *
   * A request that fails is not an error of its own: the lines that needed it are marked as not found.
   */
  suspend fun parse(game: Game, text: String): DeckSpec
}

/**
 * The resulting parsed (or otherwise) spec for an entire deck list text block.
 * @param originalText the original text that was parsed
 * @param content the parsed result, or failure states if unable to be parsed.
 */
data class DeckSpec(
  val originalText: String = "",
  val content: Content = Content.Empty,
) {

  /** Whether the text has cards and every one of them was found. */
  val canImport: Boolean
    get() {
      if (content !is Content.Parsed) return false
      return cards.isNotEmpty() && content.cards.none { it.validation is CardSpec.Validation.Failure }
    }

  val cards: List<Stacked<Card>>
    get() = (content as? Content.Parsed)
      ?.cards
      ?.mapNotNull {
        (it.validation as? CardSpec.Validation.Success)?.card
      } ?: emptyList()

  sealed interface Content {
    data object Empty : Content

    data class Parsed(
      val cards: List<CardSpec>,
    ) : Content

    data object Invalid : Content
  }
}

/**
 * The parsed spec for each line in a deck list that details the card information
 * in the deck. This information must be loaded and validated to be imported into the user's
 * list of decks.
 *
 * @param line the original text parsed into this spec
 * @param result the result of parsing the [line] into a spec
 * @param validation the result of loading the spec information from our data source
 */
data class CardSpec(
  val line: String,
  val result: ParseResult,
  val validation: Validation = Validation.None,
) {

  sealed interface ParseResult {
    data class Success(
      val count: Int,
      val name: String?,
      val setCode: String,
      val setNumber: String,
    ) : ParseResult

    sealed interface Error : ParseResult {
      /** The line does not start with the number of copies, which is at least 1. Headings are such lines. */
      data object MissingCount : Error
      data object Invalid : Error
    }
  }

  sealed interface Validation {
    data object None : Validation

    data class Success(
      val card: Stacked<Card>,
    ) : Validation

    sealed interface Failure : Validation {
      data class InvalidSetCode(val setCode: String) : Failure
      data class InvalidNumber(val setCode: String, val setNumber: String) : Failure
    }
  }
}
