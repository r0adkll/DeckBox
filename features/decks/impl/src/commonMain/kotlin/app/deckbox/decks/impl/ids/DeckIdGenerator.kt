package app.deckbox.decks.impl.ids

import app.deckbox.core.di.UserScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

interface DeckIdGenerator {
  fun generate(): String
}

@ContributesBinding(UserScope::class)
@Inject
class UuidDeckIdGenerator : DeckIdGenerator {

  @OptIn(ExperimentalUuidApi::class)
  override fun generate(): String {
    return Uuid.random().toString()
  }
}
