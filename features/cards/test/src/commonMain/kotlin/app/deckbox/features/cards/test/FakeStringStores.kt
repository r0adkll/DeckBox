package app.deckbox.features.cards.test

import app.deckbox.features.cards.api.RarityStore
import app.deckbox.features.cards.api.SubtypeStore

class FakeRarityStore(var rarities: List<String> = emptyList()) : RarityStore {
  override suspend fun get(): List<String> = rarities
}

class FakeSubtypeStore(var subtypes: List<String> = emptyList()) : SubtypeStore {
  override suspend fun get(): List<String> = subtypes
}
