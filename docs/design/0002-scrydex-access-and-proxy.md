# Design 0002: Scrydex access and backend

## Status

**Accepted (2026-12-29).** Revision 3. Tracking issue: #388. First written 2026-12-29; revised the same day after two independent reviews, four rounds of maintainer decisions and the maintainer's review comment on this PR.

Scrydex facts come from its docs, pricing page, FAQ and terms as read on 2026-12-29. They were first measured with a live key on 2027-01-02, and [amendment 7](#amendment-7) has what changed. Hosting prices were read from the providers' own pricing pages on the same day unless marked otherwise. Items marked *unverified* are listed in [Appendix C](#appendix-c-to-verify).

## Amendment 1 (2026-12-29): for the UI designs

**Accepted by the maintainer on 2026-12-29** (PR #471). Proposed in a separate PR after this design was accepted, as `docs/design/README.md` requires. It follows from the revisions of designs 0004 (pricing UI), 0005 (settings) and 0006 (multi-game UX) and from the maintainer's round 7 decisions. **No route and no wire type changes.**

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Wire types", where canonicalisation lives | A card with no English name is marked `canonicalIncomplete`. | Deck checks must not pass a card they cannot match across languages (design 0001 amendment 1, design 0006). |
| A2 | Freshness table and "Age label" | In direct mode the windows decide when a refresh is *offered*; nothing stored is refetched automatically. The age label is specified by surface. | Maintainer decision: direct mode never spends a credit automatically on stale data. |
| A3 | "Direct mode" | A local daily credit limit. Credentials are read per request, never logged, and kept for the run only where no usable credential store exists. The settings screen is specified in design 0005. | Maintainer decisions; design 0005. |
| A4 | "Client side" | `:data:network:api` gains `ScrydexCredentialStore`, `ScrydexCredentials` and `DirectModeUsage`. A new `:infra:secrets` holds the per-OS `SecretStore`. | One name and one owner for the key (design 0005, issue #431). |

**Erratum** (no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | "Rollout", first sentence | It said the switch-over happens before 2027-03-01. Design 0001 and the roadmap make that date a target. |

## Amendment 2 (2026-12-29): gaps found in implementation

**Accepted by the maintainer on 2026-12-29** (PR #510). It follows from design 0001's amendment 2, which answers gaps found while building the domain types (#432, PR #508). No route changes. The wire types are not built yet, so nothing deployed is affected.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Where canonicalisation lives" | An unknown value in a list is a null element. Rarity, attack costs and evolves from are canonical too. An unknown rarity or evolves from does not set `canonicalIncomplete`. | Design 0001 amendment 2, A3 and A4. The mapper lives here. |
| A2 | "Where canonicalisation lives" | The mapper lines translated texts up with printed ones by position, and drops a list whose length differs. | Design 0001 amendment 2, A2. |
| A3 | "Wire types", `ExpansionRefDto` | `code` and `nameEn` may be null on a card's expansion. The server fills them from its own expansion rows. | Scrydex documents neither there. |

**Errata** (no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Appendix F | `ExpansionRefDto` and `TrendsDto` were named without a definition. |
| E2 | "Prices on the wire" | "Absent" is now also stated for `pricesFetchedAt`: it is present whenever `rawPrices` is. |

## Amendment 3 (2026-12-29): price refresh time and missing shapes

**Accepted by the maintainer on 2026-12-29** (PR #513). It goes with design 0001's amendment 3. No route changes. The wire types are not built yet, so nothing deployed is affected.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Wire types", freshness table, Appendix F | `nextPriceRefreshNotBefore` moves from `ExpansionDto` to each variant, beside `pricesFetchedAt`. | On the expansion it is refreshed by the expansion list, which carries no prices. A later time could then arrive without the prices it follows, and hold the app back from prices the server already has. |

**Errata** (no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Appendix F, last paragraph | `canonicalIncomplete` appeared on `CardDto` and, through design 0001's Appendix A, inside the Pokémon attributes. Only `CardDto` has it: it also covers `nameEn`, which is a `CardDto` field. |
| E2 | Appendix F | The config, batch and price responses were described under "App-facing API" without a definition. |

## Amendment 4 (2026-12-30): search contract gaps

**Accepted by the maintainer on 2026-12-30** (PR #525). Building the contract module (#426, PR #519) found places where the query model and the search schema say less than design 0006 needs. The maintainer decided the four points on 2026-12-30 (round 11). No route changes. The contract module is merged without these additions, and nothing uses it yet, so nothing deployed is affected. A follow-up implementation task adds them, before the first server or app that uses the contract.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Search" (schema owner), Appendix F | `SearchField` gains optional `min` and `max`. Pokémon's four range fields have fixed values. | Maintainer decision (L1). Design 0006 takes a range control's bounds from the schema, which had none. |
| A2 | "Search", Appendix F | A `Contains(field, value)` clause and a `Contains` operator. In Pokémon, `evolvesFrom` allows it. | Maintainer decision (L2). Design 0006 gives a text field a contains-match, and no clause expressed one. |
| A3 | "Search", Appendix F | `CardQuery` gains `descending`. Null means the sort's own default: release newest first, name A to Z, number ascending, price highest first. | Maintainer decision (L3). The sorts had no direction. |
| A4 | "Search" (keeping bundles current), Appendix C | Pokémon's subtype and rarity lists are pokemontcg.io's for now. Issue #523 replaces them with values from Scrydex data. | Maintainer decision (L4). Scrydex publishes no list, and there is no key yet. |

**Further maintainer decisions** (2026-12-30, round 12). The four decisions above did not settle these points. Each is marked with its number where it applies.

| # | Point | Decision |
|---|---|---|
| P1 | The values of `min` and `max` for Pokémon | Those of today's sliders: HP 0 to 400, retreat cost 0 to 4, attack cost 0 to 6, attack damage 0 to 300. |
| P2 | What `descending` reverses | The sort's first key only. Cards of one expansion stay in ascending order, and cards with no value stay last. |
| P3 | A blank `Contains` value | The server answers `400`, and direct mode rejects it before any request. |
| P4 | A clause added after the first release | The server that knows it is deployed before the app that sends it. |

Design 0006's amendment 2 has one more, on a slider at the end of its track.

**Erratum** (no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Appendix F | `Clause`, `Sort` and `Operator` were named without a definition. The sketches use the wire names of PR #519. |

## Amendment 5 (2026-12-30): the user data export

**Accepted by the maintainer on 2026-12-30** (PR #533, round 13). It goes with design 0007. No route and no wire type changes.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Client side" | `:data:network:api` gains `NoDirectModeUsage`, and `DirectModeUsage` gains `reset()`. | "Delete my data" resets the daily limit in every build, and iOS and release Android builds do not link `:data:network:direct`. |
| A2 | "Scrydex's terms", "Open questions" | A tenth question to Scrydex. | The export file names the user's cards. The export is built without waiting for the answer. |

<a id="amendment-6"></a>
## Amendment 6 (2027-01-01): the time of a price in direct mode

**Accepted by the maintainer on 2027-01-01** (PR #628). It goes with amendment 4 of designs 0004, 0005 and 0006, which list what the switch-over built. No route and no wire type changes. Nothing here is built: the direct client (#431) does not exist yet.

| # | Where | Change | Why | Status |
|---|---|---|---|---|
| A1 | "Direct mode", `pricesFetchedAt` | "The time of the response" is the time in the server's `Date` header, not the device's clock. | The app replaces stored prices only with prices of the same age or newer (PR #620; design 0004, amendment 4, A13). If the device's clock was ahead and is then corrected, a refresh that the user paid for would be dropped. | Accepted 2027-01-01, not built. A requirement on #431, tracked in [#629](https://github.com/r0adkll/DeckBox/issues/629) |

"Direct mode" below also says when a credit is spent. That rule stands. Design 0005, amendment 4 (A11 and A15) and design 0006, amendment 4 (A33) say how the app keeps to it. Built in [#637](https://github.com/r0adkll/DeckBox/pull/637), [#638](https://github.com/r0adkll/DeckBox/pull/638) and [#639](https://github.com/r0adkll/DeckBox/pull/639).

<a id="amendment-7"></a>
## Amendment 7 (2027-01-01): what the live API returns

**Accepted by the maintainer on 2027-01-02** (PR #648). The first measurement with a live key (#425), made on 2027-01-02 UTC on the Starter plan with 92 credits. The findings and their evidence are in `docs/research/scrydex-live-verification.md`, merged with PR #646. It goes with amendment 7 of design 0001, amendment 5 of designs 0004 and 0005, and amendment 6 of design 0006. No route changes.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Context" | Measured costs, plan limits and usage figures replace what the docs say. | 1 credit for 100 cards with prices. No graded prices or trends on Starter. The usage endpoint is free, agreed with the response headers in all four comparisons, and has the dates of the billing period. |
| A2 | "Direct mode", cards batch | `q=id:a OR id:b …`, at most 100 ids. The fallback is removed. | `q=id:(a OR b)` was a `500` (sent once). The new form found 100 cards in two languages in one request. |
| A3 | "Direct mode", "Credit ledger" | How credits are reserved and counted. **Failed requests count,** and a request that failed is not sent again until the user asks. Forms of a query that were never seen to work are refused before sending. Which failures are remembered, and until when, is changed by [amendment 8](#amendment-8). | 400, 404, 500 and a page past the end cost 1 credit each. Only a 401 was free. 403 and 429 were not seen. |
| A4 | "Direct mode differs" | How each clause is written and what it finds. Japanese cards are found by English values too. Damage ranges are wrong, so direct mode does not offer them (Q4). Pocket cards are left out of every search. | See the table there. |
| A5 | "Prices on the wire", "Price snapshots" | Raw rows are keyed by condition and currency, and so is a snapshot. The table is on `modern`, so its key needs a migration. | Design 0001, amendment 7, A1. With today's key a day's JPY and USD rows would collide. |
| A6 | "A card's expansion reference" | The mapper fills `code` and `nameEn` in direct mode too. | Scrydex sends both. |
| A7 | "How sync works", "What Starter sustains", Appendix A | The oldest-first refresh pages through a **whole language** instead of each expansion, which needs a change of two tables. New arithmetic. | 487 pages instead of 742. The rest of the catalog is refreshed about every 4 days, not 6. |
| A8 | "Credit ledger" | Usage polls cost nothing. Each answer's `x-credits-remaining` also lowers the ledger. The days left come from `period_end`. | Measured. A new period has not been seen, so a falling count still starts a new cycle. |
| A9 | "Search", bundled lists | What #523 has to change. | The lists miss real values. |
| A10 | Appendix F | How Scrydex's errors, lists and numbers are read. Our wire types do not change. | `error` is a text or an object. |
| A11 | "Rules" under "App-facing API" | One Piece needs no override. The mechanism stays. | Design 0001, amendment 7, A9. |
| A12 | "Scrydex's terms" | Questions 7 and 8 are marked as answered by measurement. | |
| A13 | Appendix C | Says what is answered and which three tests are left. | |

**Maintainer decisions** (2027-01-02). Q1 to Q3 are in [design 0001, amendment 7](0001-multi-game-card-model.md#amendment-7), and Q5 is in [design 0005, amendment 5](0005-settings.md#amendment-5-q5).

| Question | Decision |
|---|---|
| Q4. Attack damage filter | Left out in direct mode, also inside an expansion |
| Q3. Pokémon TCG Pocket cards | Hidden everywhere: see "Search" and "Direct mode differs" |
| Q5. Failures that cost credits | As proposed: nothing that was charged is repeated without a tap |

<a id="amendment-7-q4"></a>**Q4. The attack damage filter in direct mode.** Scrydex compares damage as text: of the first 100 cards found for "200 or more", 87 had no such attack. The backend will do it right. Direct mode is the desktop app and Android debug builds.

| Option | Effect | To build |
|---|---|---|
| **Recommended: leave it out in direct mode** | The sheet has one filter fewer in direct mode, on Browse, in the card picker and inside an expansion, where a filter is a search too. The renderer refuses such a clause before any request | Small: the sheet has to know the mode |
| Show it with a note that results can be wrong | Most results are wrong, and each page costs a credit | Small |
| Ask for each damage value from 0 to 300 by name | Could be right, also for "90×" and "60+". Untested: one more request for #429 | Medium |

Sorting by price does not work either. It is already "not offered unless Scrydex supports it", and no screen offers a sort, so there is nothing to decide.

<a id="amendment-8"></a>
## Amendment 8 (2027-01-02): remembered failures

**Accepted by the maintainer on 2027-01-02** (PR #PRNUM, round 21). Amendment 7, A3 says that a failure that was paid for is not repeated by itself. This amendment settles which failures are remembered, and what makes the app forget one. The evidence is the independent review of the direct-mode client (#431, PR #664), which confirmed the cases with throwaway tests. No request went to Scrydex. It goes with amendment 6 of design 0005 and amendment 7 of design 0006. No route and no wire type changes. None of it was on `modern` when it was accepted.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | "Direct mode", remembered failures | **A charged answer that cannot be read is remembered too:** a successful answer that the client cannot decode, and a list of several pages that does not add up. An answer that breaks off midway follows once A2 is built. | Card detail asks for prices by itself when a card without prices is opened. A card that cannot be decoded would cost 1 credit on every opening, with no tap. |
| A2 | The same | **How a Retry tap forgets.** The screen hands back the failure it shows, and exactly that request is forgotten. Four conditions are in the text. | The client cannot tell a tap on Retry from opening the screen again, so only a restart would forget a failure. |
| A3 | The same | **Saving a key clears all remembered failures.** "Until the app restarts" becomes "until the app restarts or a key is saved". | A failure tied to the account would otherwise block a screen after the user saved a working key. |
| A4 | The same | **Only failures that were charged are remembered:** the answer stated a cost above 0, or no cost, which is assumed to be charged. A failure that states a cost of 0 is sent again normally. | A free `503` would otherwise block a list until the restart, and repeating a free request breaks no rule. |

**Maintainer decisions** (2027-01-02, round 21)

| Row | Question | Decision |
|---|---|---|
| A1 | X1. A charged answer that cannot be read | Remembered like a charged failure. One that breaks off, only once Retry can forget a failure |
| A2 | X2. How a Retry tap forgets a remembered failure | As proposed in PR #664, with the reviewer's four conditions. It is the next step of #431 |
| A3 | X3. Saving a key | Clears all remembered failures |
| A4 | X4. Failures that were not charged | Not remembered |

## Changes in this revision

Maintainer decisions applied:

| Decision | Effect here |
|---|---|
| The server is built in parallel now; the risk that Scrydex's answer forces rework is accepted | Rollout no longer blocks the server build on Scrydex's reply. Direct mode is still built first. |
| The official public release waits for Scrydex's written confirmation | Private and tester builds may use the backend meanwhile. See [Rollout](#rollout). |
| Fly.io is the hosting choice for release; until then the maintainer self-hosts the server for testing | See [Self-hosted testing](#self-hosted-testing). |
| First server version cut to the minimum | Removed from v1: the on-demand refresh route, the tiers table, demand weighting, budget partitions and the public status page. See [Deferred](#deferred). |
| Spend stays capped at the current plan, with adjustable limits and overage limits | The budget, reserve, daily ceiling and overage allowance are runtime settings, changed from the admin page, under Scrydex's own overage cap. See [Credit ledger](#credit-ledger). |
| Alerts go to the maintainer by Discord or email, and acting on them must be fast through a server admin web page | A minimal [admin page](#admin-page) is in v1. |
| Separate, versioned wire types | The contract module has its own card and expansion types. The server does not depend on the app's `:core`. See [Wire types](#wire-types). |
| Desktop and mobile search may differ slightly | Stated in [Search](#search), with one owner for the per-game filter schema. |
| Scrydex overage cap set to its minimum | `403 CREDIT_CAP_HIT` is the outer hard stop. |
| About 8-day-old long-tail prices are acceptable at launch, with a visible age label | Recorded in [What Starter sustains](#what-starter-sustains). |
| Japanese Pokémon cards are in the first release; default language is English, Japanese is switched on per game | Language is a path segment on every catalog route, and the arithmetic covers both languages. |
| "Evolves into" is dropped | No route, filter or lookup for it. |
| Filter options are bundled in the app | There is no `filters` route. See [Search](#search) for how the bundles stay current. |
| Mobile is distributed through Google Play and the Apple App Store only | No own-key mode on mobile and no question about sideloaded builds. |
| Desktop does not ship until bring-your-own-key is ready | Desktop is direct mode only. |
| Firebase in the Android and iOS apps solely for App Check is accepted | No alternative attestation is designed. |
| Evaluate other hosting options | [Hosting](#hosting) compares eight options from the providers' own pages. |
| The server keeps daily price snapshots | Designed and sized in [Price snapshots](#price-snapshots). The question to Scrydex stays. |
| Graded prices and trends may be absent on Starter | Graded rows and trends are optional end to end. A response without graded rows never erases stored ones. |
| Scrydex need not be asked about an unauthenticated shared cache or a second development key | Dropped from the question list. |

Round-2 review, "must fix":

| Item | Resolution |
|---|---|
| 1. Card payload never defined | [Wire types](#wire-types) and [Appendix F](#appendix-f-wire-types). Japanese-to-English canonicalisation lives in the shared Scrydex mapper. |
| 2. Search understated | [Search](#search): semantics, mechanism, Japanese text, ranges, ordering, the reference implementation and the single schema owner. |
| 3. Direct mode not specified per call | [Direct mode](#direct-mode) has a table: call, Scrydex request, credits. |
| 4. Ledger and reconcile | [Credit ledger](#credit-ledger): reconcile only lowers, cycle reset is detected, a daily ceiling bounds a wrong cycle date, the Scrydex cap is the outer stop, lease and crash behaviour are stated. The interactive partition is gone with the refresh route. |
| 5. Scrydex facts contradicted by its own pages | Corrected in [Context](#context): graded data and trends, webhooks, credits per request, id compatibility. |
| 6. Terms section incomplete | [Scrydex's terms](#scrydexs-terms) quotes every clause the reviewer listed, adds the omitted facts and the stored-data question. |

Responses to the "should consider" items are in [Appendix D](#appendix-d-responses-to-should-consider-items). The cross-document table from the review is answered row by row in [What design 0001 takes from this document](#what-design-0001-takes-from-this-document).

## Context

DeckBox is moving its data source from pokemontcg.io, which stops serving existing keys on 2027-03-01, to [Scrydex](https://scrydex.com/docs). What is known about Scrydex:

- **Paid and metered.** Starter is $29/month for 5,000 credits; Growth is $99 for 50,000. Unused credits do not roll over.
- **Credits per request are not fully pinned down.** The docs say most requests cost 1, price history 3, image identification 5. The FAQ adds that "more complex historical data or bulk requests may consume more". Measured *(amendment 7, A1)*: a 100-card page with prices costs 1, and so does a request that fails. Every charged answer states its cost in `x-credits-cost`.
- **A self-set overage cap exists.** The FAQ describes an overage credit cap set in the dashboard, and a `403 CREDIT_CAP_HIT` response once it is reached.
- **Graded prices and trends may need Growth.** The pricing page lists them under every plan. The FAQ says: "Starter plans include raw market prices. Growth and Professional plans add historical trends and graded card data". The FAQ is right: none of 4,813 price rows on Starter was graded or had a trend *(amendment 7, A1)*.
- **Webhooks: unknown, not unavailable.** The docs describe price webhooks carrying `expansion_ids` with no plan restriction, and the FAQ says webhooks are available. The pricing page lists "custom webhooks" under Enterprise only.
- **Old ids carry over.** The FAQ says ids from the old API are compatible.
- **Keys must not ship in clients.** Every request needs `X-Api-Key` and `X-Team-ID`.
- **Usage data may lag.** The docs say that the usage endpoint is updated every 20 to 30 minutes. In four comparisons it agreed with the header of the request before it. It is free and has the period's start and end *(amendment 7, A1)*.

The maintainer has decided that a Kotlin Ktor backend holds the key, and that the backend is meant to grow into accounts and server-side deck storage later. This document decides what that service does for catalog and price data, how the app talks to it, where it runs and what it costs. Design 0001 defines the app's domain model and local databases.

## Goals and non-goals

**Goals**

- The project's Scrydex key never leaves the backend.
- Scrydex spend cannot exceed the plan plus whatever overage the maintainer has explicitly allowed, whatever clients or bugs do.
- The maintainer can see spend and stop it within a minute, from a phone.
- One person can run it, with a flat hosting bill.
- The app can reach Scrydex without the backend (direct mode), so the 2027-03-01 cutoff does not depend on the server.
- Adding a game is a mapper, a search schema and a backfill, not a new service.
- Nothing in the first version blocks accounts, entitlements or user data later.

**Non-goals**

- Accounts, entitlements, subscriptions, billing, ads, deck sync. Design 0003.
- A public API for third parties, or a public status page.
- Serving price history to the app. Snapshots are collected now; the route and UI come later.
- Image identification, sold listings, sealed products.
- Marketplace buy links (dropped) and "evolves into" (dropped).
- Mobile builds outside Google Play and the App Store.
- Mirroring card images.

## Proposal

### Summary

A **Ktor server with Postgres keeps a synced copy of the catalog and current prices**. One scheduler inside the server is the only code that calls Scrydex with the project's key, and every call is paced by one credit ledger with runtime-adjustable limits, under Scrydex's own overage cap. The app talks to the backend through **DeckBox's own versioned API with its own wire types**; every request is answered from Postgres and costs no credits. A small **admin page** shows spend and sync state and holds the kill switch. The same Scrydex client and mapper also run inside the desktop app with a user-supplied key (**direct mode**), which is built first.

### First version

In:

- Scheduled sync: backfill, recent expansions daily, everything else oldest first.
- One credit ledger with adjustable limits, and the Scrydex cap as outer stop.
- Read routes: expansions, cards, batch, search, prices.
- App Check verification.
- An entitlement name on every request, always `anonymous`.
- Daily price snapshots, collected and not yet served.
- The admin page.

<a id="deferred"></a>**Deferred** to design 0003 or later: on-demand price refresh, a tiers table and per-tier allowances, demand-weighted refresh order, budget partitions, a public status page, a price-history route, user routes under `/v1/me`.

### Module layout

| Module | Targets | Contents | Depends on |
|---|---|---|---|
| `:backend:contract` | JVM, Android, iOS | Wire types for `/v1`, the structured `CardQuery`, and each game's search schema with its bundled option lists | kotlinx.serialization only |
| `:backend:scrydex` | JVM, Android | Scrydex Ktor client, Scrydex DTOs, the mapper from Scrydex DTOs to wire types (including Japanese canonicalisation), and the renderer from `CardQuery` to Scrydex's `q` | `:backend:contract` |
| `:backend:server` | JVM | Ktor server, scheduler, ledger, admin page, Postgres access, migrations | both |

- **Four shapes, three mappers.** Scrydex DTO → wire type (in `:backend:scrydex`), wire type → server rows (in the server), wire type → app domain and database (in the app, design 0001). That is the cost of separate wire types. What it buys: a released app keeps working when the app's domain model or Scrydex's JSON changes.
- **The server never sees `:core`.** The app never sees Scrydex DTOs outside direct mode.
- **iOS never links `:backend:scrydex`.** Direct mode exists on desktop and in Android debug builds. iOS development uses fixtures, a local backend, or the deployed backend with an App Check debug token.

### Wire types

Full sketches are in [Appendix F](#appendix-f-wire-types). The shape:

- **`CardDto`**: `id` (Scrydex's id), `game`, `language`, `name`, `nameEn`, `number`, `printedNumber`, `sortOrder`, `rarity`, `rarityCode`, `artist`, `rules`, `images`, `expansion` (a reference: id, name, English name, code), `legalities` (a map, empty when Scrydex gives none), `variants`, `attributes`, `canonicalIncomplete`, `updatedAt`.
- **`attributes`** is a sealed type with one class per game and a `"game"` discriminator, carrying that game's fields with numbers parsed and dates normalised. Unknown discriminators decode to an `Unknown` case, so an old app survives a new game.
- **`VariantDto`**: `name`, `images`, `attributes` (printings, border colour), `rawPrices`, `gradedPrices`, `pricesFetchedAt`, `nextPriceRefreshNotBefore` *(amendment 3, A1)*.
- **`ExpansionDto`**: `id`, `game`, `language`, `name`, `nameEn`, `code`, `series`, `type`, `total`, `printedTotal`, `releaseDate`, `logo`, `symbol`, `isOnlineOnly`, `attributes` (game extras), `updatedAt`.
- **`PageDto<T>`**: `items`, `page`, `pageSize`, `count`, `totalCount`, `nextPage` (null on the last page). Page size is 100 on every paged route.

**Prices on the wire.**

| Field | Meaning |
|---|---|
| `rawPrices` | Rows keyed by `condition` (NM, LP, MP, HP, DM) **and `currency`** *(amendment 7, A5)* with `low`, `market`, flags and optional `trends`. A Japanese card can have a near-mint row in JPY and one in USD. **Absent** means "not included in this response". An empty list means "fetched, and there are none". |
| `gradedPrices` | Rows keyed by `company` and `grade` with `low`, `mid`, `high`, `market`, `currency`, flags and optional `trends`. Same absent-versus-empty rule. |
| `pricesFetchedAt` | When the backend received this variant's prices from Scrydex. One timestamp per variant, because all of a variant's rows arrive in one response from Scrydex. Present whenever `rawPrices` is, absent otherwise *(amendment 2, E2)*. In the body, not a header. |
| `nextPriceRefreshNotBefore` | The earliest time the server could have newer prices for this variant. Sent with `pricesFetchedAt` *(amendment 3, A1)*. |

- Every numeric is nullable. `trends` is nullable as a whole.
- **Absent never overwrites.** The server and the app each store raw and graded rows separately and replace one only when a response includes it. A list page that carries raw rows therefore cannot erase graded rows stored earlier.
- **Plan capability.** `/v1/config` reports per game whether graded prices and trends are available. When they are not, `gradedPrices` is always absent and the app hides graded valuation instead of showing zero.
- List routes (expansion cards, search, batch) carry `rawPrices` only. The single-card route and the price routes carry both, when graded data exists.

**Where canonicalisation lives.** The Scrydex mapper produces canonical English values for Japanese cards: `nameEn`, and the game's canonical attribute fields from `translation.en`, falling back to a small Japanese-to-English table for closed vocabularies. A value it cannot resolve is left null and the card is marked `canonicalIncomplete`. That includes `nameEn`: a card with no English name is marked incomplete, so deck checks report it instead of matching it on its native name *(amendment 1, A1)*. The table sits in `:backend:scrydex` because server-side search runs over canonical fields; direct mode uses the same mapper, so both paths agree. Design 0001's game modules consume the result and hold no translation table of their own.

*(Amendment 2, A1 and A2.)* Rarity, attack costs and evolves from are canonicalised in the same way, and the printed values are kept in `native`. An unknown value in a list is a null element at its position. An unknown rarity or evolves from does not mark the card. English attack, ability and rules texts go to `translation`, lined up with the printed lists by position; a translated list of a different length is dropped. Design 0001, section 3 has the full rules, and its Appendix A the shapes.

**A card's expansion reference** *(amendment 2, A3)*. Scrydex's documented card has no code and no English name on its expansion. The server fills both from its own expansion rows. It does send both, so the mapper takes them from the card, in direct mode too. Where one is missing, the server and the app still fill it from their stored expansions (design 0001, section 8) *(amendment 7, A6)*.

### App-facing API

All catalog routes carry game and language in the path. `{lang}` is a lower-case language code. English is the default; `/v1/config` lists the other languages a game offers (Japanese for Pokémon in the first release).

| Route | Returns | Prices |
|---|---|---|
| `GET /v1/config` | Games, languages per game, price capabilities per game, minimum supported app version | |
| `GET /v1/{game}/{lang}/expansions` | All expansions, unpaged | |
| `GET /v1/{game}/{lang}/expansions/{id}` | One expansion | |
| `GET /v1/{game}/{lang}/expansions/{id}/cards?page=` | A page of cards | raw |
| `GET /v1/{game}/{lang}/expansions/{id}/prices` | Prices for every card in the expansion, keyed by card id and variant | raw and graded |
| `GET /v1/{game}/{lang}/cards/{id}` | One card | raw and graded |
| `POST /v1/{game}/{lang}/cards/batch` | Up to 100 cards by id; unknown ids are listed in `missing` | raw |
| `POST /v1/{game}/{lang}/cards/search` | A page of cards for a `CardQuery` | raw |
| `POST /v1/{game}/{lang}/prices/batch` | Prices for up to 100 card ids | raw and graded |
| `GET /healthz` | Liveness, unauthenticated | |

Rules:

- **An id is looked up within its game and language.** Nothing assumes an id is unique across languages. The app builds its own key from game, language and id (design 0001).
- **No raw query strings, no field selection, no client-chosen page size.**
- **A page past the end** is an empty page.
- **An unknown id** is a primary-key miss and a `404`. Nothing is fetched.
- **Expansion contents are whatever the game's spec says they are.** For most games that is Scrydex's `/expansions/{id}/cards`. A game where that is wrong overrides the sync request in its spec in `:backend:scrydex`; the route and the app do not change. One Piece was expected to need this for reprint sets and does not: the request returned the same 111 cards as a printings query for `PRB01`, the one set measured *(amendment 7, A11)*.
- **Caching.** `GET` routes carry `ETag` and `Cache-Control`. The two `POST` routes get no HTTP caching; the app's own database is the cache for search results and batches.
- **Versioning.** Changes within `/v1` are additive. The app sends platform and version; `/v1/config` can ask old builds to update.

**Freshness, owned by this document.** Design 0001 refers here and states no numbers of its own.

| Data | Stale after (backend mode) | Stale after (direct mode) | Measured from |
|---|---|---|---|
| Prices | 24 hours, and not before the variant's `nextPriceRefreshNotBefore` | 24 hours | `pricesFetchedAt` |
| Expansion list | 24 hours | 24 hours | app fetch time |
| Search result pages | 24 hours | 24 hours | app fetch time |
| Expansion card pages and card rows (metadata) | 7 days | 30 days | app fetch time |

- **Polling hint** *(amendment 3, A1)*. Each priced variant carries `nextPriceRefreshNotBefore`, the earliest time the scheduler could have newer prices. It is always later than the response: if a refresh is overdue, it is the scheduler's next run. The app stores it with the prices and does not ask for them again before then, so clients do not poll for an answer that has not changed.
- **Age label.** Any price whose `pricesFetchedAt` is more than 48 hours old is shown with its date. On Starter that is most long-tail prices, by accepted decision. *(Amendment 1, A2:)* on card detail a price always carries its date, emphasised after 48 hours; a deck total says how many of its prices are older and the oldest date (design 0004). When list tiles gain prices, in a later pricing design, a stale one carries a clock icon and the date is on card detail.
- **In direct mode the windows above decide when a refresh is offered, not when one is sent** *(amendment 1, A2)*. Stored data past its window is shown with its date and a refresh action that states its cost. The app fetches on its own only what it does not have.
- `pricesFetchedAt` is when the backend fetched, not when Scrydex priced. A price can be up to a day older than shown.

### Search

Search over our own data is a second search engine, and direct mode makes two. This section says what each does.

**One query model.** `CardQuery` lives in `:backend:contract`: an optional text match on the name (`Contains`, `Prefix`, `Exact`), a list of clauses (`AnyOf`, `Range`, `Equals`, `Contains`, `Not`) over named fields, a sort and its direction *(amendment 4, A2 and A3)*.

**One schema owner.** Each game's search schema is data in `:backend:contract`: field ids, kind (choice, multi-choice, range, text), allowed operators, whether a range field is numeric, the bounds of a range field *(amendment 4, A1)*, and the **bundled option lists** for choice fields (rarities, subtypes, types). Bundling was chosen as the easiest and cheapest option: no route, no table, no request.

- The server validates queries against the schema: every clause, including the one inside a `Not`, must name a known field that allows its operator, and a `Not` also needs the field to allow `Not`.
- **Bounds describe the control, not the data** *(amendment 4, A1)*. `min` and `max` are the ends of the range a filter offers. A null one means that the schema states no bound. Like the option lists they are not a limit: a `Range` clause outside them is valid, and the server does not check it against them. They are set on range fields only. The schema is bundled and never sent, so they are not on the wire.
- **Pokémon's bounds** *(amendment 4, P1)*: `hp` 0 to 400, `retreatCost` 0 to 4, `attackCost` 0 to 6, `attackDamage` 0 to 300.
- **Pokémon's text fields** *(amendment 4, A2)*. `evolvesFrom` is the only one. It allows `Contains`, `Equals` and `Not`. `Equals` stays because the "evolves from this card" picker (design 0006) needs the exact name. No choice or range field allows `Contains`.
- Direct mode's renderer maps field ids to Scrydex field names (that mapping is in `:backend:scrydex`).
- The app's game modules add presentation only: labels, icons, order.
- **Keeping bundles current.** Closed lists (energy types, supertypes) change with a game's rules, rarely. Open lists (rarities, subtypes) gain a value occasionally. The server's sync compares the values it ingests with the bundled lists and sends an alert naming any value that is missing; the fix is a one-line addition shipped in the next app and server release. Until then the card displays normally and is simply not selectable by that value. A query naming an unbundled value is still accepted, because choice values are bound parameters and are not checked against the list.
- **Pokémon's subtypes and rarities are provisional** *(amendment 4, A4)*. They are pokemontcg.io's lists, copied on 2026-12-30. Until #523 replaces them with values from Scrydex data, an option that Scrydex does not use finds no cards, and the alert does not notice it: the alert only reports values missing from the lists.
- **What #523 changes** *(amendment 7, A9)*. All 42 bundled subtypes exist. The sample can miss a rare value, which the alert then reports.

  | | Add | Remove |
  |---|---|---|
  | Subtypes | `Delta Species` | |
  | Rarities | `Mega Attack Rare`, `RGB Rare` | `MEGA_ATTACK_RARE`. `Rare Holo ex` and `Rare Shining` were not seen, which does not prove that they are unused |
  | Rarities of Japanese cards | `ACE SPEC`, `Art Rare`, `Character Rare`, `Mega Ultra Rare`, `Rare Holo ☆`, `Shiny Super Rare`, `Special Art Rare`, `Super Rare`, `Triple Rare` | |
  | Pocket only: not offered, because Pocket is hidden ([Q3](0001-multi-game-card-model.md#amendment-7-q3)) | `Tool`, `1 Diamond` to `4 Diamond`, `1 Star` to `3 Star`, `Crown` | |

  The Japanese subtype `Mega` and rarity `Secret Rare` are spellings of bundled values (design 0001, section 3). The Japanese subtype `Z` is left to #523.
- **Is bundling alone sufficient?** Yes, with that alert. The one gap is the days between a new value appearing and the next app release, which affects one filter option and no data.

**Backend semantics (the reference implementation).**

| Aspect | Behaviour |
|---|---|
| Name match | Case-insensitive substring, prefix or exact. Trigram index (`pg_trgm`). No tokenisation, stemming or full-text search. |
| Which name | `name` or `nameEn`. A Japanese-scope query matches either, so "リザードン" and "charizard" both find the card. |
| Japanese text | Substring only, which needs no word boundaries. Trigram behaviour on Japanese text depends on the database collation and is *unverified*; the fallback is an unindexed `ILIKE` within one game and language, which is small enough to scan. |
| Choice clauses | Match if any of the card's values for that field is in the set. |
| Ranges over string stats | The mapper parses each stat to a number where it can (`"120"` → 120). Non-numeric values (`*`, `X`) have no number and match no range. |
| Nested fields | `attackDamage` and `attackCost` match if any attack satisfies the range. |
| `Contains` *(amendment 4, A2)* | Matches if any of the card's values for that field contains the value: a case-insensitive substring, as for names. The value is literal, so `%`, `_` and `*` in it stand for themselves. It runs over canonical values. A card with no value for the field does not match. A blank value is a `400` *(P3)*. |
| `Not` | Excludes cards that match the inner clause. A card with no value for the field is therefore included, for `Contains` as for the other clauses. |
| Sort | Release date then `sortOrder` (default), name, number (by `sortOrder`), or near-mint raw market price of the first priced variant, nulls last. Card id breaks ties, so paging is stable. |
| Direction *(amendment 4, A3)* | `descending`, or the sort's default when it is null: release and price descending, name and number ascending. It reverses the first key only. `sortOrder` within a release date and the card id always ascend, and nulls are last in both directions *(P2)*. |
| Totals | Exact. |

**Mechanism.** At mapping time the server extracts each searchable field into a facet table, `card_facets(card, field, text_value, number_value)`, one row per value. A clause becomes an `EXISTS` on that table. This avoids per-game columns and `jsonb` path queries.

- A query with a variable list of clauses is dynamic SQL. SQLDelight compiles fixed statements and cannot express it. The search route uses a small hand-written SQL builder over JDBC.
- **Field names never reach SQL from the request.** The builder takes a field id, looks it up in the game's schema, and emits a fixed fragment with the id as a bound parameter. Every value is a bound parameter. An unknown field, operator or sort key is a `400`. So is `Contains` on a field that does not allow it. `descending` is valid with every sort.
- `Contains` becomes a case-insensitive `LIKE` on `text_value`, with the value's wildcard characters escaped *(amendment 4, A2)*. The direction selects one of two fixed fragments and is not taken from the request as text.
- SQLDelight's PostgreSQL dialect is used for everything else (ledger, sync, upserts, lookups).

**Direct mode differs, by accepted decision.** Desktop renders the same `CardQuery` to Scrydex's `q` and Scrydex does the matching. The filter set is the same on both, except that direct mode has no attack damage range ([Q4](#amendment-7-q4)); results may differ at the edges. Measured on 2027-01-02 *(amendment 7, A4)*. What is still untested is in [Appendix C](#still-to-be-tried):

| Aspect | Direct mode |
|---|---|
| Every value | In double quotes, which spaces need. A backslash does not work for a space. A value with `"`, `*` or `\` is refused: `\"` is a `400`, `\*` finds nothing, and no form that works is known |
| Name match | `Contains`: `name:"*x*"`, a substring in any letter case. `Exact`: `!name:"x"`. `Prefix`: `name:"x*"`, which finds the start of **any word** ("char" finds "Dark Charizard"); no screen uses it |
| Japanese cards | The printed or the English name matches, as on the backend, and filters take English values. Part of an English word is enough (`name:"*hariz*"`). The `translation.en` fields cannot be searched |
| Choices | One: `!field:"x"`, which is exact, also in letter case and on lists (`ex` is not `EX`). Several: `(!field:"x" OR !field:"y")` once test 1 passes. Until then `(field:"x" OR field:"y")`, which **finds more than asked:** whole words in any letter case, so "Rare Holo ex" found "Rare Holo EX", and "Rare" found "Shiny Rare" |
| Subtypes that the mapper adds | `ACE SPEC` and `Radiant` find no Japanese cards, and `Basic` misses some basic Energy (design 0001, section 3) |
| Values with two spellings | The renderer asks for both, such as `MEGA` and `Mega` (design 0001, section 3) |
| Ranges | Right for `hp` and `attackCost`. `retreatCost`: "at most n" misses most free-retreat cards, whose cost is null (the backend has 0); no query that finds them is known. `attackDamage`: compared as text, so it is not offered and the renderer refuses it ([Q4](#amendment-7-q4)) |
| Pokémon TCG Pocket ([Q3](0001-multi-game-card-model.md#amendment-7-q3)) | Direct mode adds `-expansion.is_online_only:true` to every Pokémon search and drops expansions with that flag from its list. The server does not store them and answers `404` for their ids |
| `Contains` *(amendment 4, A2)* | `evolves_from:"*x*"`, negated with `-`. A card with no value is kept by the negation, as on the backend. `Equals` on this field, which the "evolves from this card" picker sends, is `!evolves_from:"x"`; the form was seen to be exact on `name`, `rarity` and `subtypes` |
| `Not` | `-field:"x"`, which also leaves out the longer values. `Not` of a range finds nothing, so direct mode refuses it. No screen sends one |
| Sort by price | Not offered: Scrydex accepts it, and the order is not by price |
| Direction *(amendment 4, A3)* | The renderer resolves a null `descending` to the sort's default and writes `orderBy`, where a `-` prefix means descending. It works, with several keys. Number sorts by `expansion_sort_order`. Cards with no value came first ascending and last descending, seen on `hp` only. None of the sorts above uses a field that is often empty *(amendment 7, A4)* |
| Tie order, totals | Scrydex's |

A shared set of query fixtures is run against both: the server test asserts result ids against a fixture database, and the renderer test asserts the exact `q` string, and `orderBy` *(amendment 4, A3)*. Direct mode rejects what the server would answer with a `400`, before any request, so no credit is spent on it.

**Direction and cached results** *(amendment 4, A3)*. The search route has no HTTP cache. The cache for search results is the app's database, keyed by the canonical form of the request (design 0001, section 8). That form holds the resolved direction, so the two directions of a sort never share a stored page, and a null `descending` shares one with its default spelled out. The defaults are part of `/v1` and do not change after the first release.

**Older and newer builds** *(amendment 4)*. The follow-up task lands before the first server and the first app that use the contract, so no released build lacks these additions. What follows applies if an older build is ever involved, and to later additions:

| Case | `Contains` | `descending` |
|---|---|---|
| App without it, server with it | Never sent; nothing changes. | Absent, which reads as null: the sort's default. |
| App with it, server without it | The clause does not decode and the whole search is a `400`. It is never dropped, because that would return cards the user filtered out. | An unknown key is ignored, so the results come in the server's own order and nothing reports it. |

Changes within `/v1` stay additive, but only an old app is safe with a new server. A server that knows a new clause, operator or query property is therefore deployed before an app that sends it *(P4)*. In direct mode the app and the contract are one build, so the question does not arise.

### Direct mode

`CatalogApi` in the app has two implementations: `BackendCatalogApi`, and `DirectCatalogApi`, which wraps `:backend:scrydex` with a key and team id the user enters. Direct mode returns the same wire types, because it uses the same mapper. It spends the user's own credits, so every call is listed with its cost.

| `CatalogApi` call | Scrydex request | Credits |
|---|---|---|
| Config | None. Built in: the games and languages this build supports; price capabilities assumed raw-only until a response shows graded rows. | 0 |
| Expansion list | `GET /{game}/v1/[{lang}/]expansions`, all pages | 1 per page |
| One expansion | Served from the cached list | 0 |
| Expansion cards, a page | `GET /{game}/v1/[{lang}/]expansions/{id}/cards?include=prices&page=` | 1 per page |
| Expansion prices | The same request as expansion cards; one fetch fills both | 0 extra |
| One card | `GET /{game}/v1/cards/{id}?include=prices` | 1 |
| Cards batch | `GET /{game}/v1/cards?q=id:a OR id:b …`, at most 100 ids a request *(amendment 7, A2)*. The app asks for one language at a time | 1 per 100 ids of one language |
| Search | `GET /{game}/v1/[{lang}/]cards?q=<rendered>&orderBy=<rendered>&page=` with prices *(`orderBy`: amendment 4, A3)* | 1 per page |
| Prices batch | The cards-batch request with `include=prices` | 1 per 100 ids of one language |
| Checking a key | `GET /account/v1/usage` *(amendment 7, A1)* | 0 |
| Any request that fails | Also a page past the end *(amendment 7, A3)* | 1; 0 for a `401` |

- `pricesFetchedAt` is the time of the response, taken from the server's `Date` header and not from the device's clock *(amendment 6, A1)*. `nextPriceRefreshNotBefore` is that time plus 24 hours.
- The app's databases do the saving: a stored expansion, search or price is reused however old it is, and decks never load card by card (design 0001).
- **Nothing stored is refetched automatically** *(amendment 1, A2 and A3)*. Each row above is spent when the user opens something that is not stored, or asks for a refresh and has seen its cost. That also holds when a block ends (design 0005, amendment 4, A11) and for an import (design 0006, amendment 4, A33).
- **A local daily credit limit** *(amendment 1, A3)*. `DirectCatalogApi` counts the credits it spends per day and refuses further requests at a limit the user sets (design 0005). It is a guard, not Scrydex's own figure: Scrydex bills overage unless the user sets a cap in their Scrydex dashboard, and the settings screen says so.
- **How credits are counted** *(amendment 7, A3)*.

  | Step | Rule |
  |---|---|
  | Reserve | The cost of a **whole call** by this table is reserved and stored before its first request. All pages of an expansion list are one call, 3 credits for each Pokémon language today. If the reservation would pass the limit, nothing is sent and the call fails as at the limit, also when a few credits are left. If the number of pages is not known, 1 is reserved, and the rest together once the first page names the total |
  | Settle | The answer's `x-credits-cost` replaces the reserved figure. It was on all 92 charged answers, also on errors. Without it a `401` counts 0 and any other answer as the table says |
  | No answer | If no connection was made (no network, host not found, refused), the reservation is released. If the request may have been sent (timeout, connection lost), it counts |
  | After a crash | Reservations found at start count as spent |
  | What is shown | `DirectModeUsage.observe()` gives what was counted, without reservations, so no screen shows the limit while a request is running. The limit itself is checked against both |

- **A call of several pages keeps the pages it received** *(amendment 7, A3)*, in memory until the app restarts. The next attempt asks only for the missing ones, and starts over if the total has changed. Without this, a list whose third page fails would cost 6 credits.
- **A failure that was paid for is not repeated by itself** *(amendment 7, A3)*. Neither the HTTP client nor a screen sends it again:
  - A `400`, `404` or `500`, and any other error status but `401`, `403` and `429`, is remembered for exactly that request until the app restarts or a key is saved *(amendment 8, A3)*. Opening the screen again shows the failure and sends nothing. Retry forgets it and sends. A request with no answer is not remembered.
  - **Only if it was charged** *(amendment 8, A4)*: the answer stated a cost above 0, or stated none, which is assumed to be charged. A failure that states a cost of 0 is sent again normally.
  - **An answer that cannot be read is remembered in the same way** *(amendment 8, A1)*, if it stated a cost above 0 or none. That is a successful answer that the client cannot decode, and the client's own failure of a list of several pages that does not add up: an empty page before the end, or a total that keeps changing. An answer that breaks off midway is remembered too, but only once a Retry tap can forget a failure. Until then it is sent again on the next visit.
  - **How Retry forgets** *(amendment 8, A2)*. The screen hands back the failure it shows, and exactly that request is forgotten. As proposed in PR #664, this is a function in `:data:network:api` that does nothing outside direct mode. It is the next step of #431, with four conditions:
    1. The failure is matched by its request, not by object: it carries an opaque token for the request.
    2. An explicit *Refresh* has its own way to say that the user asked, because after a screen is opened again it has no failure to hand back.
    3. Every screen that shows a failure keeps it. The value summary, the price card and the deck importer drop it today.
    4. The direct client is not bound into any app before this is built.
  - **Saving a key clears all remembered failures** *(amendment 8, A3)*. The save itself does not send those requests again.
  - After a `400` there is no Retry, because the same request cannot succeed. Design 0005, Appendix E has the text.
- **The renderer refuses what was never seen to work** *(amendment 7, A3)*, so the user does not pay for the app's mistake: a value with `"`, `*` or `\` in it, `Not` of a range, `field:(a OR b)` and `-!field:`. Nothing is sent or counted, and the user sees the text of design 0005, Appendix E. No screen sends the last three.
- **The key** *(amendment 1, A3)* is stored in the operating system's credential store where a usable one exists and is otherwise kept for the current run only, never saved unprotected. `DirectCatalogApi` reads it from `ScrydexCredentialStore` for each request, the client's logging sanitises the `X-Api-Key` and `X-Team-ID` headers, and no error text carries it. The settings screen says plainly that desktop needs the user's own paid Scrydex plan and shows the cost of each kind of action. Design 0005 specifies all of this.
- **Desktop does not ship until this mode is complete.** There is no other way for a desktop build to get data.

### How sync works

1. **Backfill.** For each game and language, fetch every card with prices, 100 a page, as in step 4. One request returns metadata and prices together.
2. **Store.** Each response is mapped to wire types, then written to `cards`, `card_variants`, `card_facets` and the expansion's page records in one transaction. The latest raw body of each page is kept, gzip-compressed, so a mapper fix can be re-applied without spending credits.
3. **Daily.** Poll the expansion list for each game and language. Fetch any new expansion immediately.
4. **Refresh order.** Pages of expansions released in the last 90 days are refreshed every day, by expansion. What remains of the day's allowance goes through all cards of a language in one sequence, `/{game}/v1/{lang}/cards?include=prices`, page after page, and starts again at the end *(amendment 7, A7)*.
5. **One page, one job.** Each page is a row with a status and a lease. A job claims the row and takes its credits in one transaction before fetching.

If webhooks turn out to work on the plan, a price-updated webhook marks the named expansions' pages as due and the oldest-first rule needs no other change. Version 1 does not depend on them.

**Paging by language** *(amendment 7, A7)*. It avoids partly empty pages: 487 requests for both Pokémon languages against 742. Full pages came back at English page 150 of 261 and Japanese page 225 of 226.

- **Order.** Oldest release first, `orderBy=expansion.release_date,expansion_sort_order`. Without an order the newest cards come first, so a new expansion would move every card to another page. The first and the last page came back in this order.
- **A page is a job, not a set of cards.** A card can move between pages, so cards are stored by their id, and one that moved is not lost. A new expansion is fetched by expansion in step 3.
- **Ties.** 70 of 229 English expansions share their release date with another, and nothing shows that equal cards keep their order between requests. Test 2 tries `id` as a third key. In any case, after a cycle the server compares the cards it has of each expansion with the expansion's `total`, and fetches one with fewer by expansion.
- **The tables.** `sync_pages` and `raw_pages` are keyed by expansion, with a foreign key to it. Both get a surrogate page id as the key, and `expansion_id` becomes nullable: null is a page of the sequence. Game, language, expansion and page stay unique together, with nulls counted as equal.
- **Recent expansions have pages of both kinds.** Raw pages are mapped again in the order of `fetched_at`, oldest first, so the latest data of a card wins wherever its page was.
- **A card's `nextPriceRefreshNotBefore`** is the next day for a recent expansion and otherwise the estimated time at which the sequence reaches its page again.

### Credit ledger

**Two layers.**

- **Outer stop: Scrydex's overage cap,** set in Scrydex's dashboard to its minimum (or to whatever overage the maintainer chooses to allow). Whatever our code does, Scrydex stops serving and stops billing at the cap. When the server sees `403 CREDIT_CAP_HIT` it halts the scheduler until the next cycle and sends an alert. The API keeps serving stored data.
- **Pacing and budget: the ledger.** It spreads the budget across the month so the cap is never reached in normal running.

**Limits are runtime settings.** They live in a settings table, are read by the scheduler at the start of every run, and are changed from the admin page with no deploy. Each change is recorded with its time and old and new values.

| Setting | Default | Meaning |
|---|---|---|
| Monthly budget | The plan's credits (5,000 on Starter) | What the ledger may spend in a cycle before overage |
| Overage allowance | 0 | Extra credits beyond the plan that the ledger may spend. Must not exceed the cap set on Scrydex's side; the admin page shows both. |
| Reserve | 10% of the budget | Held back for spend the ledger cannot see |
| Daily ceiling | 2 × budget ÷ 30 | The most that can be spent in one day |
| Daily allowance override | none | A fixed per-day figure, replacing the computed one |
| Cost per page | 1 | Credits debited per request; set from the spike's measurement |
| Recent window | 90 days | Which expansions are refreshed daily |
| Mode | normal | `normal`, `paused` (no sync) or `stored-only` (the kill switch) |

Moving to Growth is changing the monthly budget after upgrading the plan.

**The ledger** is one Postgres row per billing cycle holding the credits the server believes remain: budget plus overage allowance, minus reserve, minus spend.

| Rule | Detail |
|---|---|
| Debit first | A job takes a page's cost from the ledger in the same transaction that claims the page. If the take fails, no request is made. |
| Daily allowance | Remaining credits ÷ days left in the cycle, never above the daily ceiling. The ceiling means a wrong cycle date cannot spend the month in a day. |
| Reconcile only lowers | A few times a day the server reads Scrydex's usage. It computes Scrydex's remaining credits (plus the overage allowance), minus the reserve, minus what the ledger debited in the last 30 minutes, which Scrydex's lagging count may not include yet. If that is lower than the ledger, the ledger is lowered. The 30 minutes stay as the safe side, although no lag was seen. Every answer's `x-credits-remaining` is used in the same way, without the 30 minutes, so the ledger is checked with each page *(amendment 7, A8)*. What `credit_cap` in the usage answer means is open: it equals the plan's 5,000, and if it is the overage cap, `CREDIT_CAP_HIT` comes there. A reconcile never raises it, so a lagging count cannot hand back credits that were just spent. |
| Cycle reset is detected | A new cycle starts when Scrydex's `total_credits_consumed` falls between two polls. Only then is the ledger set afresh. "Days left" comes from the usage endpoint's `period_end`, or from the configured anniversary date if that is missing, past or cannot be read *(amendment 7, A8)*. It is an ISO 8601 time in UTC with milliseconds. |
| Outside spend | Development against the same key, or anything else the ledger did not see, shows up as a lower Scrydex count and is absorbed by the next reconcile. |
| Drift alert | If Scrydex's count and the ledger differ by more than a margin, an alert is sent. That is how a wrong cost per page shows up. |
| Lease | A claimed page's lease lasts 5 minutes. |
| Crash mid-fetch | The debit stands and is not refunded. The lease expires and the page is claimed again with a new debit. The ledger is therefore slightly pessimistic after a crash, which is the safe direction. |
| Failed requests | Spent, as measured. After an answer the debit is corrected to its `x-credits-cost`; without one it stands *(amendment 7, A3)*. |

There are no partitions in version 1. Usage polls are free and not counted *(amendment 7, A8)*.

### Admin page

The maintainer asked for alerts to be actionable quickly through a server admin web page. It is in version 1.

**What it shows**

- Credits: Scrydex's reported total, used and remaining; the ledger's balance; today's allowance and spend; the cycle's projected end-of-month spend; the overage cap as last entered.
- Sync: mode, last successful run per game and language, pages due, pages failed, the last error, and a histogram of price age.
- Recent alerts and the last 50 settings changes.

**What it does**

| Action | Effect |
|---|---|
| Kill switch | Sets the mode to `stored-only`: the scheduler stops, nothing calls Scrydex, the API keeps serving stored data. One button, with a confirmation. |
| Pause and resume sync | Per game and language, or everything |
| Trigger sync | Run a backfill or a refresh for one expansion or one game and language now, within the ledger |
| Adjust limits | Every setting in the table above |
| Verify key | Calls the usage endpoint with the stored key and shows the result |
| Key rotation | Shows the written procedure: create a new key in Scrydex's dashboard, set it as a platform secret, restart, press "verify key", revoke the old key. The key itself is never displayed or entered on the page; it stays a platform secret. |

**How it is protected.** It is never reachable without authentication.

1. **A separate hostname,** `admin.deckboxtcg.app`. Admin routes are not mounted on the API hostname at all.
2. **Cloudflare Access in front,** with a policy that admits only the maintainer's identity (*unverified* that the free Zero Trust plan covers this; it is advertised for small teams).
3. **Server-side check.** The server verifies the signed Access token Cloudflare attaches to each request (signature, audience, expiry, and the allowed identity). A request that reaches the origin without it is refused, so a misconfigured Cloudflare rule alone does not expose the page.
4. **Origin lock-down** applies as for the API: the host accepts traffic only from Cloudflare.
5. **State changes are `POST` with a CSRF token,** and each is written to an audit table.

The page is server-rendered HTML from the Ktor server, with no client framework, and works on a phone. Alerts link straight to it.

### What Starter sustains

Arithmetic and assumptions are in [Appendix A](#appendix-a-credit-arithmetic). Catalog sizes and costs were measured on 2027-01-02 *(amendment 7, A7)*.

| | English and Japanese Pokémon (first release) | English only, for comparison |
|---|---|---|
| Backfill, once | 487 credits, 3.4 days | 261 credits, 1.8 days |
| Recent expansions | daily | daily |
| Everything else | about every 4 days | about every 2 days |

- Most long-tail prices carry the "as of" date label. The maintainer has accepted prices up to about 8 days old at launch.
- A small game such as Lorcana also fits.
- **Does not fit:** every Pokémon price daily in both languages (about 14,600 credits a month), Magic (backfill about 1,070; weekly refresh about 153 a day), or price history from Scrydex at any volume.
- **Growth** covers Pokémon and the four small games daily, with Magic about every day and a quarter. All six games daily is about 49,600 credits a month, over Growth's usable 45,000.

### Price snapshots

The maintainer has decided the server keeps its own daily record of the prices it fetches, to build price history without paying 3 credits a request for Scrydex's history endpoint. Whether Scrydex permits this is one of the questions to them.

**Storage.**

```sql
CREATE TABLE price_snapshots (
  variant_id  INTEGER  NOT NULL,   -- server's surrogate key for a card variant
  condition   SMALLINT NOT NULL,   -- raw condition code
  day         DATE     NOT NULL,
  market      NUMERIC(12,2),
  low         NUMERIC(12,2),
  currency    SMALLINT NOT NULL,
  PRIMARY KEY (variant_id, condition, currency, day)   -- currency: amendment 7, A5
);
```

- **Written by sync.** When a page's prices are stored, each raw row is compared with the latest snapshot for the same variant, condition and currency *(amendment 7, A5)*. A row is written only if the market or low price changed.
- **Raw prices only in version 1.** Graded snapshots wait until graded data is confirmed on the plan and the pricing UI is designed.
- **A point exists only for days the price was fetched.** On Starter the long tail gets a point every few days, not daily. History charts must draw gaps honestly.
- **Retention.** Daily points for 13 months, then one point a week.
- **Not served yet.** No route exposes snapshots in version 1.
- **Isolated.** One table, one writer, no foreign keys from other tables.

**Size.** Assumptions: about 140 pages refreshed a day on Starter, about 70 cards a page, 2 variants a card, 5 conditions, about 60 bytes a row with its index. Measured on six pages of 100 cards *(amendment 7, A7)*: 750 to 840 rows a page in English and 0 to 330 in Japanese, so at most about 80,000 rows a day at 144 pages. The table stays as the upper estimate.

| Case | Rows a day | Growth a year |
|---|---|---|
| Every row written (worst case) | about 98,000 | about 2.1 GB |
| Only changed rows, if a third change | about 33,000 | about 0.7 GB |
| Growth plan, all games daily, a third change | about 500,000 | about 11 GB |

On Starter with change-only writes this fits a 5 GB database beside the catalog for the first year. On Growth it does not, and the database plan has to grow with it. These are estimates to be replaced by a measurement in the spike.

**If Scrydex objects:** stop writing, drop the table in one migration, and take history from Scrydex's price-history endpoint at 3 credits a request when that feature is built. Nothing else depends on the table.

### Abuse protection

Reads cannot spend credits, so protection is about keeping the server responsive and not handing the dataset to anyone who asks.

1. **Firebase App Check, verified directly.** The app sends the App Check token on every request. The server verifies it as a signed JWT against Firebase's published keys (cached up to 6 hours) and checks issuer, audience, expiry and app id. No session token. Firebase is in the Android and iOS apps solely for this, which the maintainer has accepted.
2. **What App Check does not give.** A token identifies the app, not the device, and can be replayed until it expires (one hour by default). A replayed token buys read access at the rate limit. The Firebase Admin Java SDK supports replay protection in beta at the cost of a network call per verification; it is reserved for sensitive routes added later.
3. **Rate limits.** Per IP address and per token: a request rate and a daily cap on batch and search calls. State is in the server's memory while there is one instance. A Cloudflare rate-limit rule stops floods earlier.
4. **Limits slow copying; they do not prevent it.** The whole Pokémon dataset is a few hundred list requests. Any limit that allows normal browsing allows a full copy within a day from one captured token. Daily caps per IP will also sometimes hit users behind carrier NAT. This is stated here because it is a fact Scrydex should know when answering the terms questions.
5. **Origin lock-down.** The server must be reachable only through Cloudflare, or a caller could reach the host directly and forge the forwarded address header. Cloudflare adds a secret request header through a transform rule and the server rejects requests without it (*unverified* that the plan in use allows that rule). The fallback is a Cloudflare Tunnel, with no public port on the host at all.
6. **Rollout.** App Check in monitor-only mode first, enforced before any public release.

**The seam for accounts and tiers.** Authentication is a Ktor plugin with one provider today, yielding an anonymous principal with the entitlement name `anonymous`. Rate limits read the entitlement name. That name is the only tier machinery in version 1. A user provider, a tiers table and per-tier allowances are added by design 0003 without touching catalog routes. The app's `UserScope` session supplies the credentials the backend client sends.

**App Check on the client is platform code.** Firebase publishes no Kotlin Multiplatform App Check SDK. The app defines an `AttestationTokenProvider` interface in common code; Android implements it with the Firebase Android SDK (Play Integrity), and iOS implements it in Swift (App Attest) and passes it into the Kotlin graph at start-up. It sits in an isolated vendor module that is skipped when Firebase configuration is absent, as Campfire does.

**Who gets data how:**

| Build | How it gets data |
|---|---|
| Android from Google Play, iOS from the App Store | The backend, attested by App Check. These are the only mobile distribution channels. |
| Desktop | Direct mode with the user's own key |
| Android emulator, iOS simulator | App Check debug provider; debug tokens are secrets and never committed |
| Android debug builds | Fixtures, a local backend, or direct mode with a developer key |

### Monetization (future)

The maintainer intends a free tier supported by ads with limited, stored-data access, and subscription tiers with more. Version 1 provides only the entitlement name on the principal and a ledger whose limits are already adjustable. Everything else (sign-in, products, billing, ads, what tiers include, how desktop fits) is design 0003. Nothing is monetized before Scrydex answers question 3 below.

### Scrydex's terms

Nothing in this section is legal advice or a conclusion. It records the text and the facts so the maintainer can put the question to Scrydex.

From https://scrydex.com/terms as read on 2026-12-29. Section 4 lists, among prohibited uses:

> Circumvent authentication systems, rate limits, billing systems, or usage tracking mechanisms.

> Use the Services in a manner that unreasonably or disproportionately consumes system resources.

> Use automated systems or excessive request patterns inconsistent with normal commercial usage.

> Reverse engineer, decompile, benchmark, copy, or attempt to extract source code, models, prompts, datasets, or proprietary technology from the Services.

> Resell, sublicense, redistribute, mirror, or commercially exploit the Services without prior written authorization from Scrydex.

> Use the Services primarily as a substitute backend, proxy, or wholesale data source for a competing commercial product or service without written authorization from Scrydex.

Elsewhere on the page:

- Section 9: "Except as expressly permitted under these Terms, no rights are granted to you by implication or otherwise." The terms contain no grant to store or serve data. The guidance to cache, keep a local database and refresh it with background jobs is in the docs' best-practices page, not the terms.
- Section 2: changes to the terms take effect on posting.
- Section 11: Scrydex may suspend or terminate access "with or without notice". Neither section says what happens to data already stored.

From the pricing page: Starter is described as for "a personal collection tracker or a small community discord bot", and whitelabeling is listed only under Enterprise.

Facts about this design that bear on those clauses:

- The server holds a full, scheduled copy of card data and current prices for each supported game, plus the latest raw response pages.
- It serves that copy through its own search, batch and price routes to attested DeckBox apps. There is no access for third parties.
- Attestation and rate limits slow extraction through a genuine app and do not prevent it.
- The server keeps daily price snapshots in order not to use the paid price-history endpoint.
- The sync is an automated, scheduled crawl, of the kind the best-practices page recommends.
- DeckBox is a deck-building and collection app. Scrydex also runs its own consumer card browser and search on scrydex.com.
- The app is intended to carry ads and sell subscriptions that give more access to data served by this backend.
- This repository is public.
- Desktop users bring their own key and never touch the backend.

**Questions for the maintainer to put to Scrydex, asking for the answer in writing** (section 4 asks for "prior written authorization"):

1. Is a first-party backend that keeps a scheduled copy of the data and serves only our own apps permitted? If it needs authorization, on what terms?
2. Is the answer different for a cache filled on demand?
3. Are an ad-supported free tier and paid subscription tiers on top of that backend permitted, and on which plan?
4. May we keep our own daily record of prices we have already fetched, to show history?
5. If the subscription ends, what must happen to data stored on our server and cached on users' devices?
6. Is letting desktop users enter their own key acceptable?
7. Do graded prices and trends come with Starter? (Pricing page and FAQ disagree.) *Answered by measurement on 2027-01-02: no (amendment 7, A12).*
8. Does a 100-card request with prices always cost 1 credit? Do failed requests and the usage endpoint cost credits? *Answered by measurement on 2027-01-02: yes, 1; failed requests 1, except a 401; the usage endpoint 0 (amendment 7, A12).*
9. Are price webhooks available on Starter and Growth?
10. *(Amendment 5, A2.)* May a user export a file listing their own cards with your card id, name, number and expansion name?

**If Scrydex refuses the synced copy.** What survives: `:backend:contract`, `:backend:scrydex` (client, mapper, renderer), direct mode, the app's whole data layer, App Check, the ledger and the admin page. What is discarded: the catalog sync, the server-side catalog tables and search, and the snapshots. The server would fall back to the demand-filled cache shape if Scrydex permits that, and mobile would otherwise need terms agreed with Scrydex. The maintainer has accepted this risk by choosing to build the server in parallel.

### Hosting

The server is one always-on JVM process with an internal scheduler, plus a database. Prices were read from each provider's pricing page on 2026-12-29 unless marked.

| Option | Monthly cost | Backups | Cold starts | Scheduler fit | Burden |
|---|---|---|---|---|---|
| **Fly.io Machine (shared CPU, 1 GB) + Fly Managed Postgres, Developer plan** | $6.70 + $4 = **$10.70**. A personal organization includes $5 of usage a month. | One full backup a day; no point-in-time restore on this plan | None; the machine stays up | Good: always-on process | Low. Database capped at 5 GB with 20 connections and no support. |
| Fly.io Machine + Managed Postgres, Basic plan | $6.70 + $38 + $0.28/GB | As the plan provides | None | Good | Low |
| Fly.io Machine + SQLite on a volume | $6.70 + $0.15/GB of volume, about **$8** with 10 GB | Ours: a stream or nightly copy to object storage | None | Good | Medium. One writer, one machine, backups are ours. |
| Render web service + Render Postgres | $7 (0.5 CPU, 512 MB) or $25 (1 CPU, 2 GB), plus $6 (256 MB) or $19 (1 GB): **$13 to $44** | Point-in-time recovery on paid databases | None on paid instances | Good | Low. 512 MB is tight for a JVM with a scheduler; the realistic pairing is $25 + $6 = $31. |
| Railway service + Postgres | Usage-based at $10 per GB of RAM and $20 per vCPU a month, $5 minimum on Hobby. About **$15 to $20** for a 1 GB JVM and a small Postgres (my estimate from those rates). | Volume backups; Postgres is a template we operate | None | Good | Low to medium. Hobby volumes stop at 5 GB. The bill varies with use. |
| Google Cloud Run + a database | Scale-to-zero is nearly free but stops the scheduler. An always-on instance is roughly $40 to $50 (my estimate from per-second rates, not a quote). Cloud SQL's smallest dedicated instance is about $30 more; Neon's always-on 5 GB example is $26. | Managed | Several seconds for a JVM when scaled to zero | Poor unless always-on, or the scheduler moves to Cloud Scheduler | Medium |
| Hetzner cloud server with Docker (server and Postgres on one host) | Shared plans start at **€5.49 to €5.99**, excluding VAT (plan sizes not captured) | Ours: nightly dump to object storage | None | Good | High: operating system, Postgres upgrades, backups and monitoring are all ours. No database size cap beyond the disk. |
| Oracle Cloud "Always Free" Arm instance | $0 | Ours | None | Good | High, and not credible for this: free capacity is often unavailable at sign-up and idle free instances can be reclaimed (*unverified*, from general reports). |

**Recommendation: Fly.io, one 1 GB shared-CPU Machine and Fly Managed Postgres on the Developer plan, behind Cloudflare. About $11 a month, or about $6 in a personal organization.**

- It is the least to operate for an always-on JVM, the bill is flat, and the database is backed up without work from the maintainer.
- **Its limit is the 5 GB database.** The catalog, compressed raw pages and a first year of change-only snapshots are estimated to fit for Pokémon on Starter. They will not fit on Growth with all games.
- **Exit, when the database passes about 4 GB:** move Postgres to the Basic plan ($38 plus storage), or to a self-managed Postgres on a Hetzner server if the maintainer prefers cost over convenience by then. Both are a dump and restore. The server's code does not change.
- **Hetzner is the runner-up** and is the cheapest by a wide margin once the database is large. It is not recommended first because every operational task becomes the maintainer's.
- **SQLite on a volume** is cheaper still, but accounts and user data are the stated reason for this backend, the search design uses Postgres features, and a later migration would cost more than $4 a month saves.

#### Self-hosted testing

Until the move to Fly.io before public release, the maintainer runs the server on their own machine or home server.

- **One image plus Postgres.** The server runs from a single container image, with Postgres beside it, through Docker Compose. The same image is what Fly.io will run.
- **Reached through a Cloudflare Tunnel** on a non-production hostname, suggested `api-dev.deckboxtcg.app`. The host opens no public port. Test builds are built against that hostname.
- **The admin page stays behind Cloudflare Access,** on its own non-production hostname, with the same server-side check.
- **A separate non-production configuration:** its own database, App Check in monitor-only mode or with debug tokens, and alert destinations of its own.
- **The same credit ledger and Scrydex overage cap are in force,** because the test deployment uses the real key and spends real credits. Only one deployment runs the scheduler against a given key at a time; when Fly.io takes over, the self-hosted scheduler is paused first.
- **Backups are the maintainer's** in this phase: a nightly dump is enough, since the catalog can be rebuilt and snapshots are not yet relied on.

**Cloudflare** provides DNS and TLS for `api.deckboxtcg.app` and `admin.deckboxtcg.app`, rate-limit rules, Access for the admin page and the origin lock-down. Edge caching stays off, so no response is served without App Check verification.

**The old Ktor template** on `origin/dh/ktor-template` is not reused: it is 2023 generator output with sample schemas and a kotlin-inject component that Phase 1 removes.

### Build and Gradle

A JVM server in the app's build would otherwise make the server's image build configure every Android and iOS module and need the Android SDK.

- A settings switch (`-Pdeckbox.serverOnly=true`) includes only `:backend:*` and the build logic. Under it, the convention plugin configures only the JVM target of the two shared modules.
- The server's image build and the backend CI workflow use the switch.
- The backend workflow's path filter covers `backend/**`, `gradle/libs.versions.toml` and `gradle/build-logic/**`.
- Backend modules are created after Phase 1 reaches Kotlin 2.5 and Metro (#407).

### Client side

| Module | Contents |
|---|---|
| `:data:network:api` | `CatalogApi`; every call returns `Result<T>` of wire types. `AttestationTokenProvider`. `ScrydexCredentialStore`, `ScrydexCredentials` and `DirectModeUsage`, so settings UI can use them without linking direct mode *(amendment 1, A4)*. `NoDirectModeUsage`, which does nothing, for builds without direct mode *(amendment 5, A1)*. |
| `:data:network:impl` | `BackendCatalogApi` (Ktor client for `/v1`, App Check header, credentials from the current session) |
| `:data:network:direct` | `DirectCatalogApi` over `:backend:scrydex`, and the implementations of `ScrydexCredentialStore` (desktop, over `:infra:secrets`; debug builds, over developer Gradle properties) and `DirectModeUsage`. Linked into desktop and Android debug builds only. |
| `:infra:secrets` *(amendment 1, A4)* | `SecretStore`: the operating system's credential store on desktop, with a this-run-only fallback. Desktop only. Specified in design 0005. |
| `:data:network:test` | `FakeCatalogApi` and JSON fixtures |

The backend URL is a Gradle property written into `BuildConfig`. A build-logic check fails any release build in which a developer Scrydex key property is set.

**Local development.**

| Mode | How | Needs a key |
|---|---|---|
| Fixtures | `FakeCatalogApi` or ktor-client-mock with checked-in JSON. CI uses only this. | No |
| Local backend | The server run from Gradle against a local Postgres seeded from fixture pages, sync disabled | No |
| Direct | Developer key and team id as Gradle properties (debug only), or entered in desktop settings | Yes |

Fixtures are small recorded Scrydex pages per game and language, which can be checked in only once Scrydex allows it *(amendment 7)*, including awkward cases: a missing `low`, graded rows, a raw-only response, Japanese cards with and without translations, multi-face Magic cards.

### Operations

| Concern | Approach |
|---|---|
| Build and test | The path-filtered workflow builds the backend modules and runs unit tests, plus integration tests against a throwaway Postgres with Scrydex mocked from fixtures |
| Deploy | On merge to `modern`, an image tagged with the commit is deployed behind a GitHub environment that needs the maintainer's approval. Dependency-update PRs cannot deploy by themselves. |
| Migrations | Run by the platform's release step before the new version starts. Additive first, destructive only in a later release, so the previous image always runs against the current schema. |
| Rollback | Redeploy the previous image tag: one documented command |
| Kill switch | The `stored-only` mode on the admin page. Last resort: revoke the key in Scrydex's dashboard. |
| Secrets | Scrydex key and team id, database credentials and the origin header secret, as platform secrets. Rotation procedures are written down and shown on the admin page. |
| Alerts | To the maintainer by a private Discord webhook, email, or both (the destinations are settings). Sent for: cycle credits at 50%, 80% and 100% of budget; `CREDIT_CAP_HIT`; ledger drift; no successful sync for 24 hours; a bundled option list missing a value. Each alert links to the admin page. |
| External checks | A dead machine cannot send its own alert. An uptime monitor outside the host requests `/healthz`, and the scheduler pings a dead-man check after each successful run; both notify the same destinations. |
| Backups | The managed daily backup. There is no point-in-time restore on the recommended plan. The catalog can be rebuilt from Scrydex at the cost of the backfill; snapshots cannot, so they depend on the daily backup. |
| Bad data | Re-map from the stored raw pages, or mark pages for re-fetch, from the admin page. Neither needs a deploy. |

## What design 0001 takes from this document

Every row of the review's cross-document table, with the single place it is now decided.

| Topic | Decided here | Design 0001 |
|---|---|---|
| DTOs and endpoint | Own contract and wire types; two `CatalogApi` implementations | Maps wire types to domain and database. No Scrydex DTOs, no `CatalogEndpoint`. |
| Where search runs | Server-side SQL in backend mode; Scrydex `q` in direct mode | Search is online in both; the app builds a `CardQuery` |
| Where `CardQuery` lives | `:backend:contract` | Uses it from there |
| Freshness | The table under [App-facing API](#app-facing-api) | Refers to it |
| Price age, next refresh | `pricesFetchedAt` and `nextPriceRefreshNotBefore` per variant, in the body *(amendment 3, A1)* | Stores both per variant |
| Stale label | After 48 hours | Refers to it |
| Graded rows | Separate `rawPrices` and `gradedPrices`; absent never overwrites | Stores them separately |
| Bulk loading | `cards/batch` and `prices/batch`; direct-mode equivalents in the table above | One `refresh(keys)` call over `CatalogApi` |
| Keys and language | `{lang}` in every route; ids looked up within game and language | Builds its key from game, language, id |
| Filter options | Bundled in the search schema in `:backend:contract`; no route | Game modules add presentation only; no observed-values table |
| "Evolves into" | Dropped | Dropped |
| Page size and paging fields | 100; `PageDto` | Stores `totalCount` and `nextPage` |
| One Piece expansion contents | The game's spec in `:backend:scrydex` chooses the sync request | Calls the expansion-cards route |
| Japanese canonicalisation | The Scrydex mapper | Consumes `nameEn` and canonical attributes |

## Alternatives considered

- **Key compiled into the app.** Rejected by decision in #388.
- **TypeScript Worker (revision 1).** Superseded by the decision for a Kotlin backend that can grow into accounts.
- **Demand-filled cache on the Ktor server.** Cannot answer search without forwarding it, and forwarded search is unbounded spend. It remains the fallback shape if Scrydex permits a cache but not a synced copy.
- **Mirroring Scrydex's JSON.** One set of DTOs, but the server would have to accept Scrydex's query language, and a released app would break when Scrydex's JSON changes.
- **Sharing the app's domain `Card` as the wire type.** Least code. Rejected by decision: released apps cannot be updated in step with the server.
- **`jsonb` path queries or per-game columns for search.** Rejected for the facet table, which needs no per-game schema.
- **A `filters` route, or observed filter values.** Rejected for bundled lists, by decision.
- **Direct mode on mobile.** Would put a paid Scrydex plan in front of every user; ruled out with store-only distribution.
- **Operating by command line only.** Rejected: the maintainer asked for a web page that makes acting on an alert fast.

## Open questions

No design questions remain open. Two were resolved by the maintainer on 2026-12-29 and are recorded under [Changes in this revision](#changes-in-this-revision): the official public release waits for Scrydex's written confirmation, and hosting is Fly.io for release with a self-hosted server for testing until then.

**Actions for the maintainer** (not design questions):

1. Obtain a Scrydex account, team id and key.
2. Set the overage cap in Scrydex's dashboard to its minimum.
3. Send the ten questions under [Scrydex's terms](#scrydexs-terms) and ask for the answer in writing.

Technical, settled in the spike: everything in Appendix C.

## Rollout

Design 0001's Phase 3 builds the app's new data layer as unused modules and then switches every feature over in one change, with 2027-03-01 as the target.

1. **Key, cap and questions.** The maintainer obtains a key, sets the overage cap and sends the questions.
2. **Verification spike.** A script works through Appendix C in well under 100 credits and records real responses as the first fixtures. They are kept outside the repository until Scrydex answers *(amendment 7)*. Both designs are updated with the results.
3. **Contract, Scrydex module and direct mode first.** `:backend:contract`, `:backend:scrydex` and `DirectCatalogApi`. This alone gives the app Scrydex data on desktop and in debug builds, and protects the cutoff. Needs Phase 1 at #407.
4. **Server, in parallel with step 3 once the contract exists.** Sync, ledger, admin page, read routes, snapshots, App Check in monitor-only mode. **Self-hosted test deployment first** (see [Self-hosted testing](#self-hosted-testing)), with the admin page behind Access and the backfill run there. **Moved to Fly.io before public release.**
5. **Switch-over.** The app's features move to the new data layer in one change. Mobile binds the backend.
6. **Public mobile release.** Waits for Scrydex's written confirmation (decided). Private and tester builds may use the backend before then. Desktop ships when direct mode is complete.
7. **More games.** Each adds a mapper, a search schema and a backfill. The plan is revisited before Magic.
8. **Later.** Price-history route, sold listings, image identification; accounts, entitlements and monetization under design 0003.

---

## Appendix A: Credit arithmetic

*(Amendment 7, A7.)* Counts measured on 2027-01-02, one credit per page of 100. They replace assumed figures of 150,000 cards and 2,100 pages.

| Game | Cards | Expansions | Pages by expansion | Pages by language |
|---|---|---|---|---|
| Pokémon (English) | 26,027 | 229 | 408 | 261 |
| of which Pocket, online only | about 4,450 | 26 | 63 | about 45 |
| Pokémon (Japanese) | 22,541 | 239 | 334 | 226 |
| Magic: The Gathering | 107,102 | 827 | not read | 1,072 |
| Lorcana | 3,463 | 27 | 55 | 35 |
| One Piece | 3,096 | 62 | 81 or more | 31 |
| Gundam | 1,151 | 28 | 34 | 12 |
| Riftbound | 1,406 | 6 | 17 | 15 |
| **Total** | **164,786** | | | **1,652** |

**Recent pages** (expansions released in the last 90 days), worked out from the release dates and sizes in the expansion lists for every day of 2025 and 2026:

| | Average | Most | On 2027-01-01 |
|---|---|---|---|
| English and Japanese | 17 | 32 | 10 |
| The same without Pocket | 10 | 21 | 6 |
| English only | 11 | 18 | 7 |

The assumed figure was 60.

**Starter allowance.** Budget 5,000; reserve 500; usable 4,500, or 150 a day. Daily ceiling: 2 × 5,000 ÷ 30 ≈ 333.

**Fixed daily costs.** Usage polls: 0. Expansion-list polls: 3 pages for each language.

**English and Japanese.** 150 − 6 = 144 a day for pages.

| | By language | By expansion, for comparison |
|---|---|---|
| Backfill | 487 ÷ 144 = 3.4 days | 742 ÷ 144 = 5.2 days |
| Cycle, 17 recent pages a day | 487 ÷ 127 = 3.8 days | 725 ÷ 127 = 5.7 days |
| Cycle, 32 recent pages a day | 487 ÷ 112 = 4.3 days | 710 ÷ 112 = 6.3 days |
| Every page daily, a month | 487 × 30 = 14,610. Over Starter | 742 × 30 = 22,260 |

The sequence by language also passes the recent cards, so all 487 pages count. Pocket is hidden ([Q3](0001-multi-game-card-model.md#amendment-7-q3)), and `-expansion.is_online_only:true` leaves 216 English pages, and 442 pages at 134 a day take 3.3 days. That clause together with `orderBy` is test 2. Until it passes, the sequence fetches all 487 pages and does not store the Pocket cards.

**English only, for comparison.** 150 − 3 = 147 a day. Backfill 261 ÷ 147 = 1.8 days; cycle 261 ÷ 136 = 1.9 days.

**Adding games on Starter.** Lorcana: backfill 35, or 5 pages a day weekly. Fits. Magic: backfill 1,072; weekly refresh 153 a day. Does not fit.

**Growth.** Budget 50,000; reserve 5,000; usable 45,000, or 1,500 a day.
- All six games daily: 1,652 × 30 = 49,560. Does not fit.
- Pokémon (487) plus the four small games (93) daily leaves about 900 a day for Magic's 1,072 pages, after about 20 for the expansion lists: 1.2 days a cycle. Fits.

**Plans** (https://scrydex.com/pricing)

| Plan | Price | Credits | Overage per credit |
|---|---|---|---|
| Starter | $29 | 5,000 | $0.006 |
| Growth | $99 | 50,000 | $0.002 |
| Professional | $399 | 250,000 | $0.0016 |

**Monthly cost**

| Stage | Scrydex | Hosting | Total |
|---|---|---|---|
| Launch: Pokémon, English and Japanese | $29 | about $11 | **about $40** |
| With Magic and the other games | $99 | about $45 to $60 (database on a larger plan) | **about $145 to $160** |

One credit per page was measured for Pokémon and for one priced page of each other game.

## Appendix B: Data flow

```
                        ┌────────────── backend (Ktor) ───────────────┐
Android / iOS           │                                             │
  App Check token ──▶ Cloudflare ──▶ /v1 API ──────▶ Postgres         │
                        │   (verify JWT,        ▲   catalog, facets,  │
Maintainer              │    rate limit)        │   prices, snapshots,│
  Cloudflare Access ──▶ │  admin page ──────────┤   raw pages, ledger,│
                        │                       │   settings, audit   │
                        │  scheduler ───────────┘                     │
                        │   claim page → debit → fetch ───────────────┼──▶ Scrydex
                        └─────────────────────────────────────────────┘        ▲
                                                                               │ overage cap
Desktop, Android debug                                                         │ (outer stop)
  user's own key ──▶ :backend:scrydex (same client and mapper) ────────────────┘
```

## Appendix C: To verify

*(Amendment 7, A13.)* Measured on 2027-01-02; the answers are in `docs/research/scrydex-live-verification.md` (PR #646). **Still open:** items 3 and 6 (only the dashboard shows them), 14, 16 and 17 (they need the server or a release), and parts of 15 (a page of raw JSON is about 30 kB compressed, so both Pokémon languages are 15 to 22 MB; mapped cards and snapshots need the server) and 18 (escaping `*`). The list is kept as it was asked.

<a id="still-to-be-tried"></a>**Tests still to be run**, 1 credit each. The others that this amendment first asked for were run in the findings' second round, and their results are in the text.

| # | Request | Decides | With |
|---|---|---|---|
| 1 | `!rarity:"Rare" OR !rarity:"Common"` | Whether several choices can be exact too | #429 |
| 2 | `/pokemon/v1/en/cards?q=-expansion.is_online_only:true&orderBy=expansion.release_date,expansion_sort_order,id` | Whether the clause and a third key work in the sequence by language | #447 |
| 3 | `name:"*Capone*Gang*"` on `/onepiece/v1/cards` | Whether a wildcard in the middle of a value can stand for a `"`. If so, the renderer writes `*` for each `"`, `*` and `\` instead of refusing the text | #429 |

The design is safe without them: until each is run, the app uses only forms that were seen to work.

First, because the design's numbers rest on them:

1. Credits charged for a 100-card page with `include=prices`, and for failed requests and the usage endpoint.
2. Whether Starter returns graded rows and trends.
3. The minimum overage cap, and the exact `403 CREDIT_CAP_HIT` response.
4. Real card, expansion and page counts per game and language.
5. Whether deep paging across a whole language is allowed.
6. Whether price webhooks can be subscribed to on the plan.

Contract and mapping:

7. Whether the priced expansion-cards request returns everything a single-card request does.
8. Paging key casing on list responses, and the error body format.
9. Language-scoped paths for Pokémon; language scoping and id uniqueness across languages for the other games.
10. Coverage of `translation.en` on Japanese cards, and whether its lists line up with the printed ones (design 0001, items 14 to 16).
11. Whether `q=id:(a OR b ...)` works, and its length limit.
12. Whether Scrydex can sort by price, and how it handles ranges on string fields. *(Amendment 4.)* Whether `orderBy` works on card search with a `-` prefix, for which fields, and where it puts cards with no value.
13. Usage endpoint field names (the docs show two spellings).

Hosting, database and access:

14. Whether trigram search behaves on Japanese text under the database's collation.
15. Size of a mapped card with full prices, a compressed raw page, and a day of snapshots.
16. Whether Cloudflare's plan in use allows the request-header rule for origin lock-down, and covers Access for the admin hostname.
17. Play Integrity quota use at the default token lifetime.

Search, added by amendment 4:

18. Whether a wildcard works at both ends of a value on `evolves_from`, with spaces in the value and in any letter case, and how a literal `*` is escaped.
19. Which subtypes and rarities real cards carry, to replace the bundled lists (#523).

Kept for design 0001: presence and shape of `legalities`; Gundam's expansions endpoint; the variant-name vocabulary per game; image sizes.

Answered since revision 2: Pokémon ids are compatible with pokemontcg.io's (FAQ). The Firebase Admin Java SDK (9.12.0 or later) verifies App Check tokens and offers beta replay protection.

## Appendix D: Responses to "should consider" items

| Item | Response |
|---|---|
| Scope for a first version | Adopted. See [First version](#first-version). The admin page is the one addition, by the maintainer's request. |
| What the user sees | Stated in [What Starter sustains](#what-starter-sustains) and under the freshness table. |
| Client polling | Adopted: `nextPriceRefreshNotBefore`. |
| Fewer pages | Added as a spike item, with its effect in Appendix A. |
| Catalog partition | Partitions are gone; expansion-list polls are a fixed daily cost in Appendix A. |
| Origin exposure | Adopted. See [Abuse protection](#abuse-protection), item 5. |
| Scraping | Stated plainly in item 4. |
| HTTP caching on `POST` | Stated: none; the app's database is the cache. |
| Gradle | Adopted: a server-only settings switch, path filters, and `:backend:scrydex` limited to JVM and Android. |
| Database size and migrations | Raw pages are kept compressed and only the latest per page. Sizing is a spike item. Migrations run in the release step. The lack of point-in-time restore is stated. |
| Operations | An external uptime check and a dead-man check are added. |
| App Check on the client | Stated as platform code behind a common interface. |
| Sequencing against 2027-03-01 | Adopted: direct mode is rollout step 3. |

## Appendix E: Sources

Scrydex, read 2026-12-29:

- https://scrydex.com/docs/getting-started/authentication
- https://scrydex.com/docs/getting-started/api-credits
- https://scrydex.com/docs/getting-started/rate-limits
- https://scrydex.com/docs/getting-started/best-practices
- https://scrydex.com/docs/getting-started/prices
- https://scrydex.com/docs/getting-started/webhooks
- https://scrydex.com/docs/pokemon/api-reference
- https://scrydex.com/pricing
- https://scrydex.com/faq
- https://scrydex.com/terms

Hosting, read from the pages 2026-12-29:

- https://fly.io/docs/about/pricing/ and https://fly.io/changelog/highly-available-managed-postgres-for-4-a-month/
- https://render.com/pricing
- https://railway.com/pricing and https://docs.railway.com/reference/pricing/plans
- https://www.hetzner.com/cloud
- https://neon.com/pricing
- https://cloud.google.com/run/pricing and https://cloud.google.com/sql/pricing
- https://www.oracle.com/cloud/free/

Attestation:

- https://firebase.google.com/docs/app-check/custom-resource-backend

## Appendix F: Wire types

Sketches, in `:backend:contract`. Names and nullability are settled against real responses in the spike.

**How Scrydex's answers are read** *(amendment 7, A10)*. These rules belong to the DTOs in `:backend:scrydex`. The wire types below stay as they are: `number` is never null, and `evolvesFrom` is a list.

| Received | Read as |
|---|---|
| `{"error": "text or code", "message"?}`, or for a 401 `{"error": {"message", "code"}}` | The HTTP status and the code. The text is not kept |
| `401` | Key or team id not accepted. Also the answer to a request without a key |
| `403` with `CREDIT_CAP_HIT`, `429` | As documented; neither has been seen. Every charged answer has `x-ratelimit-limit: 100`, `-remaining` and `-reset`; the client reads them only for a `429` |
| Lists: `page`, `page_size`, `count`, `total_count` | `PageDto`. Scrydex names no next page: `nextPage` is `page + 1` if `page × page_size < total_count`, and otherwise null, so the app never pays for a page past the end. A `page_size` above 100 is cut to 100 |
| `null` where a list is expected | An empty list, also for `prices` in an answer to `include=prices` |
| Pokémon's `number`, `evolves_from`, `converted_retreat_cost`, stats | Design 0001, Appendix A |
| `mid`, `high`, `source_currency`, `marketplaces` | Not read |

```kotlin
@Serializable data class PageDto<T>(
  val items: List<T>, val page: Int, val pageSize: Int,
  val count: Int, val totalCount: Int, val nextPage: Int?,
)

@Serializable data class CardDto(
  val id: String, val game: String, val language: String,
  val name: String, val nameEn: String?,
  val number: String, val printedNumber: String?, val sortOrder: Int?,
  val rarity: String?, val rarityCode: String?, val artist: String?,
  val rules: List<String>,
  val images: List<ImageDto>,                 // type, small, medium, large
  val expansion: ExpansionRefDto,             // id, name, nameEn, code
  val legalities: Map<String, String> = emptyMap(),
  val variants: List<VariantDto>,
  val attributes: CardAttributesDto,          // sealed, discriminator "game", Unknown fallback
  val canonicalIncomplete: Boolean = false,
  val updatedAt: Instant,
)

@Serializable data class ExpansionRefDto(       // amendment 2, E1
  val id: String, val name: String,
  val nameEn: String? = null, val code: String? = null,
)

@Serializable data class VariantDto(
  val name: String,
  val images: List<ImageDto> = emptyList(),
  val attributes: VariantAttributesDto = VariantAttributesDto(),  // printings, borderColor
  val rawPrices: List<RawPriceDto>? = null,       // null = not included
  val gradedPrices: List<GradedPriceDto>? = null, // null = not included
  val pricesFetchedAt: Instant? = null,           // present whenever rawPrices is
  val nextPriceRefreshNotBefore: Instant? = null, // sent with pricesFetchedAt (amendment 3, A1)
)

@Serializable data class RawPriceDto(
  val condition: String, val low: Double?, val market: Double?, val currency: String,
  val isPerfect: Boolean = false, val isSigned: Boolean = false, val isError: Boolean = false,
  val trends: TrendsDto? = null,
)

@Serializable data class GradedPriceDto(
  val company: String, val grade: String,
  val low: Double?, val mid: Double?, val high: Double?, val market: Double?, val currency: String,
  val isPerfect: Boolean = false, val isSigned: Boolean = false, val isError: Boolean = false,
  val trends: TrendsDto? = null,
)

@Serializable data class TrendsDto(             // amendment 2, E1; every window and number is optional
  val days1: TrendDto? = null, val days7: TrendDto? = null, val days14: TrendDto? = null,
  val days30: TrendDto? = null, val days90: TrendDto? = null, val days180: TrendDto? = null,
)
@Serializable data class TrendDto(val priceChange: Double? = null, val percentChange: Double? = null)

@Serializable data class ExpansionDto(
  val id: String, val game: String, val language: String,
  val name: String, val nameEn: String?, val code: String?,
  val series: String?, val type: String?,
  val total: Int?, val printedTotal: Int?, val releaseDate: LocalDate?,
  val logo: String?, val symbol: String?, val isOnlineOnly: Boolean = false,
  val attributes: JsonObject = JsonObject(emptyMap()),
  val updatedAt: Instant,
)

// Amendment 3, E2: the config, batch and price responses.
@Serializable data class ConfigDto(
  val games: List<GameConfigDto>,
  val minimumAppVersion: Int? = null,             // version code, for the platform that asked
)
@Serializable data class GameConfigDto(
  val game: String, val languages: List<String>,
  val hasGradedPrices: Boolean = false, val hasPriceTrends: Boolean = false,
)
@Serializable data class BatchRequestDto(val ids: List<String>)    // both batch routes; at most 100
@Serializable data class CardBatchDto(val items: List<CardDto>, val missing: List<String> = emptyList())
@Serializable data class PricesDto(               // expansion prices and the price batch
  val cards: Map<String, Map<String, VariantPricesDto>>,           // by card id, then variant name
  val missing: List<String> = emptyList(),        // price batch only
)
@Serializable data class VariantPricesDto(        // the price fields of VariantDto, with the same rules
  val rawPrices: List<RawPriceDto>? = null, val gradedPrices: List<GradedPriceDto>? = null,
  val pricesFetchedAt: Instant? = null, val nextPriceRefreshNotBefore: Instant? = null,
)

@Serializable data class CardQuery(
  val text: TextMatch? = null,
  val clauses: List<Clause> = emptyList(),
  val sort: Sort = Sort.Release,
  val descending: Boolean? = null,                // null = sort.descendingByDefault (amendment 4, A3)
  val page: Int = 1,
)

// Amendment 4, E1. On the wire a clause has a "type" discriminator.
@Serializable sealed interface Clause {
  @SerialName("anyOf") data class AnyOf(val field: String, val values: List<String>) : Clause
  @SerialName("range") data class Range(val field: String, val min: Double? = null, val max: Double? = null) : Clause
  @SerialName("equals") data class Equals(val field: String, val value: String) : Clause
  @SerialName("contains") data class Contains(val field: String, val value: String) : Clause  // amendment 4, A2
  @SerialName("not") data class Not(val clause: Clause) : Clause
}

@Serializable enum class Sort(val descendingByDefault: Boolean) {  // the flag is amendment 4, A3; it is not sent
  @SerialName("release") Release(true),           // newest first
  @SerialName("name") Name(false),                // A to Z
  @SerialName("number") Number(false),            // ascending
  @SerialName("price") Price(true),               // highest first
}

// One per game, as data:
data class SearchSchema(val game: String, val fields: List<SearchField>)
data class SearchField(
  val id: String, val kind: FieldKind, val operators: Set<Operator>,
  val numeric: Boolean = false, val options: List<String> = emptyList(),  // bundled
  val min: Double? = null, val max: Double? = null,  // range fields; null = no stated bound (amendment 4, A1)
)
enum class Operator { AnyOf, Range, Equals, Contains, Not }          // Contains is amendment 4, A2
```

**Why these shapes** *(amendment 4)*. `min` and `max` have the type of `Clause.Range`'s bounds, so a control's value needs no conversion. `descending` sits beside `sort` and is nullable because its default depends on the sort: with a plain Boolean, a copy of a query with only the sort changed would keep the direction of the old sort. A null is left out of the JSON, so a query in default order is written as before.

Per-game `CardAttributesDto` classes carry the same fields as design 0001's Appendix A, with stats as `StatDto(raw, value)`. For Pokémon that includes `native` and `translation` and their nested types *(amendment 2)*, but not `canonicalIncomplete`, which is only on `CardDto` *(amendment 3, E1)*.
