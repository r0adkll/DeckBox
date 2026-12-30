package app.deckbox.features.boosterpacks.test

import app.deckbox.core.model.BoosterPack
import kotlinx.datetime.LocalDateTime

fun testBoosterPack(
  id: String,
  name: String = "Booster pack $id",
  createdAt: LocalDateTime = LocalDateTime(2024, 1, 1, 0, 0),
  updatedAt: LocalDateTime = createdAt,
): BoosterPack = BoosterPack(
  id = id,
  name = name,
  createdAt = createdAt,
  updatedAt = updatedAt,
)
