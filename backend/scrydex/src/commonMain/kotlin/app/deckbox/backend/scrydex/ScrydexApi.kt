package app.deckbox.backend.scrydex

import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexPokemonCard
import app.deckbox.backend.scrydex.dto.ScrydexUsage
import kotlinx.coroutines.flow.Flow

/**
 * The requests to Scrydex that the server and direct mode make. Design 0002, "Direct mode". Pokémon is the only game so
 * far.
 *
 * - Every failure is a [ScrydexException].
 * - **A cancelled call throws `CancellationException`**, as any suspending call does. Its request may have been sent by
 *   then, so the caller must count it as spent.
 * - **A request is never repeated here**, because a failed one usually costs a credit too. Each costs 1 credit, except for
 *   [usage], and each call is one request, except for [expansionPages].
 * - Cards always come with their prices, which cost nothing extra.
 * - A `language` is Scrydex's code in lower case: `en` or `ja`. Anything but lower-case letters is refused.
 * - Pages have [PAGE_SIZE] items.
 */
interface ScrydexApi {

  suspend fun expansions(language: String, page: Int = 1): Result<ScrydexResponse<ScrydexPage<ScrydexExpansion>>>

  /**
   * All pages of [expansions] from [firstPage] on, one request each. A page is requested only when the one before it has
   * been collected. The flow ends after the last page or after the first failure, so the pages before it are not lost
   * and a later call can go on from there.
   *
   * **The flow is cold: collecting it again sends, and pays for, every request again.**
   */
  fun expansionPages(
    language: String,
    firstPage: Int = 1,
  ): Flow<Result<ScrydexResponse<ScrydexPage<ScrydexExpansion>>>>

  suspend fun expansionCards(
    language: String,
    expansionId: String,
    page: Int = 1,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>>

  /**
   * The cards that [q] finds, or all cards without it.
   *
   * @param language null for cards in every language
   * @param q in Scrydex's query syntax, not encoded
   * @param orderBy field names with a comma between them, and a `-` before one that is descending
   */
  suspend fun cards(
    language: String?,
    q: String? = null,
    orderBy: String? = null,
    page: Int = 1,
  ): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>>

  /**
   * The cards with these [ids], in any language and order. One that Scrydex does not have is missing from the answer.
   *
   * @param ids 1 to [PAGE_SIZE]
   */
  suspend fun cardsById(ids: Collection<String>): Result<ScrydexResponse<ScrydexPage<ScrydexPokemonCard>>>

  suspend fun card(id: String): Result<ScrydexResponse<ScrydexPokemonCard>>

  /**
   * What the account has used in this billing period. Costs no credit.
   *
   * @param key the key to check. Null for the one that every other request is sent with.
   */
  suspend fun usage(key: ScrydexKey? = null): Result<ScrydexResponse<ScrydexUsage>>

  companion object {
    /** The most that Scrydex returns in one answer. */
    const val PAGE_SIZE = 100

    /**
     * Whether [text] can stand in a path and in a query, as the id of a card or an expansion. A request with one that
     * cannot is [refused][ScrydexException.Refused], so that no credit is spent on it.
     */
    fun canBeId(text: String): Boolean =
      text.any { it.isLetterOrDigit() } && text.none { it.isWhitespace() || it.isISOControl() || it in "\"*\\/" }
  }
}
