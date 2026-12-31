package app.deckbox.features.settings.api

import app.deckbox.core.cards.CardTextMode
import app.deckbox.core.games.Game
import kotlinx.coroutines.flow.StateFlow

/**
 * Which card languages one user has on, and how cards in them are shown. Design 0005, section 3.
 *
 * A language is a lower-case code, such as `ja`. Each user session has its own settings.
 */
interface GameSettings {

  /** The languages of [game] that are on. [ENGLISH] always is; any other only while the game offers it. */
  fun enabledLanguages(game: Game): Set<String>
  fun observeEnabledLanguages(game: Game): StateFlow<Set<String>>

  /**
   * Switches a language of [game] on or off. [ENGLISH], and a language the game does not offer, stay as they are.
   *
   * Switching off the language of [searchLanguage] resets that to [ENGLISH]. Nothing but settings changes: cards in
   * the language stay in decks and the collection.
   */
  fun setLanguageEnabled(game: Game, language: String, enabled: Boolean)

  /** The language that Browse and Expansions last showed [game] in. Always one of [enabledLanguages]. */
  fun searchLanguage(game: Game): String
  fun observeSearchLanguage(game: Game): StateFlow<String>

  /** Does nothing if [language] is not on. */
  fun setSearchLanguage(game: Game, language: String)

  /** The rules text shown on cards that are not in English. Their printed name is always shown. */
  var cardTextMode: CardTextMode
  fun observeCardTextMode(): StateFlow<CardTextMode>

  /** Whether the tip about Japanese cards is done with. It also becomes true once Japanese is switched on. */
  var japaneseTipDone: Boolean
  fun observeJapaneseTipDone(): StateFlow<Boolean>

  /** Removes the stored values, so that every observer receives the defaults. */
  fun reset()

  companion object {
    const val ENGLISH = "en"
    const val JAPANESE = "ja"
  }
}
