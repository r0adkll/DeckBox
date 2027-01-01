package app.deckbox.features.boosterpacks.ui.list

import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.games.Game
import app.deckbox.core.logging.LogPriority
import app.deckbox.core.logging.bark
import app.deckbox.features.boosterpacks.api.user.BoosterPackSummary
import app.deckbox.features.boosterpacks.api.user.UserBoosterPackRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** The packs of [game], the last changed first. */
internal fun UserBoosterPackRepository.observeBoosterPacks(
  game: Game,
): Flow<LoadState<out ImmutableList<BoosterPackSummary>>> = observeBoosterPacks()
  .map<_, LoadState<out ImmutableList<BoosterPackSummary>>> { packs ->
    LoadState.Loaded(packs.filter { it.boosterPack.game == game }.toImmutableList())
  }
  .catch { e ->
    bark("BoosterPacks", LogPriority.ERROR, throwable = e) { "Could not load the booster packs" }
    emit(LoadState.Error)
  }
