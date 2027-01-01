package app.deckbox.network.test

import app.deckbox.network.direct.DirectModeUsage
import app.deckbox.network.direct.DirectModeUsage.Companion.DEFAULT_DAILY_CREDIT_LIMIT
import app.deckbox.network.direct.DirectUsage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [DirectModeUsage] with the default limit of production. Nothing counts by itself: set [spentToday]. */
class FakeDirectModeUsage : DirectModeUsage {

  private val usage = MutableStateFlow(DirectUsage(spentToday = 0, limit = DEFAULT_DAILY_CREDIT_LIMIT))

  var spentToday: Int
    get() = usage.value.spentToday
    set(value) = usage.update { it.copy(spentToday = value) }

  override var dailyCreditLimit: Int?
    get() = usage.value.limit
    set(value) = usage.update { it.copy(limit = value) }

  override fun observe(): StateFlow<DirectUsage> = usage.asStateFlow()

  override fun reset() {
    dailyCreditLimit = DEFAULT_DAILY_CREDIT_LIMIT
  }
}
