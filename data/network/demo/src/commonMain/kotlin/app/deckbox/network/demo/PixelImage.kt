package app.deckbox.network.demo

import okio.Buffer

/** An image that can hold rectangles and capital letters, enough for a placeholder. Colours are `0xRRGGBB`. */
internal class PixelImage(private val width: Int, private val height: Int, background: Int) {

  private val pixels = IntArray(width * height) { background }

  fun fill(left: Int, top: Int, width: Int, height: Int, color: Int) {
    for (y in top.coerceAtLeast(0) until (top + height).coerceAtMost(this.height)) {
      for (x in left.coerceAtLeast(0) until (left + width).coerceAtMost(this.width)) {
        pixels[y * this.width + x] = color
      }
    }
  }

  /** Writes [text] centred, on as many lines as it needs. A letter the font does not have is left blank. */
  fun text(text: String, top: Int, scale: Int, color: Int) {
    val perLine = width / (CELL_WIDTH * scale) - 2
    text.uppercase().toLines(perLine).forEachIndexed { index, line ->
      val left = (width - line.length * CELL_WIDTH * scale) / 2
      line.forEachIndexed { column, char ->
        glyph(char, left + column * CELL_WIDTH * scale, top + index * LINE_HEIGHT * scale, scale, color)
      }
    }
  }

  private fun glyph(char: Char, left: Int, top: Int, scale: Int, color: Int) {
    Glyphs[char]?.forEachIndexed { row, bits ->
      for (column in 0 until GLYPH_WIDTH) {
        if ((bits.digitToInt(32) shr (GLYPH_WIDTH - 1 - column)) and 1 == 1) {
          fill(left + column * scale, top + row * scale, scale, scale, color)
        }
      }
    }
  }

  /** This image as an uncompressed 24-bit BMP file, which every platform decodes and needs no encoder. */
  fun toBmp(): ByteArray {
    val rowPadding = (4 - width * 3 % 4) % 4
    val dataSize = (width * 3 + rowPadding) * height
    return Buffer().apply {
      writeUtf8("BM")
      writeIntLe(HEADERS_SIZE + dataSize)
      writeIntLe(0)
      writeIntLe(HEADERS_SIZE)
      writeIntLe(INFO_HEADER_SIZE)
      writeIntLe(width)
      writeIntLe(height)
      writeShortLe(1) // Planes
      writeShortLe(24) // Bits per pixel
      writeIntLe(0) // No compression
      writeIntLe(dataSize)
      repeat(4) { writeIntLe(0) } // Resolution and palette
      for (y in height - 1 downTo 0) {
        for (x in 0 until width) {
          val color = pixels[y * width + x]
          writeByte(color and 0xFF)
          writeByte((color shr 8) and 0xFF)
          writeByte((color shr 16) and 0xFF)
        }
        repeat(rowPadding) { writeByte(0) }
      }
    }.readByteArray()
  }
}

private fun String.toLines(length: Int): List<String> = split(' ').filter { it.isNotEmpty() }
  .fold(emptyList()) { lines, word ->
    val last = lines.lastOrNull()
    if (last != null && last.length + 1 + word.length <= length) lines.dropLast(1) + "$last $word" else lines + word
  }

private const val INFO_HEADER_SIZE = 40
private const val HEADERS_SIZE = 14 + INFO_HEADER_SIZE
private const val GLYPH_WIDTH = 5
private const val CELL_WIDTH = GLYPH_WIDTH + 1
private const val LINE_HEIGHT = 10

/** Seven rows per letter, each a base-32 digit whose bits are the row's five pixels. */
private val Glyphs = mapOf(
  'A' to "EHHVHHH",
  'B' to "UHHUHHU",
  'C' to "EHGGGHE",
  'D' to "UHHHHHU",
  'E' to "VGGUGGV",
  'F' to "VGGUGGG",
  'G' to "EHGNHHE",
  'H' to "HHHVHHH",
  'I' to "E44444E",
  'J' to "72222IC",
  'K' to "HIKOKIH",
  'L' to "GGGGGGV",
  'M' to "HRLLHHH",
  'N' to "HPLJHHH",
  'O' to "EHHHHHE",
  'P' to "UHHUGGG",
  'Q' to "EHHHLID",
  'R' to "UHHUKIH",
  'S' to "FGGE11U",
  'T' to "V444444",
  'U' to "HHHHHHE",
  'V' to "HHHHHA4",
  'W' to "HHHLLRH",
  'X' to "HHA4AHH",
  'Y' to "HHA4444",
  'Z' to "V1248GV",
  '0' to "EHJLPHE",
  '1' to "4C4444E",
  '2' to "EH1248V",
  '3' to "U11E11U",
  '4' to "26AIV22",
  '5' to "VGU11HE",
  '6' to "68GUHHE",
  '7' to "V124888",
  '8' to "EHHEHHE",
  '9' to "EHHF12C",
  '-' to "000V000",
)
