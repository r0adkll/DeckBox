package app.deckbox.backend.scrydex.dto

import app.deckbox.backend.scrydex.ScrydexApi.Companion.PAGE_SIZE
import app.deckbox.backend.scrydex.ScrydexPage
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.contentOrNull

/**
 * Reads Scrydex's answers. Their types are not those of its docs and differ between cards, so this accepts what it can.
 * Design 0002, Appendix F.
 *
 * - Names are snake_case.
 * - A null where a list or a flag is expected is the default, such as an empty list.
 * - A number where a text is expected is that text, because a stat can be either.
 * - A [LooseInt] or [LooseDouble] that is not a number is null, and a [LooseList] has no nulls.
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

/** A list of objects, without its nulls. */
internal typealias LooseList<T> =
  @Serializable(with = LooseListSerializer::class)
  List<T>

internal class LooseListSerializer<T>(item: KSerializer<T>) :
  JsonTransformingSerializer<List<T>>(ListSerializer(item)) {

  override fun transformDeserialize(element: JsonElement): JsonElement =
    if (element is JsonArray && JsonNull in element) JsonArray(element.filter { it !is JsonNull }) else element
}

/** A list of whole numbers, without what is not one. */
internal typealias PokedexNumbers =
  @Serializable(with = IntListSerializer::class)
  List<Int>

internal object IntListSerializer : JsonTransformingSerializer<List<Int>>(ListSerializer(Int.serializer())) {
  override fun transformDeserialize(element: JsonElement): JsonElement {
    if (element !is JsonArray) return element
    val numbers = element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let(LooseIntSerializer::parse) }
    return JsonArray(numbers.map(::JsonPrimitive))
  }
}

/** A whole number that can be sent as `7`, `7.0` or `"7"`. */
internal typealias LooseInt =
  @Serializable(with = LooseIntSerializer::class)
  Int?

internal object LooseIntSerializer : LooseNumberSerializer<Int>("LooseInt") {
  override fun parse(text: String): Int? =
    text.toDoubleOrNull()?.takeIf { it == it.toInt().toDouble() }?.toInt()

  override fun encode(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

internal typealias LooseDouble =
  @Serializable(with = LooseDoubleSerializer::class)
  Double?

internal object LooseDoubleSerializer : LooseNumberSerializer<Double>("LooseDouble") {
  override fun parse(text: String): Double? = text.toDoubleOrNull()?.takeIf { it.isFinite() }

  override fun encode(encoder: Encoder, value: Double) = encoder.encodeDouble(value)
}

@OptIn(ExperimentalSerializationApi::class)
internal abstract class LooseNumberSerializer<T : Any>(name: String) : KSerializer<T?> {
  override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("app.deckbox.backend.scrydex.$name", PrimitiveKind.STRING).nullable

  abstract fun parse(text: String): T?

  protected abstract fun encode(encoder: Encoder, value: T)

  override fun deserialize(decoder: Decoder): T? =
    ((decoder as JsonDecoder).decodeJsonElement() as? JsonPrimitive)?.contentOrNull?.let(::parse)

  override fun serialize(encoder: Encoder, value: T?) {
    if (value == null) encoder.encodeNull() else encode(encoder, value)
  }
}

@Serializable
internal data class DataEnvelope<T>(val data: T)

/** The page number is not read: it is the one that was asked for. */
@Serializable
internal data class PageEnvelope(
  val data: List<JsonElement>,
  val pageSize: LooseInt = null,
  val count: LooseInt = null,
  val totalCount: LooseInt = null,
) {
  /**
   * Reads each item by itself, so that one that cannot be read does not lose the others, which are paid for. Null if
   * there is no total, without which the next page is not known, or if no item could be read.
   */
  fun <T> toPage(page: Int, serializer: KSerializer<T>): ScrydexPage<T>? {
    val items = mutableListOf<T>()
    val unreadable = mutableListOf<String?>()
    for (element in data) {
      try {
        items += ScrydexJson.decodeFromJsonElement(serializer, element)
      } catch (_: SerializationException) {
        unreadable += ((element as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull
      }
    }
    if (totalCount == null || (items.isEmpty() && unreadable.isNotEmpty())) return null
    return ScrydexPage(items, page, pageSize ?: PAGE_SIZE, count ?: data.size, totalCount, unreadable)
  }
}
