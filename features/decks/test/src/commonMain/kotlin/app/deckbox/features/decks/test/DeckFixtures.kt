package app.deckbox.features.decks.test

import app.deckbox.core.model.Deck
import kotlinx.datetime.LocalDateTime

fun testDeck(
  id: String,
  name: String = "Deck $id",
  createdAt: LocalDateTime = LocalDateTime(2024, 1, 1, 0, 0),
  updatedAt: LocalDateTime = createdAt,
): Deck = Deck(
  id = id,
  name = name,
  createdAt = createdAt,
  updatedAt = updatedAt,
)
