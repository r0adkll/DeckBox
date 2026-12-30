package app.deckbox.features.cards.test.usecase

import app.deckbox.core.model.Card
import app.deckbox.core.model.ExpansionId
import app.deckbox.features.cards.api.usecase.BasicEnergyUseCase

class FakeBasicEnergyUseCase : BasicEnergyUseCase {

  var result: Result<List<Card>> = Result.success(emptyList())
  val requestedExpansionIds = mutableListOf<ExpansionId>()

  override suspend fun execute(expansionId: ExpansionId): Result<List<Card>> {
    requestedExpansionIds += expansionId
    return result
  }
}
