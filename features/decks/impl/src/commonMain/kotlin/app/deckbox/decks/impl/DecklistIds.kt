package app.deckbox.decks.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH

/**
 * How a line of deck text stands for a card's id: the expansion, and what follows the expansion's id and a hyphen in the
 * card's id. Export and import both use it, and nothing else may assume anything about how Scrydex forms an id.
 *
 * The form was checked against the real API: a card's id is `<expansion id>-<end>`, and the id of a Japanese expansion
 * ends in `_ja`. The end is the card's number on nearly all cards, but not on all: it is `4_A` for a card with the
 * number 4 in Celebrations' Classic Collection. See `docs/research/scrydex-live-verification.md`.
 */
internal object DecklistIds {

  private const val JAPANESE = "ja"
  private const val JAPANESE_SUFFIX = "_$JAPANESE"

  fun cardKey(expansion: ExpansionKey, idEnd: String): CardKey =
    CardKey.of(expansion.game, expansion.language, "${expansion.id}-$idEnd")

  /** The last part of the line for [card], from which [cardKey] makes its id again. */
  fun idEnd(card: Card): String = card.key.id.substringAfter("${card.expansion.key.id}-", card.number)

  /**
   * The Japanese expansion that [text] is the id of, or null if it cannot be one. An id is enough to ask for its cards,
   * so this needs no list of the Japanese expansions.
   */
  fun japaneseExpansion(game: Game, text: String): ExpansionKey? =
    if (text.endsWith(JAPANESE_SUFFIX)) ExpansionKey.of(game, JAPANESE, text) else null

  /**
   * What stands for the card's expansion in deck text: its code, which other tools know. A card that is not English has
   * the expansion's id instead, and so has one whose code is not known. Design 0006, section 2, and design 0001,
   * section 8.
   */
  fun expansionText(card: Card): String {
    val expansion = card.expansion
    return expansion.code?.takeIf { card.language == ENGLISH } ?: expansion.key.id
  }
}
