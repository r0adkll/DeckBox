package app.deckbox.core.catalog

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class CatalogFreshnessTest {

  private val fetchedAt = Instant.parse("2026-12-01T00:00:00Z")

  /** Design 0002, the table under "App-facing API". */
  @Test
  fun theWindowsAreThoseOfTheDesign() {
    assertThat(CatalogFreshness.Prices).isEqualTo(24.hours)
    assertThat(CatalogFreshness.ExpansionList).isEqualTo(24.hours)
    assertThat(CatalogFreshness.SearchResults).isEqualTo(24.hours)
    assertThat(CatalogFreshness.cardDetails(CatalogMode.Backend)).isEqualTo(7.days)
    assertThat(CatalogFreshness.cardDetails(CatalogMode.Direct)).isEqualTo(30.days)
    assertThat(CatalogFreshness.PriceAgeLabel).isEqualTo(48.hours)
  }

  @Test
  fun dataIsStaleFromTheEndOfItsWindow() {
    val freshness = Freshness(fetchedAt, window = 24.hours)

    assertThat(freshness.isStale(fetchedAt + 24.hours - 1.milliseconds)).isFalse()
    assertThat(freshness.isStale(fetchedAt + 24.hours)).isTrue()
    assertThat(freshness.isStale(fetchedAt - 1.hours), "a clock set back").isFalse()
  }

  @Test
  fun onlyBackendModeFetchesStaleDataAgainUnasked() {
    val freshness = Freshness(fetchedAt, window = 24.hours)

    assertThat(CatalogMode.Backend.refetches(freshness, now = fetchedAt + 1.hours)).isFalse()
    assertThat(CatalogMode.Backend.refetches(freshness, now = fetchedAt + 25.hours)).isTrue()
    assertThat(CatalogMode.Direct.refetches(freshness, now = fetchedAt + 365.days)).isFalse()
  }
}
