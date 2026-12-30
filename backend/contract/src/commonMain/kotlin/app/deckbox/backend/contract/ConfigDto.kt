package app.deckbox.backend.contract

import kotlinx.serialization.Serializable

/**
 * The response of `GET /v1/config`. Design 0002, "App-facing API" and Appendix F.
 *
 * @property minimumAppVersion the oldest supported version code, for the platform that asked; null when there is none
 */
@Serializable
data class ConfigDto(
  val games: List<GameConfigDto>,
  val minimumAppVersion: Int? = null,
)

/**
 * What the backend offers for one game. Design 0002, "App-facing API" and Appendix F.
 *
 * @property game the game's slug, as in the routes
 * @property languages lower-case language codes
 * @property hasGradedPrices when false, `gradedPrices` is always absent
 */
@Serializable
data class GameConfigDto(
  val game: String,
  val languages: List<String>,
  val hasGradedPrices: Boolean = false,
  val hasPriceTrends: Boolean = false,
)
