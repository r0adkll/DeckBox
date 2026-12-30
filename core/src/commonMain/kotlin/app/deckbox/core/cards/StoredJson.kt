package app.deckbox.core.cards

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

/**
 * The JSON format in which both databases store domain types. Design 0001, section 2.3.
 *
 * - Rule 1: [CardAttributes] uses the class discriminator `"game"`.
 * - Rule 2: unknown keys are ignored, and a missing nullable property decodes as null even without a default.
 *   The latter is `explicitNulls = false`, the one experimental API used here.
 */
@OptIn(ExperimentalSerializationApi::class)
val StoredJson: Json = Json {
  classDiscriminator = "game"
  ignoreUnknownKeys = true
  explicitNulls = false
}
