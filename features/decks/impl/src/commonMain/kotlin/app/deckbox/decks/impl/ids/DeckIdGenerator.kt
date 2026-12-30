package app.deckbox.decks.impl.ids

import app.deckbox.core.di.MergeAppScope
import com.r0adkll.kotlininject.merge.annotations.ContributesBinding
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import me.tatarka.inject.annotations.Inject

interface DeckIdGenerator {
  fun generate(): String
}

@ContributesBinding(MergeAppScope::class)
@Inject
class UuidDeckIdGenerator : DeckIdGenerator {

  @OptIn(ExperimentalUuidApi::class)
  override fun generate(): String {
    return Uuid.random().toString()
  }
}
