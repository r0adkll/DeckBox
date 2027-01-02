package app.deckbox.ui.pricing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.deckbox.common.compose.theme.DeckBoxTheme
import app.deckbox.core.coroutines.LoadState
import app.deckbox.core.pricing.Money
import app.deckbox.core.pricing.Subtotal
import app.deckbox.core.pricing.Valuation
import assertk.assertThat
import assertk.assertions.isGreaterThan
import java.io.File
import javax.imageio.ImageIO
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

internal val Fresh = Instant.parse("2026-12-28T09:30:00Z")
internal val Old = Instant.parse("2026-12-21T09:30:00Z")

/** 28 December on a device in the language [tag]. */
internal fun formats(tag: String) = PriceFormats(tag, FixedClock(Instant.parse("2026-12-28T12:00:00Z")), TimeZone.UTC)

internal fun usd(cents: Long) = Money(cents, "USD")
internal fun jpy(yen: Long) = Money(yen, "JPY")

internal val AllConditions = VariantPrices(
  checkedAt = Fresh,
  stale = false,
  nearMint = usd(91_543),
  // Not in the order of the table
  rows = persistentListOf(
    RawRow("DM", market = null, low = usd(25_100)),
    RawRow("LP", usd(70_210), usd(65_000)),
    RawRow("NM", usd(91_543), usd(86_800)),
    RawRow("HP", usd(41_025), usd(38_000)),
    RawRow("MP", usd(54_000), low = null),
  ),
)
internal val StalePrices = AllConditions.copy(checkedAt = Old, stale = true)
internal val NoRows = AllConditions.copy(nearMint = null, rows = persistentListOf())
internal val YenPrices = AllConditions.copy(
  nearMint = jpy(12_800),
  rows = persistentListOf(RawRow("NM", jpy(12_800), jpy(11_000)), RawRow("LP", jpy(9_900), low = null)),
)

/** A Japanese card: near mint in two currencies, and its other conditions in dollars. Made up, like all prices here. */
internal val TwoCurrencyPrices = AllConditions.copy(
  nearMint = jpy(12_800),
  rows = persistentListOf(
    RawRow("LP", usd(6_100), usd(5_500)),
    RawRow("NM", jpy(12_800), jpy(11_000)),
    RawRow("NM", usd(8_250), low = null),
  ),
)

/** Its amounts are too wide for a table's columns in the locales that write "US$". */
internal val HighPrices = AllConditions.copy(
  nearMint = usd(123_456_789),
  rows = persistentListOf(RawRow("NM", usd(123_456_789), usd(98_765_432)), RawRow("MP", usd(54_000), low = null)),
)
internal val NoNearMint = AllConditions.copy(
  nearMint = null,
  rows = persistentListOf(RawRow("NM", market = null, low = usd(86_800)), RawRow("LP", usd(70_210), usd(65_000))),
)

internal val OneVariant = listOf(VariantOption("holofoil", hasPrices = true))
internal val ThreeVariants = listOf(
  VariantOption("holofoil", hasPrices = true),
  VariantOption("firstEditionHolofoil", hasPrices = true),
  VariantOption("reverseHolofoil", hasPrices = false),
)

internal fun loaded(
  prices: VariantPrices = AllConditions,
  variants: List<VariantOption> = OneVariant,
  selected: String = "holofoil",
  refresh: RefreshOffer = RefreshOffer.None,
) = PriceCardState(variants.toImmutableList(), selected, LoadState.Loaded(prices), refresh)

internal fun notStored(prices: LoadState<out VariantPrices>, refresh: RefreshOffer = RefreshOffer.None) =
  PriceCardState(persistentListOf(VariantOption("holofoil", hasPrices = false)), "holofoil", prices, refresh)

private val HiddenByThree = PriceCardState(
  variants = ThreeVariants.toImmutableList(),
  selectedVariant = "reverseHolofoil",
  prices = LoadState.Error,
)

/** Every state of design 0004, section 2, by the panel of `price-card-states.svg` where it has one. */
internal val PriceCardStates: Map<String, PriceCardState> = mapOf(
  "a-loaded" to loaded(),
  "a-variants" to loaded(variants = ThreeVariants),
  "a-yen" to loaded(YenPrices),
  "a-two-currencies" to loaded(TwoCurrencyPrices),
  "a-no-near-mint" to loaded(NoNearMint),
  "b-stale" to loaded(StalePrices),
  "c-loading" to notStored(LoadState.Loading),
  "d-no-prices" to loaded(NoRows, listOf(VariantOption("holofoil", hasPrices = false))),
  "e-variant-has-none" to loaded(NoRows, ThreeVariants, selected = "reverseHolofoil"),
  "f-unavailable" to notStored(LoadState.Error),
  "f-unavailable-limit" to notStored(LoadState.Error, RefreshOffer.LimitReached(1)),
  "f-missing" to notStored(LoadState.Error).copy(isMissing = true),
  "f-variant-unavailable" to HiddenByThree,
  "g-refresh-offered" to loaded(StalePrices, refresh = RefreshOffer.Offered(1)),
  "h-limit-reached" to loaded(StalePrices, refresh = RefreshOffer.LimitReached(1)),
  "no-key-stored" to loaded(StalePrices, refresh = RefreshOffer.NoKey),
  "no-key-nothing-stored" to notStored(LoadState.Error, RefreshOffer.NoKey),
  "no-key-variant-not-stored" to HiddenByThree.copy(refresh = RefreshOffer.NoKey),
)

internal val EveryCard = valuation(Subtotal(usd(18_420), 60))
internal val SomeUnpriced =
  valuation(Subtotal(usd(17_105), 55), unpriced = 5).copy(stalePrices = 41, oldestPriceAt = Old)
internal val TwoCurrencies = valuation(Subtotal(usd(9_240), 44), Subtotal(jpy(8_640), 16))
internal val PartlyLoaded = valuation(Subtotal(usd(15_010), 48), notLoaded = 12)
internal val SomeMissing = valuation(Subtotal(usd(17_800), 58), missing = 2)
internal val EveryCardMissing = valuation(missing = 60)
internal val NothingLoaded = valuation(notLoaded = 60)

internal fun valuation(vararg subtotals: Subtotal, unpriced: Int = 0, notLoaded: Int = 0, missing: Int = 0) = Valuation(
  subtotals = subtotals.toList(),
  pricedCards = subtotals.sumOf { it.cards },
  unpricedCards = unpriced,
  notLoadedCards = notLoaded,
  missingCards = missing,
  stalePrices = 0,
  oldestPriceAt = Fresh.takeIf { subtotals.isNotEmpty() },
)

/** Every row of design 0004, Appendix B, by the panel of `value-summary.svg` where it has one. */
internal val ValueStates: Map<String, ValueState> = mapOf(
  "a-every-card" to ValueState(EveryCard),
  "b-some-unpriced" to ValueState(SomeUnpriced),
  "b-none-priced" to ValueState(valuation(unpriced = 60)),
  "c-two-currencies" to ValueState(TwoCurrencies),
  "c-two-currencies-partial" to
    ValueState(valuation(Subtotal(usd(9_240), 40), Subtotal(jpy(8_640), 14), unpriced = 4, notLoaded = 2)),
  "d-partly-loaded-running" to ValueState(PartlyLoaded, RefreshState.Running),
  "e-nothing-stored-running" to ValueState(null, RefreshState.Running),
  "f-nothing-stored-failed" to ValueState(null, RefreshState.Failed),
  "nothing-stored-limit" to ValueState(null, offer = RefreshOffer.LimitReached(1)),
  "g-partly-loaded-failed" to ValueState(PartlyLoaded, RefreshState.Failed),
  "g-partly-loaded-failed-direct" to ValueState(PartlyLoaded, RefreshState.Failed, RefreshOffer.Offered(1)),
  "h-partly-loaded-direct" to ValueState(PartlyLoaded, offer = RefreshOffer.Offered(1)),
  "h-limit-reached" to ValueState(PartlyLoaded, offer = RefreshOffer.LimitReached(1)),
  "h-nothing-stored-direct" to ValueState(null, offer = RefreshOffer.Offered(2)),
  "h-partly-loaded-idle" to ValueState(PartlyLoaded),
  "stale-running-direct" to
    ValueState(SomeUnpriced, RefreshState.Running, RefreshOffer.Offered(1)),
  "missing-some" to ValueState(SomeMissing),
  "missing-every-card" to ValueState(EveryCardMissing),
  "missing-and-not-loaded-direct" to
    ValueState(valuation(notLoaded = 58, missing = 2), offer = RefreshOffer.Offered(1)),
  "no-key-partly-loaded" to ValueState(PartlyLoaded, offer = RefreshOffer.NoKey),
  "no-key-nothing-stored" to ValueState(null, offer = RefreshOffer.NoKey),
)

internal const val SCENE = "scene"
private const val SCENE_HEIGHT = 1600

/** What the caller puts in the slot for design 0005's "Connect Scrydex" state. */
internal const val CONNECT = "[Connect Scrydex, from #501]"

/** Records what a composable asks for. */
internal class Events {
  val log = mutableListOf<String>()

  @Composable
  fun PriceCard(state: PriceCardState) = PriceCard(
    state = state,
    onSelectVariant = { log += "select $it" },
    onRetry = { log += "retry" },
    onRefresh = { log += "refresh" },
    onOpenSettings = { log += "settings" },
    connectScrydex = { Text(CONNECT) },
  )

  @Composable
  fun ValueSummary(state: ValueState, canOpenSettings: Boolean = true) = ValueSummary(
    title = "Deck value",
    state = state,
    onRetry = { log += "retry" },
    onRefresh = { log += "refresh" },
    onOpenSettings = { log.add("settings"); Unit }.takeIf { canOpenSettings },
    connectScrydex = { Text(CONNECT) },
  )
}

/** As wide as on a small phone. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.setScene(
  isDark: Boolean = false,
  fontScale: Float = 1f,
  languageTag: String = "en-US",
  content: @Composable () -> Unit,
) = setContent {
  CompositionLocalProvider(
    LocalDensity provides Density(1f, fontScale),
    LocalPriceFormats provides formats(languageTag),
  ) {
    DeckBoxTheme(useDarkColors = isDark) {
      Surface(Modifier.testTag(SCENE)) {
        Box(Modifier.padding(16.dp).width(328.dp)) { content() }
      }
    }
  }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(key: Key) {
  onNode(isRoot()).performKeyInput { pressKey(key) }
  waitForIdle()
}

/** Writes [content] to `build/renders`, light and dark, at font scales 1 and 2, after [prepare]. */
@OptIn(ExperimentalTestApi::class)
internal fun render(
  name: String,
  languageTag: String = "en-US",
  prepare: ComposeUiTest.() -> Unit = {},
  content: @Composable () -> Unit,
) {
  listOf("light" to false, "dark" to true).forEach { (theme, isDark) ->
    listOf(1f, 2f).forEach { fontScale ->
      runDesktopComposeUiTest(width = 400, height = SCENE_HEIGHT) {
        setScene(isDark, fontScale, languageTag, content)
        waitForIdle()
        prepare()

        val image = onNodeWithTag(SCENE).captureToImage().toAwtImage()
        val file = "$name-$theme-${fontScale.toInt()}x"
        val colors = image.getRGB(0, 0, image.width, image.height, null, 0, image.width).distinct()
        assertThat(colors.size, "colours in $file").isGreaterThan(2)
        assertThat(SCENE_HEIGHT, "room for $file").isGreaterThan(image.height)
        ImageIO.write(image, "png", File("build/renders/$file.png").apply { parentFile.mkdirs() })
      }
    }
  }
}
