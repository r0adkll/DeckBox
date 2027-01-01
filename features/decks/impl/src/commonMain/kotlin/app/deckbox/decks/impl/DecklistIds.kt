package app.deckbox.decks.impl

import app.deckbox.core.cards.Card
import app.deckbox.core.cards.CardKey
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.core.games.Game
import app.deckbox.features.settings.api.GameSettings.Companion.ENGLISH

/**
 * PROVISIONAL: how the expansion and number in a line of deck text become a card's id. Export and import both use it,
 * and nothing else may assume anything about how Scrydex forms an id.
 *
 * It follows the examples in Scrydex's documentation: a card's id is `<expansion id>-<number>`, and the id of a
 * Japanese expansion ends in `_ja`. Neither was checked against the real API. The spike (#425) has to confirm both.
 */
internal object DecklistIds {

  private const val JAPANESE = "ja"
  private const val JAPANESE_SUFFIX = "_$JAPANESE"

  fun cardKey(expansion: ExpansionKey, number: String): CardKey =
    CardKey.of(expansion.game, expansion.language, "${expansion.id}-$number")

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
