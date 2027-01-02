# Design 0004: Pricing UI for the switch-over

## Status

**Accepted (2026-12-29)** as the switch-over minimum. The deferred parts are not accepted here and await a Phase 5 pricing design. Revision 2. Tracking issue: #462 (parent #388). PR: #468.

- **Scope:** the price UI the Phase 3 switch-over (#440, target date 2027-03-01) needs, and nothing more. By maintainer decision the rest of the first draft moves to a future Phase 5 pricing design ([Deferred](#deferred-to-the-phase-5-pricing-design)).
- **Builds on:** design 0001 (sections 5.3 and 6) and design 0002 ("Wire types", the freshness table, "Direct mode"), both accepted.
- **Revised together with** design 0005 (settings, PR #467) and design 0006 (multi-game UX, PR #466). The one list of what #440 needs across all three is [`switch-over-scope.md`](switch-over-scope.md), which arrives with PR #466.
- **First measured against Scrydex on 2027-01-02** ([amendment 5](#amendment-5)). Items marked *(unverified)* are collected in [Appendix E](#appendix-e-to-verify-with-a-live-key), which says what is answered.

## Amendment 1 (2026-12-29): prices never fetched

**Accepted by the maintainer on 2026-12-29** (PR #510). It follows from design 0001's amendment 2, which answers gaps found while building the domain types (#432, PR #508). Nothing a user sees changes.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Appendix A | States how one card is counted as priced, unpriced or not loaded, from `rawPrices` and `pricesFetchedAt` on `CardVariant`. | `CardVariant` had no fetch time, so `fetchedAt` and `notLoadedCards` could not be computed. A card with only some variants fetched was not covered. |
| A2 | Appendix D | Records that graded rows can be older than `pricesFetchedAt`. | For the Phase 5 design. |

## Amendment 2 (2026-12-29): price refresh time and unreadable cards

**Accepted by the maintainer on 2026-12-29** (PR #513). It follows from amendment 3 to designs 0001 and 0002. The price UI does not change.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 3, Appendix B | `nextPriceRefreshNotBefore` belongs to a variant's prices, not to the expansion. | Design 0002 amendment 3, A1. |
| A2 | Appendix A | A card rebuilt from an unreadable snapshot counts as not loaded. | It has no variants, so the rule would have called it unpriced, as if its prices had been fetched. |

## Amendment 3 (2026-12-31): cards the catalog does not have

**Accepted by the maintainer on 2026-12-31** (PR #596). Appendix B shows the refresh button, or starts a refresh, whenever cards are not loaded. For a card that Scrydex does not know that never ends: in backend mode the deck would cost a request on every open, and in direct mode a credit on every press. PR #593 (#492) already leaves such cards out of the refresh; this amendment records that rule and says what the summary shows. The text below is corrected in place and marked "amendment 3".

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 3, Appendix B | A card reported missing starts no refresh, adds no credits and is not sent. [The rule](#cards-reported-missing) is in section 3. | Asking again would bring nothing and cost a request or a credit each time. |
| A2 | Section 4, Appendices A and B | Such cards have their own count, `missingCards`, and their own line: "2 of 60 cards were not found on Scrydex." | "Not loaded" suggests that loading them would help. |
| A3 | Section 4, Appendix B | The skeleton and "Prices not loaded" need at least one card that can still be fetched. A deck of only missing cards shows a dash and the line from A2. | With nothing stored and no refresh to come, the merged `ValueSummary` shows the skeleton forever. |

**Maintainer decision** (2026-12-31): missing cards get their own line (option 1), rather than being counted in "Prices not loaded for N cards" with no button.

#493 builds A2 and A3, including the count in `:core` and in `observeValue`. A1 is merged.

**Erratum** (2026-12-31, with design 0005's amendment 3, PR #601; no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Appendix B, "No key" | "No key" includes a stored key that cannot be read, `ScrydexKeyState.Unreadable`. |

## Amendment 4 (2027-01-01): what the switch-over built

**Accepted by the maintainer on 2027-01-01** (PR #628). The switch-over (#440) was built on `phase3/switch-over` before these points went through design review. This amendment lists where the merged code added wording or behaviour that this document did not specify, or departed from it. Quoted texts are the strings in the code. The text below is corrected in place and marked "amendment 4".

Status:

- **Accepted as built:** this document was silent, and the built behaviour is now the design. Where the text below says nothing on a point, the table is the specification.
- **Departure, accepted as built:** the code contradicted this document, whose text is corrected below.
- **Changed:** the built behaviour was not accepted. The text below states the decided behaviour, and the code does not conform until the row names the pull request that built it.
- **Follow-up accepted:** accepted 2027-01-01, and not built until the row names the pull request that did. The row describes what was built at the time, and the note what was decided.

| # | Where | This document | Built | Why | Status |
|---|---|---|---|---|---|
| A1 | Section 3, "Cards reported missing" | Card detail asks for a missing card on every opening | `CardPricesPresenter` does not ask for a card already reported missing, by this or another screen, until the app restarts or the user presses Retry (PR #618) | Each opening would cost a credit in direct mode and bring nothing | **Departure, accepted as built** (round 19) ([note](#amendment-4-a1)) |
| A2 | Appendix B, "All cards loaded" | Only the valuation, whatever the refresh does | After a tap on the refresh button, `ValueSummary` shows "Loading prices…" in its place until the refresh ends (PR #622) | The button would disappear and nothing would show that the tap did anything. Asked for on #493 | **Departure, accepted as built** ([note](#amendment-4-a2)) |
| A3 | Appendix B, "Nothing stored, some cards not loaded", idle | In direct mode "Prices not loaded" with the refresh button, disabled at the daily limit | At the limit the shared notice "Today's credit limit is reached." takes the place of the whole summary, title included (`ValueSummary`, PR #625). The price card differs: it keeps its title and says "Today's credit limit is reached." in a line of its own (`FailedLoad`) | The same as with no key and in a build without a catalog | **Departure, accepted as built** ([note](#amendment-4-a3)) |
| A4 | Section 2, "States" | Silent on a tapped refresh over stored prices | `PriceCard` shows "Loading prices…" in place of the button. A refresh that the app starts by itself is not shown (PR #624) | As A2 | Accepted as built |
| A5 | Appendix B, "Some cards not loaded" | Silent on prices that are still wanted after the one automatic refresh | In backend mode `ValuePresenter` treats this as a failed refresh, with Retry, also when the request succeeded. An example is a card added since (PR #622) | A builder refreshes by itself once per opening, and a skeleton would never end | Accepted as built |
| A6 | Appendix B | Silent on a value that cannot be read from the database | "Prices could not be loaded." with Retry, which reads again and sends nothing (`ValuePresenter`, PR #622) | Nothing else would get the user out of it | Accepted as built |
| A7 | Section 2, item 4 | A row per condition "that has data"; a missing number is a dash | A row with neither a market nor a low price is left out (`rawRows` in `CardPriceStates.kt`, PR #618) | It would be a row of two dashes | Accepted as built |
| A8 | Section 2, panel D | "Scrydex has no prices for this card." when every variant's list is empty | The same text for a card with no variants, dated with the card's own fetch time (`pricesOf` in `CardPriceStates.kt`, PR #618) | Such a card has no variant to take a date from | Accepted as built |
| A9 | Sections 2 and 3 | Silent on how often a screen refreshes by itself | Once per opening. Coming back from another screen does not repeat it, and on card detail and in the builders a refresh of prices that has started finishes if the user leaves (PRs #618 and #622). Retry on a card reported missing is an exception, see A15 | Asking again would pay twice in direct mode | Accepted as built |
| A10 | Figure, panel F | The button says "Retry" | In direct mode it names its cost: "Retry · 1 credit", or "Retry · about N credits" in the builders (`RetryButton`; the strings came with PR #588) | Retry spends credits like a refresh does | Accepted as built |
| A11 | Sections 2 to 4 | Silent on a build without a catalog | Treated as no key: stored prices show without a button, and where nothing is stored the notice of design 0005, amendment 4, A3 shows (`CatalogStatus.refreshOffer`, PR #625) | Nothing can be fetched there either | Accepted as built |
| A12 | Section 3; figure, panel H | The limit error "links to Settings", the no-key state "links to the settings pane", and "Change it in Settings." stands under a disabled refresh button | Where Settings does not list the Scrydex page, all three are left out. At the limit with nothing stored, the price card then has its one line and no button (`RefreshControl` and `FailedLoad` in `PriceElements.kt`, `CatalogNotice`, PRs #624 and #625) | It would send the user to a page that is hidden | **Departure, accepted as built**, one decision with [design 0005, A1](0005-settings.md#amendment-4-a1) |
| A13 | Section 8 | Silent on a response whose prices are older than the stored ones | A variant's stored prices are replaced only by prices of the same age or newer, by `pricesFetchedAt`. Graded prices follow the raw ones, and the headline price is worked out from what is stored (`cardVariants.sq`, PR #620). Where that time has to come from in direct mode is [design 0002, amendment 6](0002-scrydex-access-and-proxy.md#amendment-6) | A search answered from an older cache undid a fresh refresh | Accepted as built |
| A14 | Section 5 | A variant that Scrydex no longer lists "stays visible" | Its copies can be removed but not added to. The minus button removes only copies without a condition or grade, and is off when there are none (`CollectionCard`, `CardCollectionEditorPresenter`, PRs #607, #609 and #611) | New copies of a retired variant make no sense, and a quick remove must not guess which graded copy to drop | Accepted as built |
| A15 | Section 3, "Cards reported missing" | Silent on a Retry that the user leaves | On a card reported missing, Retry uses a request that is cancelled when the user leaves card detail, and it is sent again on return. Scrydex may have counted the first one, so one tap on "Retry · 1 credit" can cost 2 (`CardPricesPresenter` calls `refresh`, which, unlike `refreshPrices`, does not outlive its caller) | Not intended. Found by reading the code, not observed | **Follow-up accepted**, built in [#637](https://github.com/r0adkll/DeckBox/pull/637) ([note](#amendment-4-a15)) |

A15 comes from [#629](https://github.com/r0adkll/DeckBox/issues/629), which collects the places where direct mode could spend credits wrongly and blocks the direct client (#431). No build links that client yet.

<a id="amendment-4-a1"></a>**A1. Missing cards on card detail.** Card detail asks for a missing card once per run of the app, and then only on Retry. It costs at most 1 credit per card and run, and none if another screen already had the card reported missing. Retry costs 1 credit each time, once A15 is fixed.

Such a card has a text of its own, "This card was not found on Scrydex.", with Retry, and screen readers announce it (`FailedLoad`, PR #630). Stored prices still show, and the limit and no-key texts come first.

<a id="amendment-4-a2"></a>**A2. Progress over a fully loaded value.** Only a refresh that the user asked for shows it. One that the app starts by itself stays silent.

<a id="amendment-4-a3"></a>**A3. The limit with nothing stored.** Stored prices stay visible at the limit, as before.

<a id="amendment-4-a15"></a>**A15. One Retry, two requests.** Decided: this request finishes like other refreshes do, even if the user leaves, before the direct client is linked (#431).

<a id="amendment-5"></a>
## Amendment 5 (2027-01-01): prices in two currencies

**Accepted by the maintainer on 2027-01-02** (PR #648). From the first measurement with a live key (#425), made on 2027-01-02 UTC. The findings are in `docs/research/scrydex-live-verification.md`, which reaches `modern` with PR #646. It goes with [amendment 7 of design 0001](0001-multi-game-card-model.md#amendment-7), which has the evidence for A1.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 2, items 2 to 4; "What changes underneath" | The price card has one row per condition **and currency**, so a Japanese variant can have two near-mint rows. | All 300 priced Japanese variants in the sample have a near-mint price in JPY, and 248 have one in USD. The other conditions are in USD. |
| A2 | Section 4, rule 1; Appendix A | A card is valued in one currency, that of its own market, which one function decides for every caller ([Q1 in design 0001](0001-multi-game-card-model.md#amendment-7-q1)). | Taking both would count the card twice. Today's code takes the row that comes first, variant by variant, which was JPY each time. |
| A3 | Section 2, after item 4; "What changes underneath" | Corrects a fact: Scrydex does send marketplaces, with a purchase link. Nothing is added to the price card. | The decision to drop buy links stands (design 0001, amendment 7, A10). |
| A4 | Appendix E | Says which items are answered. | |
| A5 | Section 2, "States" | In direct mode, opening a card again does not repeat a request that failed and was charged. | Design 0002, amendment 7, A3. |

**Maintainer decisions** (2027-01-02)

| Row | Point | Decision |
|---|---|---|
| A2 | Currency of a Japanese card | Its own market: JPY. Totals in two currencies are never added together |
| A5 | Failures that cost credits | Not repeated without a tap ([Q5 in design 0005](0005-settings.md#amendment-5-q5)) |

## Changes in this revision

This revision answers the independent review on PR #468 and applies the maintainer's round 7 and round 8 decisions.

**Maintainer decisions applied**

| Decision | Effect here |
|---|---|
| Approve the switch-over minimum now; the rest becomes a Phase 5 design | Tile and row prices, sort by price, collection value, graded prices, trends, the refine sheet and the two-pane card detail are removed from this document and listed under Deferred. Four wireframes are removed with them. |
| Deck and booster pack value use the **cheapest** priced variant, as today | Section 4. The headline rule in design 0001 and the price sort in design 0002 are untouched, and the catalog gains no columns. |
| Losing Cardmarket euro prices is accepted | Listed with every other loss in [What a user loses](#what-a-user-loses-at-the-switch-over). |
| Desktop direct mode never spends a credit automatically on stale data; a local daily credit limit exists | Sections 3 and 4, [Appendix B](#appendix-b-states-and-refresh). The cost wording matches design 0005's table. |
| When tiles gain prices later: a clock icon on tiles, the date on card detail | Recorded under Deferred for the Phase 5 design. Not built now. |
| 2027-03-01 is a target, not a hard deadline (2026-12-29, round 8; delegated by the maintainer to the coordinator) | Status. Scope is not cut and review is not skipped to meet it. No scope change here. |
| Desktop with no key opens normally, and catalog screens link to the settings pane (2026-12-29, round 8; delegated by the maintainer to the coordinator) | Sections 2 and 3, [Appendix B](#appendix-b-states-and-refresh). With no key, price and value surfaces show stored prices if there are any, and otherwise design 0005's "Connect Scrydex" state. |

**Review items, by number in the review**

| # | Review item | Resolution |
|---|---|---|
| 1 | Rounding contradicts the platform formatters | Formatting never rounds. A price becomes minor units once, in common code, with a stated rule and tests; the formatter prints exactly the currency's decimals (section 6). The tile rounding rule is gone with tile prices. |
| 2 | Currency decimals do not fit pure functions in `:core` | A small table in `:core` (section 6). How a `Double` becomes minor units is specified. |
| 3 | Value states contradict the loading rule and have a hole | One rule: show the valuation for whatever is stored; a skeleton only when nothing is stored. The state type carries the valuation and the refresh state separately ([Appendix B](#appendix-b-states-and-refresh)). |
| 4 | Three hidden tasks | No automatic reload on reconnect, so no connectivity monitor. The cross-database value flow is named as part of #438. Price age comes from the decoded variant, with no join (section 4). |
| 5 | The parity claim is wrong | Replaced by an explicit list of losses. |
| 6 to 8 | Collection value performance, flagged graded copies, the headline rule duplicated in the backend sort | Out of scope now. Recorded in [Appendix D](#appendix-d-review-findings-on-the-deferred-parts) so the Phase 5 design starts from them. |
| 9 | Direct-mode refresh conflicts with the settings draft | Settled by the maintainer: nothing stored is refreshed automatically in direct mode. Both documents say so. |

Responses to the "should consider" items are in [Appendix F](#appendix-f-responses-to-should-consider-items).

## Context

**What the app shows today.** Prices come from pokemontcg.io in two marketplace-shaped blocks, and the UI mirrors them:

- **Card detail** has `TcgPlayerPriceCard` and `CardMarketPriceCard`, each with a "Last updated" line and a Buy button. One lists up to five fixed variants in dollars; the other a trend price and three averages in euros.
- **Deck builder and booster pack builder** show `DeckPrices` and `PackPrices`: a dollar total and a euro total, each with a "Purchase @" button. The presenters compute them from the lowest TCGPlayer market price across a card's variants and from the Cardmarket average sell price. A card with no price silently counts as zero.
- **Collection.** `CollectionCard` and the collection editor offer the variants that have a TCGPlayer price. No value is shown.
- **Grid tiles, search and the expansion screens** show no prices.
- **Formatting** is one `CurrencyFormatter` per platform. On Android API 30 and later it uses compact notation with two significant digits, so $915.43 prints as about "$920"; below API 30 it prints no currency symbol. iOS and desktop print in full.

**What changes underneath** (designs 0001 and 0002):

| Fact | Source |
|---|---|
| Prices attach to a variant, whose name is an open string | 0001 section 4 |
| Raw prices are a row per condition (NM, LP, MP, HP, DM) with `market` and `low`. Any number can be missing. Rows may be flagged signed, error or perfect | 0002 "Wire types" |
| Currency is per price: USD for English cards, JPY and USD for Japanese ones *(amendment 5, A1)*. Nothing is converted | 0001 section 3 |
| One fetch time per variant, `pricesFetchedAt`. Past 48 hours a price is shown with its date. On Starter, long-tail prices may be about 8 days old | 0002 freshness table, roadmap |
| Graded prices and trends are absent on the current plan, Starter *(amendment 5, A4)* | 0002 "Wire types" |
| No marketplace names or links are read, although Scrydex sends them *(amendment 5, A3)*. No price history served in the first release | roadmap, 0002 |
| Deck and collection value are computed in the repository, as a map of currency to amount with a count of cards that have no price | 0001 section 6 |

Nothing in the current price UI survives that change. #440 deletes the old price types in the same change that moves the app to Scrydex, so a replacement has to exist before it.

## Goals and non-goals

**Goals**

1. A price section on card detail for raw prices, with their age and every unhappy state.
2. A value summary for the deck builder and the booster pack builder.
3. Collection controls that no longer depend on which prices exist.
4. Never show a number that is wrong by construction: no currencies added together, no missing price counted as zero, no price without its date.
5. Work without colour, with a screen reader and at large text sizes.
6. Name every piece of work this needs, including the ones outside the price UI.

**Non-goals**

- Everything under [Deferred](#deferred-to-the-phase-5-pricing-design).
- Currency conversion, and a display-currency setting.
- A Settings entry for any of this. The valuation condition is not a setting: design 0001 values at near mint.
- What a tier may see (design 0003).
- Changes to wire types, backend routes or the catalog schema. This revision needs none.

## Proposal

### Summary

| Topic | Recommendation |
|---|---|
| Card detail | One `PriceCard` replaces both marketplace cards: price date, variant selector, the selected variant's near-mint market price, raw prices by condition |
| Deck and pack value | `ValueSummary`: one subtotal per currency from each card's cheapest near-mint market price, with counts of unpriced and stale cards |
| Collection | Variants come from the card's own list; quick add and remove; no values |
| Formatting | One `formatMoney` over integer minor units, printing in full on every platform |
| Desktop direct mode | Stored prices are never refreshed automatically; the user asks, and sees the cost first |
| Code | Rules as pure functions in `:core`; composables and formatting in a new shared `:ui:pricing` module |

### 1. Where prices appear at the switch-over

| Place | Shows |
|---|---|
| Card detail | `PriceCard` (section 2) |
| Deck builder sheet | `ValueSummary` titled "Deck value" (section 4) |
| Booster pack builder sheet | `ValueSummary` titled "Pack value" |
| Collection card on card detail, collection editor | Variants and counts, no prices (section 5) |

Tiles, list rows, search, the expansion screens, the deck list and the booster pack list show no prices, as today.

### 2. Card detail: the price card

![Card detail on a phone](assets/0004/card-detail-phone.svg)

One outlined card titled "Prices" replaces `TcgPlayerPriceCard` and `CardMarketPriceCard`, where they sit today, below the collection card. From top to bottom:

1. **Price date.** "Checked 21 Dec", from the selected variant's `pricesFetchedAt`. It is always an absolute date in the device's locale and time zone, never "3 days ago", so a wrong device clock can mis-style the label but cannot show a wrong date. Up to 48 hours old it is quiet text. Past 48 hours it becomes an outlined chip with a clock icon. "Checked" is the honest word: design 0002 says the time is when the backend fetched the price, not when Scrydex set it.
2. **Variant selector.** A horizontally scrolling row of single-select chips, in the order the card's variants arrive. Hidden when the card has one variant. The first variant that has a near-mint market price starts selected; if none has, the first variant. A known variant name gets a bundled label; an unknown one is split at capitals and title-cased (`reverseHolofoil` becomes "Reverse Holofoil").
3. **Near-mint price.** The selected variant's near-mint market price in large type, labelled "Near Mint · Market price". If it has one in two currencies, the large one is in the currency that the card counts in ([Q1](0001-multi-game-card-model.md#amendment-7-q1)), and the other is in the table *(amendment 5, A1)*. If that row or its `market` is missing, a dash.
4. **Raw table.** One row per condition that has data, in the fixed order NM, LP, MP, HP, DM, with full condition names and Market and Low columns. A missing number is "—". A condition with prices in two currencies has two rows with the same name, the currency of item 3 first; each amount shows its currency *(amendment 5, A1)*. Rows flagged signed, error or perfect are not shown at the switch-over; what they mean in practice is *unverified*, and none of 4,813 rows had a flag.

There is no Buy button, no marketplace name, no trend and no graded section. Selecting a variant does not change the card image at the switch-over.

**States.**

![Price card states](assets/0004/price-card-states.svg)

| State | When | Shows |
|---|---|---|
| Loaded | Raw prices are stored for at least one variant | Panels A or B, at once from the catalog, with no spinner over stored prices |
| Loading | Nothing stored for this card and a fetch is running | Panel C, a skeleton the height of a typical loaded card |
| No price data | Prices were fetched and every variant's list is empty | Panel D |
| Variant has none | Other variants have prices, the selected one does not | Panel E |
| Unavailable | Nothing stored, and the fetch failed | Panel F, with Retry |
| No key (desktop direct mode) | Nothing stored, and no Scrydex key is entered | Design 0005's "Connect Scrydex" state in place of the card (section 3) |

- **A failed refresh over stored prices is silent.** The stored prices stay, and the date already says how old they are.
- **Retry, not auto-reload.** The app has no connectivity monitor and this design does not add one. Retry is offered whenever a fetch failed; opening the card again also tries again, unless the card was [reported missing](#cards-reported-missing) *(amendment 4, A1)* or, in direct mode, the failed request was charged (design 0002, "Direct mode") *(amendment 5, A5)*.
- **When the catalog row is absent** (the catalog was wiped, or the card was only ever seen in a deck), card detail renders from the card snapshot, which has no prices (0001 section 5.2). The price card then loads or shows Unavailable; the rest of the screen works.

### 3. Refreshing prices

**Backend mode (Android and iOS).** A refresh costs no Scrydex credits (design 0002), so it is automatic: when a card or a deck is opened and its stored prices are past design 0002's freshness window, the app refetches behind the stored values, and not before the `nextPriceRefreshNotBefore` stored with them *(amendment 2, A1)*. A deck's cards that were reported missing are left out ([below](#cards-reported-missing)). There is no refresh button; the backend cannot return anything newer than it has.

**Desktop direct mode.** Every request spends the user's own Scrydex credits, so, by maintainer decision:

- **Loading something that is not stored yet happens automatically** and costs what design 0002's direct-mode table says. Opening a card that was never loaded is one credit.
- **Nothing already stored is refreshed automatically,** however old. That is design 0005's rule for every kind of stored catalog data. A stale price shows its date and a "Refresh prices" button that states the cost (panel G). A deck has no button when the only cards it could refresh were reported missing ([below](#cards-reported-missing)).
- **A local daily credit limit applies** (owned by design 0005). When it is reached the refresh buttons are disabled and say why (panel H); a fetch of something not stored fails with a "daily limit reached" error that links to Settings, if Settings lists the Scrydex page *(amendment 4, A12)*.
- **With no key entered** nothing is fetched and no refresh is offered. Stored prices are shown with their date and no refresh button. Where nothing is stored, the price card and the value summary are replaced by the shared "Connect Scrydex" state, which links to the settings pane if Settings lists it *(amendment 4, A12)*. Design 0005 (sections 4 and 8, Appendix E) defines that state, its wording and its composable; this document only uses it.

In direct mode design 0002's 24-hour window therefore means "old enough to offer a refresh", not "refresh now". That is an amendment to design 0002, listed below.

<a id="cards-reported-missing"></a>**Cards reported missing** *(amendment 3, A1)*. This applies to the deck and booster pack builders, in both modes. The last point is about card detail.

- **Which cards.** A card is *reported missing* when the last successful response about it listed it in `missing` (design 0002, the card and price batch routes). A failed request changes nothing.
- **What changes.** The card does not start an automatic refresh, adds nothing to the credits on the button, and is not sent when the deck's other prices are refreshed or retried.
- **Until when.** Until a later response returns the card, whichever screen asked for it and including an expansion price refresh, or until the app restarts. The list is kept in memory, so after a restart the card is asked for once more: by itself in backend mode, and in direct mode only when the user presses the button.
- **A stored card that has since gone from the catalog** is treated the same. Its stored prices stay, count in the total and show their age.
- **Card detail** asks for such a card once per run of the app, unless another screen already had it reported missing, and after that only on Retry *(amendment 4, A1)*. Its price card says "This card was not found on Scrydex." A Retry is one request, also if the user leaves and comes back *(amendment 4, A15)*. Built in [#637](https://github.com/r0adkll/DeckBox/pull/637).

### 4. Deck and booster pack value

![Value summary states](assets/0004/value-summary.svg)

`ValueSummary` replaces `DeckPrices` and `PackPrices` in the two builder sheets. The "Purchase @" buttons go.

**Rules.**

1. **Each card counts at its cheapest near-mint price, times its count.** A card's cheapest price is the lowest near-mint raw `market` value among its variants, ignoring flagged rows and rows without a market value. This is what the deck total means today (the lowest market price across variants), and it answers the question a deck builder asks: what does this deck cost to build. It does not depend on the order of variants. Only prices in one currency are compared, and a card adds to one subtotal: JPY for a Japanese card, USD for an English one, and the other if it has no near-mint price there ([Q1](0001-multi-game-card-model.md#amendment-7-q1)) *(amendment 5, A2)*.
2. **One subtotal per currency. Subtotals are never added together** and nothing is converted. Order is fixed: USD, then JPY, then any other code alphabetically, so the numbers do not swap places while editing.
3. **A card with no near-mint market price is unpriced.** It adds nothing, and the summary says how many cards are unpriced. A missing price is never zero.
4. **"At least" precedes a subtotal** whenever any card is unpriced, not loaded or reported missing, so a partial sum is not read as the total.
5. **Age.** If any price in the total is older than 48 hours, the summary says how many and gives the oldest date: "41 prices older than 2 days · oldest 21 Dec". On Starter most totals will carry this line; the count says what the total is made of.
6. **"Cards" counts copies.** A 60-card deck has 60 cards, in strings and in types.
7. **All boards count.** Per-board subtotals wait for a game that has more than one board.
8. **The label is "Cheapest near-mint market prices"**, so the number is not read as a purchase quote.
9. **Money is added in minor units** (cents, whole yen): each price is converted once (section 6) and multiplied by the count as an integer, so totals do not drift.
10. **A card reported missing that has no stored prices has its own line** *(amendment 3, A2)*: "2 of 60 cards were not found on Scrydex.", or "1 of 60 cards was not found on Scrydex." It adds nothing to the total, and is counted neither as unpriced nor as not loaded.

**Where it is computed.** The repository computes the value (0001 section 6); presenters stop computing totals. The deck's card keys come from the user database and the prices from the catalog database, which cannot be joined in SQL, so the value is a flow that combines the two in Kotlin and decodes each card's variants. For a deck that is at most a few dozen distinct cards. The price's age comes from the same decoded variant's fetch time, so nothing is joined and no column is added. This work is part of #438 (user-data repositories, validation, value) and uses #437's `refresh(keys, withPrices)`; it is not hidden inside the UI tasks.

**States** follow one rule: stored prices render at once, and a skeleton appears only when nothing is stored and at least one card can still be fetched *(amendment 3, A3)*. The table is in [Appendix B](#appendix-b-states-and-refresh).

### 5. Collection card and editor

- **Which variants are offered** is now the card's variant list, not "variants that have a price". A card with no price data can still be collected.
- **Quick add and remove per variant,** as today: one tap adds a copy with no condition and no grade.
- **No values** are shown at the switch-over, and there is no condition or grade editing. Design 0001's entry model allows both later without a migration.
- **An entry whose variant Scrydex no longer lists** stays visible as an unrecognised variant (0001 section 5.3).
- Collection events carry a variant name, not the `Card.Variant` enum, which is deleted.

### 6. Money: conversion and formatting

**Amounts are integers.** `Money(minorUnits: Long, currency: String)` in `:core`. A price arrives as a `Double` and is converted once.

- **Decimals per currency** come from a small table in `:core`: USD 2, JPY 0, EUR 2; any other code 2. Common code has no currency API, and a table this size does not need one.
- **Conversion rule.** `toMinorUnits(value, decimals)` scales the value by 10 to the power of `decimals` and rounds half up, with a relative tolerance of one part in 10¹² so that a value such as 1.005, whose nearest `Double` is slightly below it, rounds to 101 and not 100. Tests pin 0.285, 1.005, 0.005, 1234.5 and a round trip of every cent value from 0 to 1,000,000.
- **Formatting never rounds.** `formatMoney(money)` prints exactly the currency's number of decimals from the integer amount (`BigDecimal` on Android and desktop, `NSDecimalNumber` on iOS), with the minimum and maximum fraction digits both set and the rounding mode set explicitly to half-even on all three platforms, which then has nothing to do. No value passes through a `Double` on the way to the screen.
- **The device's formatting locale decides** grouping, the decimal mark, where the symbol goes and how it is disambiguated: a US user sees "$915.43", a Canadian user "US$915.43". This follows the device locale even though the app's strings are English. `formatMoney` reads the platform's default locale and takes an optional language tag for tests; it does not depend on Compose.
- **Full precision everywhere.** No compact notation.
- **An unknown currency code** is shown as the number followed by the code. Scrydex says EUR is planned.

One `expect`/`actual` `formatMoney` in `:ui:pricing` replaces the per-platform `CurrencyFormatter`. Example output is in [Appendix C](#appendix-c-formatting).

### 7. Accessibility

- **Colour is never the only signal.** Stale is a clock icon and a chip outline. Unpriced is a dash and a sentence.
- **A table row is one semantics node.** The screen reader reads the condition and the formatted amounts as the platform reads money ("$915.43"); the design writes no hand-built spoken forms for amounts. Only three things get custom descriptions: a dash ("no price"), the stale chip ("Prices checked 21 December, more than two days ago") and a variant chip's position ("Holofoil, selected, 1 of 3").
- **Subtotals in different currencies are separate nodes,** each read with its own amount, never as one sum.
- **Large text.** Above a font scale of about 1.3 a table row stacks: the condition on one line, the labelled values beneath. The variant row keeps scrolling horizontally; the summary's subtotals move below the title.
- **Contrast.** Text and icons meet 4.5:1 against the card surface in every theme.
- **Structure.** "Prices" and "Deck value" are headings. Skeletons are announced once as "Loading prices". On desktop every chip and button is reachable by keyboard with a visible focus ring.

### 8. Loading and errors, in line with the data layer

- **The catalog database is the source of truth** (0001). Every price surface renders stored prices at once and refreshes behind them, where the mode allows (section 3).
- **Stale is not a load state.** It is a property of loaded data, carried as the fetch time.
- **Three kinds of "no price" stay distinct**, as on the wire in 0002: *not loaded* (the list is absent), *none* (the list is empty) and *no market value* (the row exists, the number is missing).
- **Price age comes from `pricesFetchedAt`**, never from when the app fetched. The device clock only decides whether 48 hours have passed.
- **The app does not poll.**

### 9. Modules

Rules are pure functions in `:core`. The composables and `formatMoney` live in a new shared `:ui:pricing` module, because three feature UI modules need them and pricing brings its own strings. Repositories gain `observeValue` and `refreshPrices`; presenters stop computing totals. No new Circuit screen is needed. The module table and signatures are in [Appendix A](#appendix-a-modules-types-and-signatures).

### What a user loses at the switch-over

The roadmap's Phase 3 is parity minus buy links and "evolves into". Moving to Scrydex's price data loses more than that, and the maintainer has accepted each of these:

| Today | After the switch-over |
|---|---|
| Buy button on card detail, "Purchase @" buttons on decks and packs | Removed (decided earlier) |
| Cardmarket block on card detail: trend price and 1, 7 and 30-day averages, in EUR | Removed. Scrydex has no EUR prices yet (decided in round 7) |
| EUR total on decks and booster packs | Removed, for the same reason |
| Marketplace names ("TCGPlayer", "Cardmarket") and a per-marketplace "Last updated" | One price date per variant, no source named |
| Up to five fixed variants listed at once | A variant selector, one variant at a time |
| A missing price silently counted as zero in totals | Counted as unpriced and reported. Totals for decks with unpriced cards will read lower than a naive comparison suggests, and say so |

What does not change: the deck total still means the cheapest variant of each card.

What is gained: prices by condition, an explicit age on every price, yen prices for Japanese cards, and full-precision amounts on Android.

### Deferred to the Phase 5 pricing design

None of these is built at the switch-over. The roadmap's Phase 5 already asks for a design for graded prices; that design takes all of this.

| Deferred | Note for that design |
|---|---|
| Prices on grid tiles and list rows | Decided already for when they arrive: a stale price gets a clock icon on the tile, and the date is on card detail. That narrows design 0002's "shown with its date" and is recorded as an amendment there. |
| Sort by price | Needs the headline rule and the backend sort to agree (Appendix D) |
| Whole-collection and per-expansion value | Needs a performance design (Appendix D) |
| Graded prices, and a graded section on card detail | Depends on what the plan returns (Appendix E) |
| Trends | The same |
| Condition and grade on collection entries (the refine sheet) | The entry model exists in design 0001 |
| Two-pane card detail at expanded width | Layout only |
| Variant selection switching the card image | Touches the pager and image stack |
| Price history, listings, alerts, population reports | Roadmap Phase 5 |

The price card is built as separate children (date, selector, headline, table), so a trend line, a graded section or a chart is a new child and not a rewrite.

### Amendments required to accepted designs

Made in the separate amendment PR (#471), accepted by the maintainer on 2026-12-29. Nothing in this document depends on a change to a schema, a wire type or a route.

| Design | Amendment |
|---|---|
| 0001 section 6 | State that deck and booster pack value use each card's cheapest near-mint market price (this document), while `headline_price` stays as defined for grids and sorting. |
| 0002 "Direct mode", freshness table | In direct mode a stored price past the window is offered for refresh and never refreshed automatically; a local daily credit limit applies (design 0005). |
| 0002 freshness, "Age label" | On card detail a price always carries its date, as a chip after 48 hours. When list tiles gain prices, a stale one carries a clock icon and the date is on card detail (maintainer decision, round 7). |

## Alternatives considered

**A. The first priced variant for deck totals** (the first draft's recommendation). It would make totals agree with the stored headline price and a future price sort. Not chosen, by maintainer decision: it changes what the total means today, and it depends on the order Scrydex returns variants in, which is undocumented. If a first-edition variant came first, deck values would be inflated.

**B. Keep two cards on card detail.** Close to today's layout, but there is now one price source, and two cards would repeat the date and the selector.

**C. Every variant listed at once, with no selector.** What `TcgPlayerPriceCard` does. With five conditions per variant and open-ended variant lists this is a very long card on a phone.

**D. Automatic refresh in direct mode, capped at once a day** (the first draft). Not chosen, by maintainer decision: the user's credits are spent without an action of theirs.

**E. Automatic reload when the connection returns.** Needs a connectivity monitor on three platforms for a convenience Retry already covers.

**F. Converting everything to one currency.** Needs exchange rates the project does not have, and a converted total would hide which market a price came from.

**G. Composables in `:common:compose`.** Argued in Appendix A.

## Open questions

**For the maintainer:** none. Round 7 answered the questions this document had, and round 8 added none.

**Settled by testing**

- Everything in [Appendix E](#appendix-e-to-verify-with-a-live-key).
- Exact formatter output per platform and locale, pinned by tests.
- The font scale at which table rows stack, tuned on a small phone.

## Rollout

Nothing here starts before approval. No source changes come with this document. The items, their sizes and their dependencies across all three UI designs are in [`switch-over-scope.md`](switch-over-scope.md); the order for this document's part is:

| Step | Work | Depends on | Merges |
|---|---|---|---|
| 1 | `:core` pricing functions, with tests | The new domain types (#432) | Ahead of #440, unused |
| 2 | `:ui:pricing`: `formatMoney`, `PriceCard`, `ValueSummary`, with render and semantics tests | Step 1; Compose resources (#404) | Ahead of #440, unused |
| 3 | `observeValue` and `refreshPrices` on the deck and booster pack repositories | #437, as part of #438 | Ahead of #440, unused |
| 4 | Wire card detail, both builders and the collection card; delete the old composables, `CurrencyFormatter` and the buy buttons | Steps 1 to 3; design 0005's "Connect Scrydex" state | Inside #440 |

**Tests.**

- **`:core`:** `toMinorUnits`; `cheapestPrice` with several variants, flagged rows, a missing market value and no prices; totals with two currencies, unpriced cards, not-loaded cards and stale prices.
- **`formatMoney`:** fixed expectations for several locales, both currencies and an unknown code, on each platform.
- **Repositories:** the value flow with fakes for both databases, including a deck whose catalog rows are absent.
- **Presenters:** circuit-test with fakes for every state in section 2 and Appendix B, in backend and direct mode.
- **Renders:** `*RenderTest` images of `PriceCard` and `ValueSummary` in every state, light and dark, at font scales 1.0 and 2.0.
- **Semantics:** a table row is one node; the three custom descriptions.

**Backing out.** Steps 1 to 3 are unused modules and are reverted by reverting their PRs. Step 4 cannot be backed out apart from #440, because the old price types no longer exist after it. A wrong rule in section 4 or 6 is a change to pure functions.

---

## Appendix A: Modules, types and signatures


Module names follow the target standard in `CLAUDE.md`.

| Module | Added | Changed or removed |
|---|---|---|
| `:core` (`app.deckbox.core.pricing`) | `Money`, `CardPrice`, `Valuation`, the currency-decimals table, `toMinorUnits`, `Card.cheapestPrice()`, `CardVariant.nearMintPrice()`, `isStale` | `core/extensions/TcgPlayerPrices.kt` and `CurrencyType` are deleted with the old model |
| `:ui:pricing` (new) | `PriceCard`, `VariantSelector`, `RawPriceTable`, `PriceDateLabel`, `ValueSummary`, `formatMoney`, condition and variant labels, their strings | Replaces `CurrencyFormatter` in `:common:compose` |
| `:features:cards:ui` | `CardDetailUiState.prices` and events `SelectVariant`, `RetryPrices`, `RefreshPrices` | `TcgPlayerPriceCard`, `CardMarketPriceCard`, `PricingHeader`, `PriceUnit` deleted. `CollectionCard` lists the card's variants. The buy use of `OpenUrl` goes |
| `:features:decks:api`, `:impl`, `:ui` | `DeckRepository.observeValue`, `refreshPrices`; `DeckBuilderUiState.value`; events `RetryValue`, `RefreshValue` | `DeckPrices`, `DeckPriceState`, `DeckPrice` deleted. The presenter no longer computes totals |
| `:features:boosterpacks:api`, `:impl`, `:ui` | The same on the booster pack repository and builder | `PackPrices`, `PackPriceState`, `PackPrice` deleted |
| `:features:collection:ui` | | `CardCollectionEditorUiState.variants` comes from the card |

- **Which variant is selected is presenter state,** saved with the screen.
- **Why a new `:ui:pricing` module.** Three feature UI modules need the same composables and formatter. `:common:compose` could hold them, but pricing brings its own strings and rules, and the target layout has `:ui:*` for shared UI.
- **No new Circuit screen.** The refine sheet that needed one is deferred.

**Signatures.** Sketches. Names are settled in implementation review.

```kotlin
// :core, app.deckbox.core.pricing

data class Money(val minorUnits: Long, val currency: String)   // ISO 4217 code, as delivered

fun currencyDecimals(code: String): Int                        // USD 2, JPY 0, EUR 2, else 2
fun toMinorUnits(value: Double, decimals: Int): Long           // half up, with a relative tolerance

/** A near-mint raw market price and where it came from. */
data class CardPrice(val money: Money, val variant: String, val fetchedAt: Instant)

fun CardVariant.nearMintPrice(currency: String): CardPrice?    // unflagged NM row with a market value in it (amendment 5)
fun Card.cheapestPrice(): CardPrice?           // lowest nearMintPrice across variants; ties go to the earlier variant
fun isStale(fetchedAt: Instant, now: Instant): Boolean   // older than design 0002's 48-hour label threshold

data class Valuation(
  val subtotals: List<Subtotal>,   // one per currency: USD, JPY, then by code
  val pricedCards: Int,            // copies
  val unpricedCards: Int,          // copies whose prices were fetched and hold no near-mint market value
  val notLoadedCards: Int,         // copies whose prices have never been fetched, without missingCards
  val missingCards: Int,           // copies that would be not loaded, of a card reported missing (amendment 3)
  val stalePrices: Int,            // copies priced from a fetch older than 48 hours
  val oldestPriceAt: Instant?,
)
data class Subtotal(val money: Money, val cards: Int)
```

**How a card is counted** *(amendment 1, A1)*. `nearMintPrice()` reads `CardVariant.rawPrices` and takes `fetchedAt` from `CardVariant.pricesFetchedAt` (design 0001, section 4). Then, in this order:

1. *Priced:* `cheapestPrice()` returns a price.
2. *Not loaded*, or *missing* if the card was reported missing *(amendment 3, A2)*: it does not, and at least one variant has `rawPrices == null`. A card read from a snapshot, because its catalog row is absent, is in this group. So is a card with `Unreadable` attributes and no variants *(amendment 2, A2)*.
3. *Unpriced:* anything else, including a card with no variants.

A Japanese variant can have a near-mint row in two currencies *(amendment 5, A2)*. One function in `:core` owns the choice, and nothing else reads a near-mint row without it:

```kotlin
/**
 * The currency that a card with these prices counts in: one list per variant. JPY for `ja`, otherwise USD; the other one if
 * no variant has a near-mint market price in it. Null if none has one at all.
 */
fun valuationCurrency(language: String, prices: List<List<Price.Raw>>): String?
```

`nearMint(currency)` and `nearMintPrice(currency)` take its result.

| Caller | Uses it for |
|---|---|
| `Card.cheapestPrice()` | Deck and booster pack value |
| `CatalogCardMapper.toCatalogCard`, `SqlDelightCatalogDao.updateHeadlinePrice` | The headline price |
| `CardPriceStates` | Which variant starts selected, and the large price |
| `RawPriceTable`, through the state it gets | That currency's row first |
| The server's price sort (#449) | The same rule in SQL |

```kotlin
// :features:decks:api (the booster pack repository gains the same functions)
interface DeckRepository {
  fun observeValue(deckId: String): Flow<Valuation>
  fun observePriceRefresh(deckId: String): Flow<PriceRefresh>   // None | Automatic | OnRequest(credits); as merged in PR #593
  suspend fun refreshPrices(deckId: String): Result<Unit>
}
```

```kotlin
// :ui:pricing
@Composable fun PriceCard(state: PriceCardState, onSelectVariant: (String) -> Unit, onRetry: () -> Unit, onRefresh: () -> Unit, modifier: Modifier = Modifier)
@Composable fun ValueSummary(title: String, state: ValueState, onRetry: () -> Unit, onRefresh: () -> Unit, modifier: Modifier = Modifier)

expect fun formatMoney(money: Money, languageTag: String? = null): String   // null: the device's formatting locale

@Immutable data class PriceCardState(
  val variants: ImmutableList<VariantOption>,   // name, label, hasPrices
  val selectedVariant: String,
  val prices: LoadState<out VariantPrices>,     // for the selected variant
  val refresh: RefreshOffer,                    // None | Offered(credits) | LimitReached | NoKey; direct mode only
)
@Immutable data class VariantPrices(
  val checkedAt: Instant,
  val stale: Boolean,
  val nearMint: Money?,
  val rows: ImmutableList<RawRow>,              // condition, market, low; one per condition and currency (amendment 5)
)

@Immutable data class ValueState(
  val valuation: Valuation?,                    // null: nothing stored yet
  val refresh: RefreshState,                    // Idle | Running | Failed
  val offer: RefreshOffer,                      // direct mode only
)
```

```kotlin
// :features:cards:ui, added to CardDetailUiEvent
data class SelectVariant(val name: String) : CardDetailUiEvent
data object RetryPrices : CardDetailUiEvent
data object RefreshPrices : CardDetailUiEvent                                  // direct mode
data class IncrementCollectionCount(val variant: String) : CardDetailUiEvent   // was Card.Variant
data class DecrementCollectionCount(val variant: String) : CardDetailUiEvent
```

## Appendix B: States and refresh

**What `ValueSummary` shows.** `valuation` is whatever the stored prices give; `refresh` is the state of the last refresh. "Not loaded" leaves out cards reported missing, which only add their own line to a row *(amendment 3)*.

| Stored prices | Refresh | Shows | Panel |
|---|---|---|---|
| All cards loaded | Any | The valuation, and "Loading prices…" in the button's place while a refresh that the user asked for runs *(amendment 4, A2)* | A, B, C |
| No card left to load, some reported missing | Any | The valuation, "N of M cards were not found on Scrydex.". A refresh button only if other cards' prices are stale (direct mode) | A, B, C with that line |
| Nothing stored, every card reported missing | Any | A dash for the amount and "N of N cards were not found on Scrydex.". No skeleton, "At least", refresh button or Retry | None |
| Some cards not loaded | Running | The valuation for what is stored, "Prices not loaded for N cards", "Loading prices…" | D |
| Some cards not loaded | Idle | The valuation for what is stored, "Prices not loaded for N cards"; in direct mode the refresh button | H |
| Some cards not loaded | Failed | The same, with Retry | G |
| Nothing stored, some cards not loaded | Running | Skeleton | E |
| Nothing stored, some cards not loaded | Failed | "Prices could not be loaded", with Retry | F |
| Nothing stored, some cards not loaded | Idle | Backend mode: a refresh starts at once, so this is transient. Direct mode: "Prices not loaded", with the refresh button. At the daily limit, design 0005's "Today's credit limit is reached." notice in place of the summary *(amendment 4, A3)* | H |
| Some or all cards loaded, no key (direct mode) | Idle | The valuation for what is stored, with "Prices not loaded for N cards" where that applies, and no refresh button | A, B, C, or H without the button |
| Nothing stored, no key (direct mode) | Idle | Design 0005's "Connect Scrydex" state in place of the summary | Design 0005, figure 3, panel D |

A deck with 59 of 60 prices stored shows its value while the last one loads. "Idle with cards not loaded" is the normal state in direct mode and in the backend's stored-only mode.

**No key.** `RefreshOffer.NoKey` applies in direct mode whenever `ScrydexCredentialStore` (design 0005) reports no key, or a [stored key that cannot be read](0005-settings.md#stored-key-unreadable) *(erratum E1)*, and takes precedence over `Offered` and `LimitReached`. It also takes precedence over a deck of only missing cards, which then shows the "Connect Scrydex" state. When a key is saved, the surface returns to the states above without a restart.

**What triggers a fetch.** In direct mode this needs a key; with none, nothing is sent.

| Surface | Backend mode | Desktop direct mode |
|---|---|---|
| Card detail, card not stored | Automatic. Once per run of the app if it was reported missing *(amendment 4, A1)* | The same. 1 credit. Not for a card reached by swiping (design 0006, amendment 4, A34; built in [#637](https://github.com/r0adkll/DeckBox/pull/637)) |
| Card detail, stored prices past the window | Automatic, behind the stored prices | **Never automatic.** "Refresh prices · 1 credit" |
| Deck or booster pack builder, cards not loaded or past the window | Automatic on open: one `refresh(keys, withPrices)` call (0001 section 8) | **Never automatic.** "Refresh prices · about N credits", where N is one per 100 cards if id batching works *(unverified)*. If it does not, the button gives the cost of the fallback before anything is spent |
| Everything else | Never; nothing else shows prices | The same |

- In the builder row, cards reported missing are left out in both modes: if no other card needs its prices, nothing is sent and no button is shown ([section 3](#cards-reported-missing)) *(amendment 3, A1)*.
- In backend mode none of these cost Scrydex credits, and the app does not refetch stored prices before the `nextPriceRefreshNotBefore` stored with them *(amendment 2, A1)*.
- In direct mode opening an expansion for the first time loads its card pages with their prices, as design 0002's table says, and that fills the price card for its cards. A stored expansion is not refetched on its own either: the expansion screen offers a refresh with its cost (design 0005, section 4).
- The credit figures on the buttons come from the same constants as design 0005's cost table, and both are replaced with measured figures after the spike (#425).

## Appendix C: Formatting

Typical output of the platform formatters. The exact strings differ slightly between Android, iOS and the JVM and are pinned by tests; they are not requirements.

| Device locale | USD 915.43 | JPY 12800 |
|---|---|---|
| en-US | $915.43 | ¥12,800 |
| en-CA | US$915.43 | JP¥12,800 |
| de-DE | 915,43 $ | 12.800 ¥ |
| ja-JP | $915.43 | ￥12,800 |

- **Width.** A `ja-JP` device prints a full-width yen sign and some locales print "JP¥"; the summary's subtotals wrap below each other when two do not fit on a line.
- **Dates:** the locale's medium date without the year when the date is in the current year ("21 Dec", "Dec 21"), with the year otherwise.
- **Missing value:** an em dash, in the muted text colour.
- **Variant labels:** a short bundled table of known names per game. An unknown name is split at capitals and title-cased. The set of names per game is *unverified*, so the table starts small.
- **Condition labels:** Near Mint, Lightly Played, Moderately Played, Heavily Played, Damaged. An unknown condition code is shown as delivered.

## Appendix D: Review findings on the deferred parts

Recorded so the Phase 5 pricing design starts from them. None applies to the switch-over.

| Finding | What the later design must settle |
|---|---|
| **Collection value has no performance design.** Entries are per variant, so a stored headline price does not help: valuing a collection means decoding price JSON for up to 10,000 cards across two databases, re-run whenever the catalog's variant table changes. | Where it runs, key batching against SQLite's bind-variable limit, a cached valuation invalidated by collection edits and price writes, a budget with a test at 10,000 entries; or a denormalised near-mint value per variant row. |
| **Flagged graded rows and collection entries do not line up.** Scrydex marks, for example, a CGC Pristine 10 only by `is_perfect`. Design 0001's entry identity has no flags, so such a copy cannot be recorded and would be valued as the ordinary grade. | A known limit shown to the user, or an amendment to 0001's entry identity. |
| **The headline rule is duplicated in the backend sort.** Any refinement (skip flagged rows, market only) must change design 0002's price sort too, or a price-sorted list is visibly out of order. | Amend 0001 and 0002 together, or keep the rule as accepted. |
| **Variant order is undocumented.** If a first-edition variant comes first for vintage cards, the headline and a price sort are inflated. | Make the variant-order check (Appendix E, item 1) a gate for tile prices and sorting, with a fallback such as a per-game preference list of ordinary variant names. |
| **`headline_variant` and `headline_fetched_at` columns** were requested by the first draft. | Whether tiles need them; every price write path must then update the `cards` row. |
| **Graded rows can be older than `pricesFetchedAt`** *(amendment 1, A2)*. List routes refresh raw rows and that time, and leave stored graded rows alone. | A second fetch time for graded rows, before a graded price is shown with a date. |
| **Stale price on tiles.** | Decided: clock icon on the tile, date on card detail. |
| **Decrementing and editing refined entries** was unspecified: which entry a minus removes from, and how a refined entry is changed back. | Specify with the refine sheet. |
| **Price history gaps.** Design 0002 writes a snapshot only when a price changed, so "unchanged" and "not fetched" look the same. | Whether the backend keeps fetch dates, before a chart is designed. |
| **A total made mostly of stale or unpriced cards.** | Partly addressed here ("at least", the stale count). Revisit for collection value. |

## Appendix E: To verify with a live key

These extend the lists in designs 0001 and 0002. None blocks approval; items 1 to 4 are checked in the spike (#425) and can change strings or tests, not structure.

*(Amendment 5, A4.)* Measured on 2027-01-02:

| # | Answer |
|---|---|
| 1 | No documented order, but the same one in every answer. Mostly the ordinary variant first; `base1-4` starts with its rarest |
| 2 | Still open: no flagged row in 4,813 |
| 3 | No row lacked `market`; 99 of 3,254 Pokémon rows lacked `low` |
| 4 | No, see A1 |
| 5 | 1 credit for up to 100 different cards, of any expansion and language |
| 6 | No graded rows, trends or price sort on Starter |

1. The order of `variants[]`. It decides only which variant starts selected on card detail, since totals use the cheapest.
2. What `is_perfect`, `is_signed` and `is_error` mark in practice on raw rows, and how often flagged rows occur.
3. Whether a near-mint row can have a `low` and no `market`, and how common that is.
4. Whether all of one card's raw rows share a currency.
5. The credit cost of refreshing one deck's prices in direct mode (0002 Appendix C).
6. For the Phase 5 design: whether Starter returns graded rows and trends, which grading companies and grades occur, and whether Scrydex can sort by price.

## Appendix F: Responses to "should consider" items

| Item | Response |
|---|---|
| Offline wording | Changed. "When the catalog row is absent" (section 2). |
| Honesty of "As of" | Changed. The label reads "Checked 21 Dec". |
| Staleness in totals | Changed. A count of stale prices with the oldest date, and "at least" on partial sums (section 4). |
| Subtotal order | Changed. Fixed order. |
| Copies or cards | Changed. "Cards", meaning copies, in strings and types. |
| Decrement and editing after refinement | Deferred with the refine sheet (Appendix D). |
| Spoken money | Changed. One node per row; the platform reads the amounts (section 7). |
| `formatMoney` details | Changed. Minor units in, platform default locale, a language tag for tests, no Compose dependency; the yen-sign width is noted (section 6, Appendix C). |
| Variant order risk | Removed for totals by the cheapest-variant decision. Kept for the deferred headline uses (Appendix D). |
| Variant image switching | Moved out of scope. |
| Over-reach | Changed. `PriceAge` is a function, `MoneyStyle` and the trend colour roles are gone, counts are reduced to the four the summary shows. |
| Wireframes | Redrawn for the reduced scope: three figures, with the partial and direct-mode states added and the offline-with-Retry contradiction removed. They still use a white background. |
| Android formatter below API 30 | Noted in Context. |
