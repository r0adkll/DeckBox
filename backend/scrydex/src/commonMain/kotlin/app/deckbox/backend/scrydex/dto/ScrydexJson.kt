package app.deckbox.backend.scrydex.dto

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

/**
 * Reads Scrydex's answers. Their types are not those of its docs and differ between cards, so this accepts what it can.
 * Design 0002, Appendix F.
 *
 * - Names are snake_case.
 * - A null where a list or a flag is expected is the default, such as an empty list.
 * - A number where a text is expected is that text, because a stat can be either.
 */
@OptIn(ExperimentalSerializationApi::class)
internal val ScrydexJson: Json = Json {
  ignoreUnknownKeys = true
  explicitNulls = false
  coerceInputValues = true
  isLenient = true
  namingStrategy = JsonNamingStrategy.SnakeCase
}

/** A list of texts that can also be sent as one text, like `evolves_from`. A null in it is read as an empty text. */
internal typealias TextList =
  @Serializable(with = TextListSerializer::class)
  List<String>

internal object TextListSerializer : JsonTransformingSerializer<List<String>>(ListSerializer(String.serializer())) {
  override fun transformDeserialize(element: JsonElement): JsonElement = when (element) {
    is JsonArray -> if (JsonNull in element) JsonArray(element.map { if (it is JsonNull) EMPTY else it }) else element
    is JsonPrimitive -> JsonArray(listOf(element))
    else -> element
  }

  private val EMPTY = JsonPrimitive("")
}

@Serializable
internal data class DataEnvelope<T>(val data: T)

/** The page number is not read: it is the one that was asked for. */
@Serializable
internal data class PageEnvelope<T>(
  val data: List<T>,
  val pageSize: Int,
  val count: Int? = null,
  val totalCount: Int,
)
