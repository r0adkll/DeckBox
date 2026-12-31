package app.deckbox.backend.contract

import kotlinx.serialization.Serializable

/**
 * The body of every failed `/v1` response.
 *
 * @property code what went wrong, for a program: the HTTP status in snake case, such as `not_found`
 * @property message what went wrong, for a developer. It is not text to show a user, and it may change.
 */
@Serializable
data class ErrorDto(
  val code: String,
  val message: String,
)
