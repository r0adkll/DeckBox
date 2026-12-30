package app.deckbox.backend.contract

import kotlinx.serialization.Serializable

/**
 * The body of both batch routes. Design 0002, "App-facing API" and Appendix F.
 *
 * @property ids card ids within the route's game and language, at most 100
 */
@Serializable
data class BatchRequestDto(val ids: List<String>)

/**
 * The response of the card batch route. Design 0002, "App-facing API" and Appendix F.
 *
 * @property missing requested ids that are unknown
 */
@Serializable
data class CardBatchDto(
  val items: List<CardDto>,
  val missing: List<String> = emptyList(),
)
