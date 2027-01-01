package app.deckbox.ui.expansions.detail

import app.deckbox.backend.contract.search.CardQuery
import app.deckbox.backend.contract.search.Clause
import app.deckbox.backend.contract.search.SearchSchema
import app.deckbox.backend.contract.search.Sort
import app.deckbox.backend.contract.search.searchSchemaOf
import app.deckbox.core.cards.ExpansionKey
import app.deckbox.features.cards.api.catalog.CardListing
import app.deckbox.games.api.ControlHint
import app.deckbox.games.api.FilterPresentation
import app.deckbox.ui.filter.sheet.FieldSelection
import app.deckbox.ui.filter.sheet.SearchFilter
import app.deckbox.ui.filter.sheet.toClauses

/**
 * The filter of one expansion's cards, which searches within it.
 *
 * @property schema what the user can filter by. It leaves out the expansion, which [isExpansion] fixes
 */
internal class ExpansionFilter private constructor(
  private val expansion: ExpansionKey,
  val schema: SearchSchema,
  private val isExpansion: List<Clause>,
) {

  /**
   * The expansion as it is without a filter, and otherwise a search. In direct mode that costs a credit, where the
   * expansion is mostly stored already.
   */
  fun listing(filter: SearchFilter): CardListing {
    val clauses = filter.toClauses(schema)
    if (clauses.isEmpty()) return CardListing.OfExpansion(expansion)
    return CardListing.Search(
      game = expansion.game,
      language = expansion.language,
      // By place in the expansion, as they are without a filter
      query = CardQuery(clauses = isExpansion + clauses, sort = Sort.Number),
    )
  }

  companion object {
    /** Null when the game of [expansion] cannot be searched by expansion. */
    fun of(expansion: ExpansionKey, presentation: Map<String, FilterPresentation>): ExpansionFilter? {
      val schema = searchSchemaOf(expansion.game.slug) ?: return null
      val field = schema.fields.find { presentation[it.id]?.control == ControlHint.Expansion } ?: return null
      val isExpansion = SearchFilter()
        .select(field.id, FieldSelection.Values(setOf(expansion.id)))
        .toClauses(schema)
      if (isExpansion.isEmpty()) return null
      return ExpansionFilter(expansion, schema.copy(fields = schema.fields - field), isExpansion)
    }
  }
}
