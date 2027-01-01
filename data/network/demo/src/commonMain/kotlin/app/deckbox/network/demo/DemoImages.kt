package app.deckbox.network.demo

import app.deckbox.backend.contract.ImageDto

/**
 * The image URLs of demo data. Each says what to draw, and [DemoImageFetcher] draws it, so no card scan is bundled or
 * loaded:
 *
 * - `deckbox-demo://card/<size>/<type>/<id>/<label>`
 * - `deckbox-demo://logo/<label>` and `deckbox-demo://symbol/<label>`
 */
internal object DemoImages {
  const val SCHEME = "deckbox-demo"

  private const val PREFIX = "$SCHEME://"
  private const val NO_TYPE = "none"
  private const val MARK = "DEMO DATA"

  /** @param label the card's English name, since the font has no other letters. Null leaves the name out. */
  fun card(id: String, type: String?, label: String?): ImageDto {
    fun url(size: String) = "${PREFIX}card/$size/${toPath(type ?: NO_TYPE)}/${toPath(id)}/${toPath(label.orEmpty())}"
    return ImageDto(type = "front", small = url("1"), medium = url("2"), large = url("4"))
  }

  fun logo(label: String): String = "${PREFIX}logo/${toPath(label)}"

  fun symbol(label: String): String = "${PREFIX}symbol/${toPath(label)}"

  /** The image at [url] as a BMP file, or null if it is not one of these URLs. */
  fun draw(url: String): ByteArray? {
    val path = url.removePrefix(PREFIX).takeIf { it != url }?.split('/') ?: return null
    return when (path.first()) {
      "card" -> drawCard(
        scale = path.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..4 } ?: return null,
        color = TypeColors[path.getOrNull(2)] ?: Gray,
        id = path.getOrNull(3).orEmpty(),
        label = fromPath(path.getOrNull(4).orEmpty()),
      )
      "logo" -> PixelImage(width = 240, height = 80, background = Slate).apply {
        text(fromPath(path.getOrNull(1).orEmpty()), top = 24, scale = 2, color = White)
        text(MARK, top = 64, scale = 1, color = White)
      }.toBmp()
      "symbol" -> PixelImage(width = 40, height = 40, background = Slate).apply {
        text(fromPath(path.getOrNull(1).orEmpty()), top = 16, scale = 1, color = White)
      }.toBmp()
      else -> null
    }
  }

  private fun drawCard(scale: Int, color: Int, id: String, label: String): ByteArray {
    val image = PixelImage(width = 122 * scale, height = 170 * scale, background = Slate)
    fun rectangle(left: Int, top: Int, width: Int, height: Int, fill: Int) =
      image.fill(left * scale, top * scale, width * scale, height * scale, fill)
    rectangle(left = 5, top = 5, width = 112, height = 160, fill = color)
    rectangle(left = 11, top = 48, width = 100, height = 66, fill = White)
    image.text(label, top = 14 * scale, scale = scale, color = Slate)
    image.text(id, top = 78 * scale, scale = scale, color = Slate)
    image.text(MARK, top = 138 * scale, scale = scale, color = Slate)
    return image.toBmp()
  }

  /** Letters, digits, `-` and `_` for a space, so that nothing needs escaping. */
  private fun toPath(text: String): String = text.replace('é', 'e').map { char ->
    if (char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '-') char else '_'
  }.joinToString("")

  private fun fromPath(segment: String): String = segment.replace('_', ' ')
}

private const val White = 0xFFFFFF
private const val Slate = 0x2B2D42
private const val Gray = 0xC9CDD6

private val TypeColors = mapOf(
  "Grass" to 0x8BC78A,
  "Fire" to 0xF08A6B,
  "Water" to 0x7FB4E6,
  "Lightning" to 0xF2D25C,
  "Psychic" to 0xBC90CC,
  "Fighting" to 0xCB8A62,
  "Darkness" to 0x7E8AA0,
  "Metal" to 0xB4BDC6,
  "Colorless" to 0xE2DED3,
)
