package app.deckbox.backend.scrydex.mapper

import app.deckbox.backend.contract.ExpansionDto
import app.deckbox.backend.scrydex.Fixtures
import app.deckbox.backend.scrydex.dto.ScrydexExpansion
import app.deckbox.backend.scrydex.dto.ScrydexJson
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test
import kotlinx.datetime.LocalDate

class ExpansionMapperTest {

  @Test
  fun aJapaneseExpansion() {
    val expansion = ScrydexJson.decodeFromString<ScrydexExpansion>(Fixtures.expansion).toExpansionDto(ReceivedAt)

    assertThat(expansion).isEqualTo(
      ExpansionDto(
        id = "zz2_ja",
        game = "pokemon",
        language = "ja",
        name = "みほん",
        nameEn = "Specimen",
        code = null,
        series = "Imaginary",
        type = null,
        total = 5,
        printedTotal = 4,
        releaseDate = LocalDate(2001, 2, 3),
        logo = null,
        symbol = null,
        isOnlineOnly = false,
        updatedAt = ReceivedAt,
      ),
    )
  }

  @Test
  fun anEnglishExpansion() {
    val expansion = ScrydexExpansion(
      id = "zz1",
      name = "Paper &amp; Ink ",
      code = "PHB",
      type = "core",
      logo = "https://images.example/zz1/logo",
      symbol = "https://images.example/zz1/symbol",
      isOnlineOnly = true,
    ).toExpansionDto(ReceivedAt)

    assertThat(expansion).isEqualTo(
      ExpansionDto(
        id = "zz1",
        game = "pokemon",
        language = "en",
        name = "Paper & Ink",
        nameEn = "Paper & Ink",
        code = "PHB",
        series = null,
        type = "core",
        total = null,
        printedTotal = null,
        releaseDate = null,
        logo = "https://images.example/zz1/logo",
        symbol = "https://images.example/zz1/symbol",
        isOnlineOnly = true,
        updatedAt = ReceivedAt,
      ),
    )
  }

  @Test
  fun aJapaneseExpansionWithoutAnEnglishNameHasNone() {
    val expansion = ScrydexExpansion(id = "zz2_ja", name = "みほん", languageCode = "JA").toExpansionDto(ReceivedAt)

    assertThat(expansion.nameEn).isNull()
  }

  @Test
  fun aDateThatCannotBeReadIsNull() {
    fun date(text: String?) = ScrydexExpansion(id = "zz1", releaseDate = text).toExpansionDto(ReceivedAt).releaseDate

    assertThat(date("2001/02/03")).isEqualTo(LocalDate(2001, 2, 3))
    assertThat(date("2001-02-03")).isEqualTo(LocalDate(2001, 2, 3))
    assertThat(date("2001/02/30")).isNull()
    assertThat(date("soon")).isNull()
    assertThat(date("")).isNull()
  }
}
