package app.deckbox.ui.pricing

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import app.deckbox.core.pricing.Subtotal
import assertk.assertThat
import assertk.assertions.containsExactly
import kotlin.test.Test

/** The rows of design 0004, Appendix B. */
@OptIn(ExperimentalTestApi::class)
class ValueSummaryTest {
  private val events = Events()

  @Test
  fun everyCardPriced() = assertReads(
    ValueState(EveryCard),
    listOf("$184.20"),
    listOf("Cheapest near-mint market prices"),
    listOf("All 60 cards priced."),
  )

  @Test
  fun someCardsUnpricedAndSomePricesStale() = assertReads(
    ValueState(SomeUnpriced),
    listOf("At least", "$171.05"),
    listOf("Cheapest near-mint market prices"),
    listOf("5 of 60 cards have no price."),
    listOf("41 prices older than 2 days · oldest Dec 21"),
  )

  @Test
  fun noCardPriced() = assertReads(
    ValueState(valuation(unpriced = 60)),
    listOf("no price"),
    listOf("Cheapest near-mint market prices"),
    listOf("60 of 60 cards have no price."),
  )

  @Test
  fun oneOfEach() = assertReads(
    ValueState(
      valuation(Subtotal(usd(100), 1), unpriced = 1, notLoaded = 1).copy(stalePrices = 1, oldestPriceAt = Old),
    ),
    listOf("At least", "$1.00"),
    listOf("Cheapest near-mint market prices"),
    listOf("1 of 3 cards has no price."),
    listOf("Prices not loaded for 1 card."),
    listOf("1 price older than 2 days · oldest Dec 21"),
  )

  @Test
  fun eachCurrencyIsANodeOfItsOwn() = assertReads(
    ValueState(TwoCurrencies),
    listOf("$92.40", "44 cards"),
    listOf("¥8,640", "16 cards"),
    listOf("Cheapest near-mint market prices"),
    listOf("Amounts in different currencies are not combined."),
  )

  @Test
  fun aPartialSumSaysSoInEachCurrency() = assertReads(
    ValueStates.getValue("c-two-currencies-partial"),
    listOf("At least", "$92.40", "40 cards"),
    listOf("At least", "¥8,640", "14 cards"),
    listOf("Cheapest near-mint market prices"),
    listOf("Amounts in different currencies are not combined."),
    listOf("4 of 60 cards have no price."),
    listOf("Prices not loaded for 2 cards."),
  )

  @Test
  fun partlyLoaded() {
    val stored = arrayOf(
      listOf("At least", "$150.10"),
      listOf("Cheapest near-mint market prices"),
      listOf("Prices not loaded for 12 cards."),
    )
    val offered = RefreshOffer.Offered(1)
    val limit = RefreshOffer.LimitReached(1)
    val limitReached =
      arrayOf(
        listOf("Refresh prices · about 1 credit"),
        listOf("Today's credit limit is reached."),
        listOf("Change it in Settings."),
      )

    assertReads(ValueState(PartlyLoaded), *stored)
    assertReads(ValueState(PartlyLoaded, RefreshState.Running), *stored, listOf("Loading prices…"))
    assertReads(ValueState(PartlyLoaded, RefreshState.Running, offered), *stored, listOf("Loading prices…"))
    assertReads(ValueState(PartlyLoaded, RefreshState.Failed), *stored, listOf("Retry"))
    assertReads(ValueState(PartlyLoaded, RefreshState.Failed, offered), *stored, listOf("Retry · about 1 credit"))
    assertReads(ValueState(PartlyLoaded, RefreshState.Failed, limit), *stored, *limitReached)
    assertReads(
      ValueState(PartlyLoaded, RefreshState.Idle, offered),
      *stored,
      listOf("Refresh prices · about 1 credit"),
    )
    assertReads(ValueState(PartlyLoaded, RefreshState.Idle, limit), *stored, *limitReached)
    assertReads(ValueState(PartlyLoaded, RefreshState.Idle, RefreshOffer.NoKey), *stored)
  }

  /** A failure, or a refresh that nobody asked for, is silent over stored prices. */
  @Test
  fun withEveryCardLoadedTheRefreshStateDoesNotShow() = RefreshState.entries.forEach { refresh ->
    assertReads(
      ValueState(EveryCard, refresh),
      listOf("$184.20"),
      listOf("Cheapest near-mint market prices"),
      listOf("All 60 cards priced."),
    )
  }

  /** In direct mode the button goes away, so that something has to say what the tap did. */
  @Test
  fun aRefreshThatWasAskedForShowsWithEveryCardLoaded() = assertReads(
    ValueState(EveryCard, RefreshState.Running, RefreshOffer.Offered(1)),
    listOf("$184.20"),
    listOf("Cheapest near-mint market prices"),
    listOf("All 60 cards priced."),
    listOf("Loading prices…"),
  )

  /** Design 0004, amendment 3. */
  @Test
  fun missingCardsHaveTheirOwnLine() {
    assertReads(
      ValueState(SomeMissing),
      listOf("At least", "$178.00"),
      listOf("Cheapest near-mint market prices"),
      listOf("2 of 60 cards were not found on Scrydex."),
    )
    assertReads(
      ValueState(valuation(Subtotal(usd(100), 1), missing = 1)),
      listOf("At least", "$1.00"),
      listOf("Cheapest near-mint market prices"),
      listOf("1 of 2 cards was not found on Scrydex."),
    )
  }

  @Test
  fun aDeckOfOnlyMissingCardsShowsADashAndNothingToPress() = RefreshState.entries.forEach { refresh ->
    assertReads(
      ValueState(EveryCardMissing, refresh),
      listOf("no price"),
      listOf("Cheapest near-mint market prices"),
      listOf("60 of 60 cards were not found on Scrydex."),
    )
  }

  @Test
  fun withNothingStoredTheMissingCardsAreNamedUnderTheState() = assertReads(
    ValueState(valuation(notLoaded = 58, missing = 2), offer = RefreshOffer.Offered(1)),
    listOf("Prices not loaded."),
    listOf("Refresh prices · about 1 credit"),
    listOf("2 of 60 cards were not found on Scrydex."),
  )

  @Test
  fun nothingStored() = listOf(null, NothingLoaded).forEach { nothing ->
    assertReads(ValueState(nothing, RefreshState.Failed), listOf("Prices could not be loaded."), listOf("Retry"))
    assertReads(
      ValueState(nothing, RefreshState.Idle, RefreshOffer.Offered(2)),
      listOf("Prices not loaded."),
      listOf("Refresh prices · about 2 credits"),
    )
  }

  @Test
  fun nothingStoredAndARefreshRunningOrAboutToIsASkeleton() =
    listOf(RefreshState.Running, RefreshState.Idle).forEach { refresh ->
      runComposeUiTest {
        setSummary(ValueState(null, refresh))
        onNodeWithContentDescription("Loading prices").assertExists()
        assertThat(nodeTexts()).containsExactly(listOf("Deck value"))
      }
    }

  @Test
  fun withNoKeyAndNothingStoredTheSlotReplacesTheSummary() = RefreshState.entries.forEach { refresh ->
    listOf(null, NothingLoaded, EveryCardMissing).forEach { nothing ->
      runComposeUiTest {
        setSummary(ValueState(nothing, refresh, RefreshOffer.NoKey))
        assertThat(nodeTexts()).containsExactly(listOf(CONNECT))
      }
    }
  }

  /** But not a refresh that still runs: it was sent before, and brings prices. */
  @Test
  fun atTheLimitWithNothingStoredTheSlotReplacesTheSummary() = listOf(null, NothingLoaded).forEach { nothing ->
    RefreshState.entries.forEach { refresh ->
      runComposeUiTest {
        setSummary(ValueState(nothing, refresh, RefreshOffer.LimitReached(1)))
        val title = if (refresh == RefreshState.Running) "Deck value" else CONNECT
        assertThat(nodeTexts()).containsExactly(listOf(title))
      }
    }
  }

  @Test
  fun settingsThatDoNotListTheLimitAreNotNamed() = runComposeUiTest {
    val limited = ValueState(EveryCard, offer = RefreshOffer.LimitReached(1))
    setScene { events.ValueSummary(limited, canOpenSettings = false) }
    onNodeWithText("Today's credit limit is reached.").assertExists()
    onNodeWithText("Change it in Settings.").assertDoesNotExist()
  }

  @Test
  fun buttons() {
    runComposeUiTest {
      setSummary(ValueState(PartlyLoaded, RefreshState.Failed, RefreshOffer.Offered(1)))
      onNodeWithText("Retry · about 1 credit").performClick()
    }
    runComposeUiTest {
      setSummary(ValueState(EveryCard, offer = RefreshOffer.Offered(1)))
      onNodeWithText("Refresh prices · about 1 credit").performClick()
    }
    runComposeUiTest {
      setSummary(ValueState(EveryCard, offer = RefreshOffer.LimitReached(1)))
      onNodeWithText("Refresh prices · about 1 credit").assertIsNotEnabled().performClick()
    }
    assertThat(events.log).containsExactly("retry", "refresh")
  }

  /** The nodes after the title, in order, each with the texts that are read together. */
  private fun assertReads(state: ValueState, vararg nodes: List<String>) = runComposeUiTest {
    setSummary(state)
    onNode(hasText("Deck value") and isHeading()).assertExists()
    assertThat(nodeTexts()).containsExactly(listOf("Deck value"), *nodes)
  }

  private fun ComposeUiTest.setSummary(state: ValueState) {
    setScene { events.ValueSummary(state) }
    waitForIdle()
  }
}
