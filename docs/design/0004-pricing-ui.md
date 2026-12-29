# Design 0004: Pricing UI

## Status

**Draft.** Written 2026-12-29 by an agent session for issue #462. Tracking issue: #388. PR: to be linked once opened.

- **Builds on:** design 0001 (sections 5.3 and 6) and design 0002 ("Wire types", the freshness table, "Price snapshots"), both accepted.
- **Blocks:** the Phase 3 switch-over, #440, which has a hard date of 2027-03-01. The part #440 needs is separated out in [Minimum for the switch-over](#minimum-for-the-switch-over) and can be accepted before the rest.
- **Not verified against Scrydex.** The project has no Scrydex key yet. Every Scrydex fact below comes from designs 0001 and 0002 and `docs/research/scrydex-api.md`. Items marked *(unverified)* are collected in [Appendix F](#appendix-f-to-verify-with-a-live-key).

## Context

**What the app shows today.** Prices come from pokemontcg.io in two marketplace-shaped blocks, and the UI mirrors them:

- **Card detail** has two outlined cards, `TcgPlayerPriceCard` and `CardMarketPriceCard`, each with a "Last updated" line and a Buy button. One lists up to five fixed variants in dollars, the other a trend price and three averages in euros.
- **Deck builder and booster pack builder** show `DeckPrices` and `PackPrices`: a total and a "Purchase @" button per marketplace. The presenters compute the totals from the lowest TCGPlayer market price across variants and the Cardmarket average. A card with no price silently counts as zero.
- **Collection.** `CollectionCard` and the collection editor offer the variants that have a TCGPlayer price. No value is shown.
- **Grid tiles, search and the expansion screens** show no prices, and search has no sort control.
- **Formatting** is one `CurrencyFormatter` per platform. As the code reads, Android's uses compact notation with two significant digits, so a $915.43 card would show as about "$920" there and in full on iOS and desktop.

**What changes underneath.** Designs 0001 and 0002 replace all of that data:

| Fact | Source |
|---|---|
| Prices attach to a variant, whose name is an open string | 0001 section 4 |
| Raw prices: a row per condition (NM, LP, MP, HP, DM) with `market` and `low`. Graded prices: a row per grading company and grade with `market`, `low`, `mid`, `high`. Any number can be missing | 0002 "Wire types" |
| A row may carry price trends for 1, 7, 14, 30, 90 and 180 days | research notes |
| Currency is per price: USD, and JPY for Japanese cards. Nothing is converted | 0001 section 3 |
| One fetch time per variant, `pricesFetchedAt`. Past 48 hours a price is shown with its date. On Starter, long-tail prices may be about 8 days old | 0002 freshness table, roadmap |
| Graded prices and trends may be absent on the current plan *(unverified)*; `/v1/config` reports this per game. Lists carry raw prices only | 0002 "Wire types" |
| No marketplace names or links. No price history served in the first release | roadmap, 0002 |
| A collection entry is per variant, with optional condition or grade. Totals are a map of currency to amount plus a count of cards without a price | 0001 sections 5.3, 6 |

Nothing in the current price UI survives that change, so this document designs its replacement.

## Goals and non-goals

**Goals**

1. Say where prices appear, and what each place shows.
2. Design the card detail price section for raw prices, graded prices, trends, age and every unhappy state.
3. Fix one rule for the single price shown where space is tight, and one set of rules for deck, booster pack and collection value.
4. Never show a number that is wrong by construction: no currencies added together, no missing price counted as zero, no stale price without its date.
5. Work without colour, with a screen reader and at large text sizes.
6. Name the smallest subset #440 needs.

**Non-goals**

- Price history charts, listings, price alerts, population reports and sealed products. [Left for later](#left-for-later) says how the layout leaves room.
- Currency conversion.
- What a tier may see (design 0003). Nothing here is gated by tier.
- Game switching, per-game theming and renaming Pokémon-named widgets (the multi-game UX design).
- A Settings entry for any of this. Settings has its own design.
- Changes to wire types or backend routes. This design needs none.

## Proposal

### Summary of recommendations

| Topic | Recommendation |
|---|---|
| Card detail | One `PriceCard` replaces both marketplace cards: date, variant selector, near-mint headline with trend, raw table by condition, graded table collapsed below |
| Headline price | Near-mint raw market price of the first variant that has one. The same rule on tiles, rows, sort and deck totals |
| Totals | One subtotal per currency, never added together, with a count of unpriced cards and the oldest price date |
| Graded and trends absent | Hidden, not disabled. The one explanation appears where the user owns a graded copy |
| Module | A new shared `:ui:pricing` module for composables and formatting; rules as pure functions in `:core` |

### 1. Where prices appear

| Place | Shows | Minimum for #440 |
|---|---|---|
| Card detail | `PriceCard` (section 3) | Yes, raw prices only |
| Deck builder sheet | `ValueSummary` (section 5) | Yes |
| Booster pack builder sheet | `ValueSummary`, titled "Pack value" | Yes |
| Collection card and collection editor | Variants from the card, not from prices; value per variant and per entry (section 6) | Variants only, no values |
| Grid tiles in browse, expansion and search | Headline price under the image (section 4) | No |
| List rows in deck, pack and collection lists | Headline price for one copy, right-aligned | No |
| Search and browse | Sort by price, where the data source supports it (section 7) | No |
| Expansions screen and expansion detail | Collection value (section 6) | No |

**Not on the deck list or the booster pack list.** A total there needs fresh prices for every deck at once, and the deck list is the screen that must work with no catalog (0001 section 5.2). The value is one tap away.

### 2. The headline price

Where there is room for one number, it is the **headline price**: the near-mint raw market price of the first variant, in Scrydex's order, that has one. Design 0001 already stores it on the card (`headline_price`, `headline_currency`), and design 0002's price sort uses the same definition, so a list sorted by price is visibly in order.

Refinements this design adds:

- **Rows flagged signed, error or perfect are skipped.** They describe unusual copies. What each flag means in practice is *unverified*.
- **Only `market` counts.** If the near-mint row has no market price the variant has no headline, even when `low` exists.
- **No fallback to another condition.** A lightly-played price shown without a label would be read as near mint, and a label does not fit on a tile.
- **No headline means "—"**, never "$0.00".

**One request to design 0001.** `cards` gains `headline_variant` and `headline_fetched_at` next to the two headline columns. The first tells card detail which variant to select; the second lets a list or a total know its age without decoding JSON. The catalog database has no migrations, so this costs nothing but the edit. See [Open questions](#open-questions).

**Trade-off.** "First variant" depends on Scrydex's ordering, which is *unverified*. If a first-edition or special variant comes first for some cards, their headline will look high. The alternative, cheapest variant, is in [Alternatives considered](#alternatives-considered).

### 3. Card detail: the price card

![Card detail on a phone](assets/0004/card-detail-phone.svg)

One outlined card titled "Prices" replaces `TcgPlayerPriceCard` and `CardMarketPriceCard`. It sits where they sit today, below the collection card. From top to bottom:

1. **Price date.** "As of 21 Dec", from the selected variant's `pricesFetchedAt`, always an absolute date in the device's locale and time zone. Up to 48 hours old it is quiet text. Past 48 hours it becomes an outlined chip with a clock icon. It is never relative ("3 days ago"), so a wrong device clock can mis-style the label but cannot show a wrong date.
2. **Variant selector.** A horizontally scrolling row of single-select chips, in Scrydex's order. Hidden when the card has one variant. The headline variant starts selected. Selecting a variant also switches the card image when the variant has its own. Labels come from a small table of known variant names, and an unknown name is humanised (`reverseHolofoil` becomes "Reverse Holofoil").
3. **Headline.** The selected variant's near-mint market price in large type, labelled "Near Mint · Market".
4. **Trend.** Beside the headline, the 7-day trend of the near-mint row: an arrow, the percentage and the window ("▼ 1.8% · 7 days"). A second line gives 30 and 90 days. The 1, 14 and 180-day windows are not shown: with prices refreshed every few days a 1-day change is mostly noise, and six windows do not fit a phone.
5. **Raw table.** One row per condition that has data, in the fixed order NM, LP, MP, HP, DM, with full condition names and Market and Low columns. A missing number is "—".
6. **Graded section.** A collapsed row, "Graded prices", listing the grading companies that have data. Expanded, it shows a chip per company and a row per grade, highest first, with Market and "Low – High". Mid appears at expanded width only. Rows flagged signed, error or perfect sit in a further collapsed group at the bottom.

There is no Buy button and no marketplace name.

**Expanded width.** At an expanded window width, card detail becomes two panes: the card image stays put on the left and everything else scrolls on the right. Inside the price card, raw and graded tables sit side by side and the three trends share the headline's line.

![Card detail at expanded width](assets/0004/card-detail-expanded.svg)

**States.**

![Price card states](assets/0004/price-card-states.svg)

| State | When | Shows |
|---|---|---|
| Loaded | Raw prices are stored for at least one variant | Panels A or C. Shown at once from the catalog, with no spinner over stored prices |
| Loading | Nothing stored for this card and a fetch is running | Panel B, a skeleton the same height as a typical loaded card |
| No price data | Prices were fetched and every variant's list is empty | Panel D |
| Variant has none | Other variants have prices, the selected one does not | Panel E |
| Unavailable | Never fetched, and the fetch failed or the device is offline | Panel F. Retry while online; automatic reload when the connection returns |
| Graded loading | Graded prices are available for the game but not yet fetched for this card | The graded row shows a small progress indicator. If the fetch fails the row is hidden, with no error |

- **A failed refresh over stored prices is silent.** The stored prices stay, and the date already says how old they are.
- **Offline, from a deck or the collection,** card detail renders from the card snapshot, which has no prices (0001 section 5.2). The price card shows Unavailable and the rest of the screen works.
- **No manual refresh.** The backend cannot return anything newer than it has, and on-demand refresh is deferred to design 0003.

### 4. Tiles and rows

![Tiles, rows and the sort menu](assets/0004/tiles-and-rows.svg)

- **Tiles** get one line under the image: the headline price. Today's count and collected badges are unchanged.
- **Rows** in the deck, pack and collection lists show the headline price for one copy, right-aligned. Multiplying by the count is the value summary's job.
- **A stale price carries a clock glyph**, not its date. On the Starter plan most long-tail prices are stale, and a date on every tile would crowd out the price. The glyph's content description and desktop tooltip give the date, and the date itself is one tap away on card detail. This is a narrower reading of "any price older than 48 hours is shown with its date", so it is an [open question](#open-questions).
- **Tiles drop the cents from 1,000 upward** ("$1,235"). Everything else shows full precision.

### 5. Deck and booster pack value

![Value summary states](assets/0004/value-summary.svg)

`ValueSummary` replaces `DeckPrices` and `PackPrices` in the two builder sheets. The "Purchase @" buttons go.

Rules:

1. **Each card counts as its headline price times its count.** A deck does not record which variant the user means, so it uses the one rule the user already sees on every tile and row. The lines of a deck add up to its total.
2. **One subtotal per currency. Subtotals are never added together** and nothing is converted. The currency with the most cards comes first.
3. **A card with no headline price is unpriced.** It adds nothing, and the summary says how many cards are unpriced. A missing price is never zero.
4. **Age.** If any price that went into the total is older than 48 hours, the summary shows "Oldest price: 21 Dec".
5. **All boards count.** Per-board subtotals wait for a game that has more than one board.
6. **The label is "Near-mint market prices"**, so the number is not read as a purchase quote.
7. **Money is added in minor units** (cents, whole yen) after rounding each price once, so totals do not drift.

The repository computes the value (0001 section 6) and the presenter only maps it into `LoadState`. Editing the deck never waits on it. The states and what triggers a refresh are in [Appendix B](#appendix-b-value-states-and-refresh).

### 6. Collection value and refinement

![Collection value and the refine sheet](assets/0004/collection.svg)

**Which variants are offered** is now the card's variant list, not "variants that have a price". A card with no price data can still be collected. An entry whose variant Scrydex no longer lists stays visible as an unrecognised variant (0001 section 5.3) and is unpriced.

**Value of one entry**, count times:

| Entry | Price used | If that price is missing |
|---|---|---|
| No condition, no grade | Near-mint raw market price of the entry's variant | Unpriced |
| With a condition | That condition's raw market price for the variant | Unpriced. It does not fall back to near mint, which would overstate it |
| Graded | That grading company and grade's market price for the variant | Unpriced, and counted separately as graded |

Flagged rows are never used. Totals follow the deck rules. An unrefined entry is labelled "valued as Near Mint", because that is an assumption about the user's card.

**Where the value appears.**

- **Collection card** on card detail and in the collection editor: the total in the header, the value per variant, and, once any copy has a condition or grade, a list of entries with their own values (panel A).
- **Expansion detail:** beside the existing progress bar (panel D).
- **Expansions screen:** a "Your collection" summary at the top (panel C). The app has no collection screen today; whether it should is the multi-game UX design's question, and this card can move there.

**Refinement flow** (panel B). The counter on a variant stays the quick add: one tap, an entry with no condition and no grade. "Set condition or grade" opens a sheet that moves some unrefined copies to a condition, or to a grading company and grade. Each choice shows its price. The choices are a bundled list per game, extended by what appears in the card's own prices.

### 7. Sort by price

Search and browse get a sort menu: release date, name, number, and price in both directions. The price options appear only when the data source can sort by price. That is always the case in backend mode. In desktop direct mode it depends on Scrydex *(unverified)*, and until verified the options are absent there. Unpriced cards sort last in both directions (0002 "Search"). A search runs in one language, so a result list is expected to be in one currency *(unverified)*.

### 8. When graded prices or trends are absent

**Recommendation: hide, do not disable.**

- The graded section is shown when the game's capability says graded prices exist, or when graded rows are already stored for the card (which is how direct mode discovers them, per 0002). Otherwise it is not rendered.
- Trend indicators are shown when the near-mint row carries trends. Otherwise nothing is rendered in their place.
- **The one explanation.** A user can still record a graded copy when graded prices are absent. That entry's value is "—" with the line "Graded prices aren't available yet", in the collection card and the refine sheet.

**Why not disabled with an explanation.** The limit is the project's Scrydex plan, which the user did not choose and cannot change. A disabled section would advertise missing data on every card. If design 0003 later ties graded prices to a tier, a locked state has a reason to exist then, and the section is already a separate slot.

### 9. Currency and number formatting

- **A price is shown in its own currency**, with that currency's usual decimals: two for USD, none for JPY.
- **The device locale decides** grouping, the decimal mark, where the symbol goes and how it is disambiguated: a US user sees "$915.43", a Canadian user "US$915.43". The platform formatter does this from the ISO currency code.
- **Full precision everywhere**, except tiles from 1,000 upward. No compact notation ("$1.2K") below a million.
- **An unknown currency code** is shown as the number followed by the code. Scrydex says EUR is planned.

One `formatMoney` function replaces the per-platform `CurrencyFormatter`. Examples, dates, percentages and labels are in [Appendix C](#appendix-c-formatting).

### 10. Accessibility

- **Colour is never the only signal.** A trend is an arrow shape, a spoken direction and a colour. Stale is a clock icon and a chip outline. Unpriced is a dash and a sentence.
- **Trend colours** are two extra colour roles harmonised with the theme, the way Campfire adds its success colour. They mark direction, not good or bad: a rising price is good news for an owner and bad news for a buyer.
- **Each table row is one spoken phrase**: "Near Mint, market 915 dollars 43, low 868 dollars".
- **Large text.** Above a font scale of about 1.3, a table row stacks: the condition on one line, the labelled values beneath. A tile's price stays on one line.

Spoken forms, contrast, keyboard use and the large-text layout are in [Appendix D](#appendix-d-accessibility).

### 11. Loading and errors, in line with the data layer

- **The catalog database is the source of truth** (0001). Every price surface renders stored prices at once and refreshes behind them.
- **UI state uses `LoadState`.** Stale is not a load state; it is a property of loaded data, carried as the fetch time.
- **Three kinds of "no price" stay distinct**, as they are on the wire in 0002: *not loaded* (the list is absent), *none* (the list is empty) and *no market value* (the row exists, the number is missing).
- **Price age comes from `pricesFetchedAt`**, never from when the app fetched. The device clock only decides whether 48 hours have passed.
- **The app does not poll.** It refreshes when prices pass 0002's freshness window, and in backend mode not before the expansion's `nextPriceRefreshNotBefore`.

### 12. Screens, state types and composables

Module names follow the target standard in `CLAUDE.md` (`api`, `impl`, `ui`), which Phase 1 completes before Phase 3. The full module-by-module table and the signatures are in [Appendix A](#appendix-a-types-and-signatures).

- **`:core`** (`app.deckbox.core.pricing`) gets the rules as pure functions and small types: `Money`, `HeadlinePrice`, `Valuation`, `PriceAge`.
- **`:ui:pricing`**, a new shared UI module, gets the composables (`PriceCard`, `ValueSummary`, `HeadlinePriceText`, `PriceAgeLabel`, `TrendIndicator` and the two tables), `formatMoney` and their strings.
- **One new Circuit screen:** `CollectionRefineScreen` with its presenter, UI and state, in `:features:collection`. It is a bottom-sheet overlay that returns a result.
- **Changed UI state:** `CardDetailUiState`, `DeckBuilderUiState`, `BoosterPackBuilderUiState`, `CardCollectionEditorUiState`, `ExpansionsUiState`, `ExpansionDetailUiState` and `BrowseUiState`.
- **Changed repositories:** the deck, booster pack and collection repositories each gain a value flow. Presenters stop computing totals.
- **Deleted:** `TcgPlayerPriceCard`, `CardMarketPriceCard`, `PricingHeader`, `PriceUnit`, `DeckPrices`, `PackPrices`, their state types, `CurrencyFormatter` and `CurrencyType`.

Which variant is selected is presenter state, because it also drives the image. Whether the graded section is open and which grading company is selected are remembered in the composable; they affect nothing else.

**Why a new `:ui:pricing` module.** Four feature UI modules need the same composables and formatter. `:common:compose` could hold them, but pricing brings its own strings and rules, and the target layout has `:ui:*` for shared UI. The tile and row stay in `:common:compose` and take slots, so it does not depend on pricing.

### Minimum for the switch-over

#440 replaces the data layer in one change and has to delete the old price types, so it needs a price UI that compiles against the new model and loses nothing a user has today except buy links. That is:

| # | Piece | Scope |
|---|---|---|
| M1 | `:core` pricing functions | Headline rule, deck and pack totals, `PriceAge`, with tests |
| M2 | `formatMoney` | USD and JPY, locale-aware, full precision |
| M3 | `PriceCard`, raw only | Date label with the 48-hour chip, variant selector, near-mint headline, raw table; the Loaded, Loading, No price data, Variant has none and Unavailable states |
| M4 | `ValueSummary` | Per-currency subtotals, unpriced count, oldest date, loading and unavailable; in both builder sheets |
| M5 | Collection card and editor | Variants listed from the card; quick add and remove per variant; no values |
| M6 | Removals | Both marketplace cards, both price composables, every buy and purchase button |

**Not needed for #440:** trends, graded prices, tile and row prices, sort by price, collection value, the refine sheet, the two-pane layout and the two `headline_*` columns (M4 can find each headline's fetch time through a join until they exist).

M1 to M6 are sections 2, 3 (without items 4 and 6), 5, 9, 11 and the first paragraph of 6. If the rest of this document needs more review, those sections can be accepted alone, and the remaining sections follow in a later revision.

### Left for later

| Later feature | Where it goes | What is reserved now |
|---|---|---|
| Price history chart | Inside the price card, between the headline and the raw table | The headline block and the tables are separate children of the card, so a chart is a new child. The 7, 30 and 90-day trend line becomes the chart's range selector |
| Listings (completed sales) | Their own card directly below the price card | Nothing; card detail is a column of cards |
| Price alerts | An action in the price card's header, beside the date | The header row already has a trailing area. Needs accounts and push, so it follows design 0003 |
| Population reports | A column in the graded table | The graded table is a component with its own state |
| Per-condition and per-grade trends | A column at expanded width | |
| A display currency | A setting, then a second line under each subtotal | Totals stay per currency in the model |

How a history chart would draw gaps, and one thing the backend would need for it, is in [Appendix G](#appendix-g-drawing-gaps-in-price-history).

## Alternatives considered

**A. Cheapest variant as the headline and for deck totals.** This is what the app does today for decks, and "what does this deck cost to build" is a fair question. Not chosen because it would disagree with design 0002's price sort and with the stored `headline_price`, so a sorted list would look out of order unless both accepted designs changed. It stays an open question, because it is a product call.

**B. Keep two cards on card detail, one for raw and one for graded.** Close to today's layout. Not chosen because the variant selector and the date apply to both, and two cards would repeat them or leave one card depending on the other.

**C. Every variant listed at once, with no selector.** What `TcgPlayerPriceCard` does. With five conditions per variant and open-ended variant lists this is a very long card on a phone, and it has no natural place for graded rows.

**D. Tabs for Raw and Graded.** Hides raw prices behind a tap whenever the user last looked at graded. Raw is what most users need, so it stays visible and graded expands beneath it.

**E. A date on every tile and row.** The literal reading of the freshness decision. Not chosen because on Starter most prices are stale and the date would be the loudest thing in the grid.

**F. No prices on tiles.** Parity with today, and what the minimum ships. Not chosen for the full design because price is what a collector scans a grid for.

**G. Converting everything to one currency.** Needs exchange rates the project does not have, and a converted total would hide which market a price came from.

Three more are argued where they arise: a fallback condition for the headline (section 2), disabling instead of hiding (section 8), and putting the composables in `:common:compose` (section 12).

## Open questions

**For the maintainer**

1. **Deck value: headline variant or cheapest variant?** Recommended: the headline variant, so tiles, rows, sort and totals agree. Choosing cheapest means amending the headline rule in 0001 and the sort in 0002.
2. **Is a clock glyph on tiles and rows enough to meet "a stale price is shown with its date"?** Recommended: yes, with the date in the glyph's description and on card detail. This narrows an accepted decision, so it needs a decision.
3. **Hidden or disabled when graded prices and trends are absent?** Recommended: hidden.
4. **Where does the whole-collection value live?** Recommended: a summary at the top of the expansions screen for now, moved if the multi-game UX design adds a collection screen.
5. **May design 0001 be amended** to add `headline_variant` and `headline_fetched_at` to the catalog's `cards` table, and to say the headline skips flagged rows? Recommended: yes. Catalog only, no migration.
6. **Desktop direct mode spends the user's credits.** Recommended: opening a deck refreshes its prices at most once a day (about one credit *(unverified)*); the whole-collection value is recomputed from stored prices and refreshed only when the user asks, with the cost shown first.
7. **Accept the minimum first?** Recommended: yes, if the full design is not accepted by the time #440's build work starts.

**Settled by testing**

- Everything in [Appendix F](#appendix-f-to-verify-with-a-live-key).
- Exact formatter output per platform and locale, pinned by tests in M2.
- The font scale at which table rows stack, tuned on a small phone.

## Rollout

Nothing here starts before approval. No source changes come with this document.

**Order and issues.**

| Step | Issue | Depends on |
|---|---|---|
| 1 | M1: pricing functions in `:core` | 0001's domain types existing as unused modules |
| 2 | M2 and M3 and M4: the `:ui:pricing` module with `formatMoney`, `PriceCard` (raw) and `ValueSummary` | Step 1 |
| 3 | M5 and M6 inside #440: wire card detail, both builders and the collection card to the new modules; delete the old composables | Steps 1 and 2 |
| 4 | Trends and graded section | The verification spike saying which of them the plan returns |
| 5 | Tile and row prices, sort by price | #440 merged; the `headline_*` columns |
| 6 | Collection value on the collection card and the expansion screens | #440 merged |
| 7 | Refine sheet | Step 6 |
| 8 | Two-pane card detail at expanded width | #440 merged |

Steps 1 and 2 are new modules that nothing uses, so they merge ahead of #440 without changing the app, as 0001's rollout does for the data layer. Steps 4 to 8 are independent of each other, except that 7 follows 6.

**Tests.**

- **`:core`:** the headline rule, deck totals, and each row of the entry table in section 6, including two currencies, unpriced cards, flagged rows, rounding and a graded entry with graded prices absent.
- **`formatMoney`:** fixed expectations for several locales, both currencies, an unknown code and the tile rule.
- **Presenters:** circuit-test with fakes for every state in section 3 and Appendix B.
- **Renders:** `*RenderTest` images of `PriceCard` and `ValueSummary` in every state, light and dark, at font scales 1.0 and 2.0, at phone and expanded widths.
- **Semantics:** the spoken text in Appendix D.

**Backing out.** Steps 4 to 8 are additive UI and each is reverted by reverting its PR. Steps 1 to 3 cannot be backed out apart from #440, because the old price types no longer exist after it. If a rule in section 2 or 5 proves wrong after release, it is a change to pure functions and, for the headline, a catalog content version bump.

---

## Appendix A: Types and signatures

**What is added and changed, by module.**

| Module | Added | Changed or removed |
|---|---|---|
| `:core` (`app.deckbox.core.pricing`) | `Money`, `HeadlinePrice`, `Valuation`, `PriceAge`, and the pure functions for headline selection, entry pricing and totals | `core/extensions/TcgPlayerPrices.kt` and `CurrencyType` are deleted with the old model |
| `:ui:pricing` (new) | `PriceCard`, `VariantSelector`, `RawPriceTable`, `GradedPriceTable`, `TrendIndicator`, `PriceAgeLabel`, `HeadlinePriceText`, `ValueSummary`, `formatMoney`, condition and variant labels, its own string resources | Replaces `CurrencyFormatter` in `:common:resources:strings` |
| `:common:compose` | Two colour roles for trend direction. A `caption` slot on the card tile and a trailing slot on the card list row | No pricing code |
| `:features:cards:ui` | `CardDetailUiState.prices` and `selectedVariant`; events `SelectVariant`, `RetryPrices`; the two-pane layout at expanded width | `TcgPlayerPriceCard`, `CardMarketPriceCard`, `PricingHeader`, `PriceUnit` deleted. `CollectionCard` takes variant and entry state. Collection events carry a variant name, not the `Card.Variant` enum. The buy use of `OpenUrl` goes |
| `:features:decks:api`, `:ui` | `DeckRepository.observeValue`, `refreshPrices`. `DeckBuilderUiState.value`; event `RetryValue` | `DeckPrices`, `DeckPriceState`, `DeckPrice` deleted. The presenter no longer computes totals |
| `:features:boosterpacks:api`, `:ui` | The same pair on the booster pack repository and builder | `PackPrices`, `PackPriceState`, `PackPrice` deleted |
| `:features:collection:api`, `:ui` | `CollectionRepository.observeValue`. A new screen: `CollectionRefineScreen`, `CollectionRefinePresenter`, `CollectionRefineUi`, `CollectionRefineUiState` (a bottom-sheet overlay that returns a result) | `CardCollectionEditorUiState.variants` becomes variant and entry state |
| `:features:expansions:ui` | `collectionValue` on `ExpansionsUiState` and `ExpansionDetailUiState` | |
| `:ui:browse` | `BrowseUiState.sort` and `sortOptions`; event `ChangeSort` | |

**Signatures.** Sketches. Names are settled in implementation review.

```kotlin
// :core, app.deckbox.core.pricing

data class Money(val minorUnits: Long, val currency: String)   // ISO 4217 code, as delivered

data class HeadlinePrice(val money: Money, val variant: String, val fetchedAt: Instant)

sealed interface PriceAge {
  val asOf: Instant
  data class Fresh(override val asOf: Instant) : PriceAge
  data class Stale(override val asOf: Instant) : PriceAge        // older than 0002's label threshold
}

data class Valuation(
  val subtotals: List<Subtotal>,      // one per currency, most cards first
  val pricedCount: Int,               // copies
  val unpricedCount: Int,             // copies with fetched prices and no usable one
  val unpricedGradedCount: Int,       // subset of unpricedCount; collection only
  val notLoadedCount: Int,            // copies whose prices have never been fetched
  val oldestPriceAt: Instant?,
)
data class Subtotal(val money: Money, val cardCount: Int)

fun Card.headlinePrice(): HeadlinePrice?
fun CardVariant.rawPrice(condition: String): Price.Raw?                 // unflagged rows only
fun CardVariant.gradedPrice(company: String, grade: String): Price.Graded?
fun priceAge(fetchedAt: Instant, now: Instant): PriceAge
```

```kotlin
// Feature api modules
interface DeckRepository {
  fun observeValue(deckId: String): Flow<Valuation>
  suspend fun refreshPrices(deckId: String): Result<Unit>
}
// The booster pack repository gains the same two functions.
interface CollectionRepository {
  fun observeValue(scope: CollectionScope): Flow<Valuation>   // All, Expansion(key), Card(key)
}
```

```kotlin
// :ui:pricing
@Composable fun PriceCard(state: PriceCardState, onSelectVariant: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier)
@Composable fun ValueSummary(title: String, value: LoadState<out Valuation>, onRetry: () -> Unit, modifier: Modifier = Modifier)
@Composable fun HeadlinePriceText(price: HeadlinePrice?, style: MoneyStyle, modifier: Modifier = Modifier)
@Composable fun PriceAgeLabel(age: PriceAge, modifier: Modifier = Modifier)
@Composable fun TrendIndicator(percentChange: Double, windowDays: Int, modifier: Modifier = Modifier)

expect fun formatMoney(money: Money, style: MoneyStyle = MoneyStyle.Full, locale: Locale = Locale.current): String
enum class MoneyStyle { Full, Tile }

@Immutable data class PriceCardState(
  val variants: ImmutableList<VariantOption>,   // name, label, hasPrices
  val selectedVariant: String,
  val prices: LoadState<out VariantPrices>,     // for the selected variant
  val graded: GradedState,                      // Hidden, Loading, Loaded(rows by company)
)
@Immutable data class VariantPrices(
  val age: PriceAge,
  val headline: Money?,
  val trends: ImmutableList<Trend>,             // empty when not delivered
  val raw: ImmutableList<RawRow>,               // condition, market, low
  val flagged: ImmutableList<FlaggedRow>,
)
```

```kotlin
// :features:cards:ui
data class CardDetailUiState(
  /* existing fields, minus evolvesTo (0001) */
  val prices: PriceCardState,
  val collection: CollectionCardState,           // variants, entries, value
  val eventSink: (CardDetailUiEvent) -> Unit,
) : CircuitUiState

// added to CardDetailUiEvent
data class SelectVariant(val name: String) : CardDetailUiEvent
data object RetryPrices : CardDetailUiEvent
data class IncrementCollectionCount(val variant: String) : CardDetailUiEvent   // was Card.Variant
data class DecrementCollectionCount(val variant: String) : CardDetailUiEvent
data class RefineCollection(val variant: String) : CardDetailUiEvent           // opens CollectionRefineScreen
```

## Appendix B: Value states and refresh

**What `ValueSummary` shows.**

| Stored prices | Refresh | Shows |
|---|---|---|
| All cards loaded | Any | The valuation (panels A, B, E) |
| Some or all not loaded | Running | Loading (panel C) |
| None loaded | Failed or offline | Unavailable, with Retry when online (panel D) |
| Some not loaded | Failed or offline | The valuation for what is loaded, plus "Prices not loaded for N cards" and Retry |

**What triggers a refresh.**

| Surface | Backend mode | Desktop direct mode |
|---|---|---|
| Card detail | On open, if the card's prices are past the freshness window; also fetches graded rows when the game has them | The same. One Scrydex request |
| Deck or booster pack builder | On open, if any card's prices are not loaded or past the window. One `refresh(keys, withPrices)` call (0001 section 8) | The same, at most once a day per deck. About one credit if id batching works *(unverified)* |
| Whole collection, expansion value | In the background, at most once a day, in batches of 100 | Never automatic. A button states the approximate credit cost first. Otherwise the value uses stored prices and reports how many cards are not loaded |
| Tiles and rows | Never. They show what the list response stored | The same |

In backend mode none of these cost Scrydex credits (0002), and the app does not ask for an expansion's prices before `nextPriceRefreshNotBefore`.

**Rounding.** A price is converted to minor units once, with half-up rounding at the currency's number of decimals, and multiplied by the count as an integer. Decimals per currency come from the platform's currency data, with two as the default for an unknown code.

## Appendix C: Formatting

Typical output of the platform formatters. The exact strings differ slightly between Android, iOS and the JVM and are pinned by tests; they are not requirements.

| Device locale | USD 915.43 | JPY 12800 | USD 1234.5 on a tile |
|---|---|---|---|
| en-US | $915.43 | ¥12,800 | $1,235 |
| en-CA | US$915.43 | JP¥12,800 | US$1,235 |
| de-DE | 915,43 $ | 12.800 ¥ | 1.235 $ |
| ja-JP | $915.43 | ¥12,800 | $1,235 |

- **Dates:** the locale's medium date without the year when the date is in the current year ("21 Dec", "Dec 21"), with the year otherwise.
- **Percentages:** one decimal, locale decimal mark, no plus sign in the visual form because the arrow carries direction.
- **Missing value:** an em dash, in the muted text colour.
- **Variant labels:** a bundled table of known names per game, translated with the rest of the strings. An unknown name is split at capitals and title-cased. The set of names per game is *unverified*.
- **Condition labels:** Near Mint, Lightly Played, Moderately Played, Heavily Played, Damaged. An unknown condition code is shown as delivered.
- **Grades** are shown as delivered ("10", "9.5") after the grading company's name.

## Appendix D: Accessibility

| Element | Visual | Spoken or described as |
|---|---|---|
| Trend | Arrow, percentage, window | "Down 1.8 percent over 7 days" |
| Stale date chip | Clock icon, "As of 21 Dec" | "Prices as of 21 December" |
| Stale glyph on a tile | Clock icon before the price | "915 dollars 43, as of 21 December" |
| Raw row | Three columns | "Near Mint, market 915 dollars 43, low 868 dollars" |
| Graded row | Three or four columns | "PSA 10, market 2,567 dollars 88, low 2,350 dollars, high 2,650 dollars" |
| Missing value | "—" | "no price" |
| Variant chip | Chip, check mark when selected | "Holofoil, selected, 1 of 3" |
| Subtotals | Two large numbers | Each read with its currency name; never read as one sum |
| Unpriced line | Icon and sentence | The sentence |

- Text and icons meet 4.5:1 contrast against the card surface in every theme, including the two trend colours.
- The price card is a heading-level landmark ("Prices"), and the graded row is an expandable control with its state announced.
- Skeletons are announced once as "Loading prices", not per bar.
- Layout at large text: rows stack as section 10 describes; the variant row keeps scrolling horizontally; the headline and its trend wrap onto two lines; the value summary's subtotals move below the title.
- Desktop: every chip, row expander and Retry is reachable by keyboard, with a visible focus ring.

## Appendix E: What happens to today's price UI

| Today | Becomes |
|---|---|
| `TcgPlayerPriceCard`, `CardMarketPriceCard`, `PricingHeader`, `PriceUnit` | `PriceCard` in `:ui:pricing` |
| "Last updated @" line | The price date, a chip after 48 hours |
| Buy button on card detail | Removed (decided) |
| `DeckPrices`, `PackPrices` and their state types | `ValueSummary` over `Valuation` |
| "Purchase @" buttons | Removed (decided) |
| Totals from lowest TCGPlayer market price and Cardmarket average, computed in presenters | Totals from the headline price, computed in the repository |
| A missing price counted as zero | Counted as unpriced and reported |
| A USD row and a EUR row per deck | One subtotal per currency actually present |
| Collection variants chosen by which prices exist | The card's variant list |
| `Card.Variant` enum in collection events | Variant name |
| `CurrencyFormatter`, `CurrencyType` | `formatMoney` over `Money` |
| Cardmarket trend price and 1, 7, 30-day averages | Price trends, when delivered |

## Appendix F: To verify with a live key

These extend the lists in designs 0001 and 0002. None blocks the minimum.

1. The order of `variants[]`, and whether the first priced variant is the ordinary one for typical cards. This decides how good the headline rule is.
2. What `is_perfect`, `is_signed` and `is_error` mark in practice, and how often flagged rows occur.
3. Whether the Starter plan returns graded rows and trends (0002 Appendix C, item 2).
4. Which conditions, grading companies and grade strings occur (0001, item 13).
5. The currency of graded prices for Japanese cards (0001, item 4), and whether one language's search results can mix currencies.
6. Whether `percent_change` is a percentage (the documented example suggests so) and whether trends are relative to the price's own date.
7. Whether a near-mint row can exist with a `low` and no `market`, and how common that is.
8. Whether Scrydex can sort by price, for direct mode (0002 Appendix C, item 12).
9. The credit cost of refreshing one deck's prices in direct mode (0002 Appendix C, item 11).

## Appendix G: Drawing gaps in price history

Not part of this design. Issue #462 asks how gaps would be drawn if history arrives.

Design 0002 writes a price snapshot only when the price changed, and only on days the price was fetched. A chart must therefore be a step line, holding each value until the next recorded change, with a marker on every real data point and nothing drawn after the last fetch time.

![How a history chart would draw gaps](assets/0004/history-gaps.svg)

**A gap this design cannot close.** From the snapshot table as designed, "the price did not change" and "nobody fetched it" look the same. Shading the periods with no fetch, as the sketch does, needs the backend to keep fetch dates per page or per variant. That is a question for the price-history design, raised here so it is not found late.
