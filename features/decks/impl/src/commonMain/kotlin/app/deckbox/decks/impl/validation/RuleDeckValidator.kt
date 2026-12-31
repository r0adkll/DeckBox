package app.deckbox.decks.impl.validation

import app.deckbox.core.cards.Stacked
import app.deckbox.core.coroutines.DispatcherProvider
import app.deckbox.core.di.AppScope
import app.deckbox.core.model.Card
import app.deckbox.decks.impl.validation.rules.Rule
import app.deckbox.features.decks.api.validation.DeckValidation
import app.deckbox.features.decks.api.validation.DeckValidator
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.withContext

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class RuleDeckValidator(
  private val deckRules: Set<Rule>,
  private val dispatcherProvider: DispatcherProvider,
) : DeckValidator {

  override suspend fun validate(cards: List<Stacked<Card>>): DeckValidation {
    return withContext(dispatcherProvider.computation) {
      DeckValidation(
        isEmpty = cards.isEmpty(),
        deckRules.map { it.check(cards) },
      )
    }
  }
}
