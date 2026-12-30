package app.deckbox.backend.contract

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule

/**
 * The JSON format of `/v1`, for every producer and consumer of the wire types. Design 0002, "Wire types".
 *
 * - Unknown keys are ignored, because changes within `/v1` are additive.
 * - A null property is left out, and a left-out nullable property reads as null. A null element of a list is kept.
 * - A property equal to its default is left out, so a default that has shipped must not change. A property added later
 *   must have a default, or be nullable.
 * - [CardAttributesDto] of a game this build does not know decodes to [CardAttributesDto.Unknown].
 */
@OptIn(ExperimentalSerializationApi::class)
val ContractJson: Json = Json {
  ignoreUnknownKeys = true
  explicitNulls = false
  serializersModule = SerializersModule {
    polymorphicDefaultDeserializer(CardAttributesDto::class) { game ->
      // Attributes with no discriminator at all are malformed, not a new game, and fail to decode.
      game?.let { CardAttributesDto.Unknown.serializer() }
    }
  }
}
