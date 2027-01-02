package app.deckbox.backend.scrydex.query

import app.deckbox.backend.contract.ContractJson
import app.deckbox.backend.contract.search.CardQuery
import assertk.assertAll
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import assertk.assertions.isNotEmpty
import assertk.assertions.prop
import kotlin.test.Test
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The queries that the server is tested against too. Design 0002, "Direct mode differs, by accepted decision". */
class SharedQueryFixturesTest {

  @Serializable
  private data class QueryFixture(val name: String, val query: CardQuery, val scrydex: Expected)

  @Serializable
  private data class Expected(val q: String? = null, val orderBy: String? = null, val refused: Refusal? = null)

  @Serializable
  private enum class Refusal(val reason: ScrydexQuery.Reason) {
    @SerialName("character")
    Character(ScrydexQuery.Reason.Character),

    @SerialName("query")
    Query(ScrydexQuery.Reason.Query),
  }

  private val fixtures: List<QueryFixture> = ContractJson.decodeFromString(
    checkNotNull(javaClass.getResource("/search/pokemon-queries.json")).readText(),
  )

  @Test
  fun `a query is written as its fixture says`() {
    val sent = fixtures.filter { it.scrydex.refused == null }

    assertThat(sent).isNotEmpty()
    assertAll {
      sent.forEach { (name, query, expected) ->
        assertThat(query.toScrydexQuery(), name)
          .isEqualTo(ScrydexQuery.Ready(checkNotNull(expected.q), checkNotNull(expected.orderBy)))
      }
    }
  }

  @Test
  fun `a query that Scrydex cannot answer is refused`() {
    val refused = fixtures.filter { it.scrydex.refused != null }

    assertThat(refused).isNotEmpty()
    assertAll {
      refused.forEach { (name, query, expected) ->
        assertThat(query.toScrydexQuery(), name)
          .isInstanceOf<ScrydexQuery.Refused>()
          .prop(ScrydexQuery.Refused::reason)
          .isEqualTo(expected.refused?.reason)
      }
    }
  }
}
