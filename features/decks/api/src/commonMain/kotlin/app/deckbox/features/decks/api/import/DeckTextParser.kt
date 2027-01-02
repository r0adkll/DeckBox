package app.deckbox.features.decks.api.import

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.Stacked
import app.deckbox.core.catalog.CatalogMode
import app.deckbox.core.games.Game

/**
 * Reads deck text. Use one instance for as long as the user edits a text: it remembers which cards were not found, so
 * that they are not asked for again at each change.
 *
 * Expansions and cards that are stored cost no request. For the others there is one request for the list of expansions
 * and one for every 100 cards of a language, and never one for each card.
 *
 * When a request fails, the lines that needed it keep [CardSpec.Validation.None] and the result says so with
 * [DeckSpec.isLookUpFailed]. They are not marked as not found, because nothing is known about their cards.
 */
interface DeckTextParser {

  /**
   * Finds the cards of a deck list of [game], while the user edits it.
   *
   * In [CatalogMode.Backend] this makes the requests it needs, so do not call it at every key press. In
   * [CatalogMode.Direct], where they spend the user's credits, it makes none: a line that needs one keeps
   * [CardSpec.Validation.None], and [DeckSpec.canLookUp] says whether [lookUp] can find it
   * and [DeckSpec.lookUpCost] what that costs.
   */
  suspend fun parse(game: Game, text: String): DeckSpec

  /** As [parse], with the requests it needs in both modes. Call it only when the user asked for the import. */
  suspend fun lookUp(game: Game, text: String): DeckSpec
}

/**
 * The resulting parsed (or otherwise) spec for an entire deck list text block.
 * @param originalText the original text that was parsed
 * @param content the parsed result, or failure states if unable to be parsed.
 * @param canLookUp whether [DeckTextParser.lookUp] may find every card that is missing. Only in [CatalogMode.Direct],
 * and not if a card is known not to exist, because then the requests would be spent on a text that cannot be imported.
 * @param lookUpCost what [DeckTextParser.lookUp] costs the user, which has to be shown before it is called. Only in
 * [CatalogMode.Direct], and null if it would make no request
 * @param isLookUpFailed whether a request for the text was made and failed, so that [DeckTextParser.lookUp] may find more
 * @param lookUpFailure why, for whoever calls [DeckTextParser.lookUp] again. The first, if there are several
 */
data class DeckSpec(
  val originalText: String = "",
  val content: Content = Content.Empty,
  val canLookUp: Boolean = false,
  val lookUpCost: LookUpCost? = null,
  val isLookUpFailed: Boolean = false,
  val lookUpFailure: Throwable? = null,
) {

  /** Whether the text has cards and every one of them was looked up and found. */
  val canImport: Boolean
    get() {
      if (content !is Content.Parsed) return false
      val lines = content.cards.filter { it.result is CardSpec.ParseResult.Success }
      return lines.isNotEmpty() && lines.all { it.validation is CardSpec.Validation.Success }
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
 * An estimate, because which cards a line means is not always known before its expansion is.
 *
 * @property credits what it costs if every card exists
 * @property isMinimum whether it can cost more, because the list of expansions has to be fetched and how long that is
 * is not known. The user has to be told
 */
data class LookUpCost(val credits: Int, val isMinimum: Boolean = false)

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
    /** Not a card, or not looked up yet, which says nothing about whether the card exists. */
    data object None : Validation

    data class Success(
      val card: Stacked<Card>,
    ) : Validation

    sealed interface Failure : Validation {
      data class InvalidSetCode(val setCode: String) : Failure
      data class InvalidNumber(val setCode: String, val setNumber: String) : Failure

      /**
       * No card has this name and number. Only for a code that several expansions share, where the name says which
       * card is meant.
       */
      data class InvalidNameAndNumber(val setCode: String, val setNumber: String) : Failure
    }
  }
}
