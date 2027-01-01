package app.deckbox.network.direct

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Counts nothing, and has no limit to reach. For app graphs that do not link direct mode. */
object NoDirectModeUsage : DirectModeUsage {

  private val usage = MutableStateFlow(DirectUsage(spentToday = 0, limit = null)).asStateFlow()

  /** Always null. Setting it does nothing. */
  override var dailyCreditLimit: Int?
    get() = null
    set(_) = Unit

  override fun observe(): StateFlow<DirectUsage> = usage

  override fun reset() = Unit
}
