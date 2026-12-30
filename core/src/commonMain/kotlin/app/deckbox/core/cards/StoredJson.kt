package app.deckbox.core.cards

import kotlinx.serialization.json.Json

/**
 * The JSON format in which both databases store domain types. Design 0001, section 2.3.
 *
 * - Rule 1: [CardAttributes] uses the class discriminator `"game"`.
 * - Rule 2: unknown keys are ignored. A property added to a stored class must have a default, `= null` if it is
 *   nullable; without one, rows stored earlier do not decode. A default that has shipped must not change, because
 *   values equal to it are not written.
 */
val StoredJson: Json = Json {
  classDiscriminator = "game"
  ignoreUnknownKeys = true
}
