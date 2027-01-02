package app.deckbox.backend.scrydex.mapper

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import kotlin.test.Test

class TextsTest {

  @Test
  fun entitiesAreDecodedOnce() {
    assertThat("A &amp; B &#215; &#xd7; &eacute;".decoded()).isEqualTo("A & B × × é")
    assertThat("&amp;lt;".decoded()).isEqualTo("&lt;")
  }

  @Test
  fun whatIsNoKnownEntityStays() {
    for (text in listOf("&invented;", "&#0;", "&#xD800;", "&#9999999;", "R&D; no", "A & B", "&;")) {
      assertThat(text.decoded()).isEqualTo(text)
    }
  }

  @Test
  fun aNameOfSpacesIsNone() {
    assertThat("  ".name()).isNull()
    assertThat(null.name()).isNull()
    assertThat("&nbsp;Ink  ".name()).isEqualTo("Ink")
  }
}
