package app.deckbox.features.boosterpacks.impl.ids

import app.deckbox.core.di.UserScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

interface BoosterPackIdGenerator {
  fun generate(): String
}

@ContributesBinding(UserScope::class)
@Inject
class UuidBoosterPackIdGenerator : BoosterPackIdGenerator {

  @OptIn(ExperimentalUuidApi::class)
  override fun generate(): String {
    return Uuid.random().toString()
  }
}
