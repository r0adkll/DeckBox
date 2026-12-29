# Design 0002: Scrydex access and proxy backend

## Status

**Draft, awaiting review.** Tracking issue: #388. Written 2026-12-29.

Nothing here has been tested against the live Scrydex API, because the project has no Scrydex key yet. Statements about Scrydex come from its public docs as read on 2026-12-29; statements marked *unverified* need a live check (see [Appendix C](#appendix-c-to-verify-with-a-live-key)).

## Context

DeckBox is moving its data source from pokemontcg.io to [Scrydex](https://scrydex.com/docs). Three facts about Scrydex shape how the app can reach it:

- **It is paid and metered.** The cheapest listed plan is $29/month for 5,000 credits. Most requests cost 1 credit, price history costs 3, image identification costs 5.
- **Overage is billed, not blocked.** When credits run out, requests keep working and the extra is charged at the start of the next cycle. A leaked key or a runaway client costs money.
- **Keys must not ship in clients.** The auth docs say not to expose the key in client-side code. Every request needs both `X-Api-Key` and `X-Team-ID`.

Today the app compiles a pokemontcg.io key into the binary and has no backend. The maintainer has decided (#388) that a small caching proxy backend will hold the Scrydex key and that no key ships in the app. This document decides what that proxy is, where it runs, what it costs, and how the app talks to it.

Design 0001 (multi-game card model) defines the app's domain model and database. This document stops at the network boundary: it covers how bytes get from Scrydex to the app's network DTOs.

## Goals and non-goals

**Goals**

- The Scrydex key never leaves the backend.
- Monthly spend has a hard ceiling that holds even under abuse.
- One person can run it: no servers to patch, no database to operate, near-zero attention in a normal month.
- Adding a game is a configuration change in the proxy, not new code.
- The app stays offline-first; the proxy is a data source, not a dependency for every screen.

**Non-goals**

- User accounts, deck sync or any user data on the backend. The proxy is stateless with respect to users.
- A public API. The proxy serves DeckBox builds only.
- Image identification (Scrydex Vision). It costs 5 credits per uncacheable call and needs its own design.
- Mirroring card images.

## Proposal

### Summary

Run a **demand-driven caching proxy on Cloudflare Workers** that mirrors an allow-listed subset of Scrydex's own paths and JSON. It fetches from Scrydex only when an app asks for something that is not in its cache, and a daily credit budget caps how many such fetches can happen. Card metadata and prices are requested separately, so that metadata can be cached for days and prices are fetched once per expansion per day for all users.

### Proxy shape

Three shapes were evaluated.

| | (a) Thin pass-through + edge cache | (b) Synced catalog | (c) Hybrid: demand-driven cache, prices by expansion |
|---|---|---|---|
| How it works | Forward any request, cache the response by URL | Backend copies the whole catalog and prices into its own store on a schedule; app reads only from that | Forward allow-listed requests; cache metadata long, cache prices per expansion for 24h |
| Scrydex credits | Unbounded: every distinct URL is a miss | Fixed and high: about 1,500/day for all six games (see [Appendix A](#appendix-a-credit-budget)) | Bounded by a daily budget; in practice only what users look at |
| Backend state | Cache only | A real database, a sync job, its own search | Cache plus one counter |
| App-facing contract | Scrydex's | Our own, including our own search | Scrydex's, restricted |
| Operational burden | Low | High | Low |
| Relation to Scrydex's terms | An open relay | A full copy of the dataset | On-demand, first-party cache |

**Recommendation: (c).** Shape (a) leaves spend unbounded, because free-text search and `include=prices` make the space of distinct URLs effectively infinite. Shape (b) is the most robust at scale, but it means building and operating a catalog database and a search engine, it spends the most credits from day one regardless of usage, and holding a full copy of the dataset sits closest to the "wholesale data source" wording in Scrydex's terms. Shape (c) keeps the backend to a few hundred lines while fixing (a)'s cost problem with two rules:

1. **Prices are never attached to search.** The proxy rejects `include=prices` on free-text search. The app gets prices through one canonical request per expansion page: `GET /<game>/v1/expansions/<id>/cards?include=prices&select=id,variants&page=N`. One credit prices up to 100 cards, and the cached result serves every user for 24 hours. (Whether `select` narrows nested variant data this way is *unverified*; if it does not, the request simply returns full cards and the rule still holds.)
2. **A daily credit budget is enforced in the proxy.** Each cache miss decrements a counter. When the day's budget is spent, the proxy serves cached data only, including stale entries, and returns `503` with `Retry-After` for anything it has never seen.

The worst case for rule 1 equals shape (b)'s steady state: every expansion page priced once a day. The typical case is far lower, because most old expansions are not viewed on a given day.

### App-facing API

**Mirror Scrydex's paths and JSON, behind an allow-list.** The proxy exposes the same `/<game>/v1/...` routes and returns Scrydex's response bodies unchanged.

Reasons:

- Client DTOs match Scrydex's documentation, so there is one contract to learn and one set of fixtures.
- A debug build can talk to Scrydex directly by swapping the base URL and adding two headers (see [Local development](#local-development)).
- If the proxy shape changes later, even to shape (b), the app does not have to.

The allow-list is what keeps mirroring from becoming an open relay:

| Rule | Detail |
|---|---|
| Routes | Only: expansions (list, get), cards in an expansion, card by id, card search, sealed (where documented), and later price history and listings. Vision and the account endpoints are never exposed. |
| Games | A configured list of slugs. Adding a game is one line. |
| Parameters | Only `q`, `page`, `select`, `orderBy`, `include`. Unknown parameters are rejected. `page_size` is forced to 100. `casing` is pinned by the proxy, not the client. |
| Canonicalisation | Parameters are sorted, `q` is trimmed and whitespace-collapsed, and the result is the cache key. `q` has a length limit. |
| `include` | `prices` is accepted only on the canonical expansion-cards request. `pop_reports` is deferred. |

The proxy adds a small namespace of its own, `/_deckbox/`, for health, session exchange (below) and a minimum-supported-app-version response.

### Caching rules

Scrydex's guidance is that prices change at most once a day and that metadata should be cached for a long time. Each cache entry has a *fresh-until* time and a much longer hard expiry, so stale data can be served when the budget is spent or Scrydex is failing.

| Response | Fresh for | Notes |
|---|---|---|
| Expansion list | 24 hours | New sets must appear promptly |
| Expansion by id | 7 days | |
| Cards in an expansion (metadata) | 7 days if released in the last 90 days, otherwise 30 days | Recent sets get corrections and new variants |
| Card by id (metadata) | 7 days | |
| Card search (metadata only) | 72 hours | |
| Prices for an expansion page | 24 hours | The only source of prices in the app |
| Price history (later phase) | 24 hours | 3 credits; fixed set of `days` values only |
| Sold listings (later phase) | 12 hours | Pokémon only |
| `404` | 1 hour | Stops repeated misses on bad ids |
| `429` and `5xx` from Scrydex | Not cached | Serve stale if present |

The proxy sets `Cache-Control` and an `ETag` on its responses, so the app can revalidate cheaply. On the app side the database from design 0001 remains the source of truth, with the same freshness windows applied before any network call.

**Webhooks.** Scrydex documents price-updated webhooks that list the expansion ids whose prices changed. They would let the proxy purge exactly those price entries and keep everything else longer. The docs are inconsistent about whether webhooks are available on standard plans, so version 1 is time-based only, and webhook-driven invalidation is a later optimisation that needs no app change.

**Images.** The app loads images straight from the URLs in the payload (`images.scrydex.com`), which cost no credits and need no key, and caches them with Coil's disk cache at a sensible cap (the current 5 GB cap goes away). URLs are never constructed by pattern, per Scrydex's warning. Mirroring images is out of scope; because the app only ever uses payload URLs, the proxy could rewrite them later without an app release.

### Hosting

| Option | Rough monthly cost | Burden | Notes |
|---|---|---|---|
| **Cloudflare Workers + KV** | $0 on the free plan (100,000 requests/day; KV 100,000 reads and 1,000 writes per day). $5 on Workers Paid (10 million requests, 10 million KV reads, 1 million KV writes per month) | Lowest: no servers, no cold starts, global, cron triggers and secrets built in | TypeScript, not Kotlin |
| Cloud Run + Ktor | $0 at this scale (free tier: 2 million requests, 240,000 vCPU-seconds per month) plus a cache store | Medium: container builds, JVM cold starts of several seconds after scale-to-zero, and a separate store is needed for the cache | Kotlin end to end |
| Fly.io + Ktor + SQLite volume | About $2 to $4 (shared-cpu-1x is listed at about $2.19 with 256 MB; a JVM realistically needs 512 MB) plus volume | Medium to high: an always-on VM, image updates, one region | Kotlin end to end; simplest mental model |
| Firebase or Supabase functions | $0 to low | Medium: cold starts, and a cache store is still needed | Only attractive if Firebase is adopted for other reasons |

**Recommendation: Cloudflare Workers with KV as the cache and a Durable Object (or a D1 row) for the daily credit counter.** The proxy is small enough that the language matters less than never having to operate it. Start on the free plan; the binding limit is 1,000 KV writes per day, which is one write per cache miss, so the move to the $5 plan comes at roughly the same time as the move off Scrydex's Starter plan. Durable Object availability on the free plan is *unverified*; D1's free tier (5 million rows read, 100,000 rows written per day) is a sufficient fallback.

The trade-off is a TypeScript component in a Kotlin project. If the maintainer would rather stay in Kotlin, Ktor on Fly.io is the fallback, at the price of running a VM.

**The old Ktor template** on `origin/dh/ktor-template` should not be reused. It is a 2023 generator output with sample routes and sample database schemas, built on the dependency-injection setup that Phase 1 removes. Nothing in it applies to a caching proxy.

### Cost

Arithmetic and assumptions are in [Appendix A](#appendix-a-credit-budget). In short:

| Stage | Scrydex plan | Daily credit budget | Hosting | Total per month |
|---|---|---|---|---|
| Launch: Pokémon only, small audience | Starter, $29 | 160 | $0 | **about $29** |
| Multi-game with real usage | Growth, $99 | 1,600 | $5 | **about $104** |

Growth's 50,000 credits happen to cover a full daily price refresh of all six games (about 45,000 credits a month under the appendix's catalog-size assumptions), so it is a natural ceiling for this design. Because the budget is enforced by the proxy, overage should be zero by construction; the plan is chosen by how often users hit the "budget spent" state, not by a bill.

### Abuse and cost protection

There are no user accounts, so protection is layered.

1. **Hard daily budget.** Described above. This is the backstop: the worst an attacker can do is use up the day's fresh fetches, which degrades freshness for everyone but costs nothing extra.
2. **Allow-list and canonicalisation.** Removes most ways to manufacture cache misses.
3. **App attestation, exchanged for a session token.** The app proves it is a genuine DeckBox build, then receives a short-lived signed token from `/_deckbox/session` and sends it as a bearer token.
   - Recommended mechanism: **Firebase App Check**, which wraps Play Integrity on Android and App Attest on iOS and yields a token the Worker can verify as a standard signed JWT. Verifying App Attest by hand in a Worker is considerably more code.
   - Exchanging for a session token (valid for a day or more) keeps Play Integrity usage well under its default quota of 10,000 requests per day.
   - Roll out in monitor-only mode, then enforce before the first public release.
4. **Per-client limits.** Per session token and per IP: a request rate limit, and a much tighter limit on cache *misses* (for example 30 per hour).
5. **Unattested tier.** Desktop builds, debug builds and any Android build without Play services cannot attest. They are served freely from cache but share a small slice of the daily budget for misses (for example 10%). A "bring your own Scrydex key" setting for desktop is a possible later addition.
6. **Spend monitoring.** An hourly cron trigger reads Scrydex's `GET /account/v1/usage`, compares it with the proxy's own counter, and posts an alert at 50%, 80% and 100% of the plan. If remaining credits reach zero the proxy switches to cache-only mode until the cycle resets. Scrydex's usage figures lag by 20 to 30 minutes, so the proxy's counter, not this endpoint, is what enforces the budget.

### Scrydex's terms

Scrydex's terms prohibit reselling or redistributing the service, or using it as a "substitute backend, proxy, or wholesale data source" for a competing product, without written permission.

How the recommended shape relates to that wording, stated as facts and not as a legal conclusion:

- The proxy serves only DeckBox's own apps, enforced by attestation, and has no public documentation or third-party access.
- It fetches on demand and caches, following Scrydex's own published caching guidance. It does not hold a bulk copy of the catalog.
- DeckBox is a deck-building app for end users, not a data API.
- This repository is public, so the proxy's source and its hostname will be visible.

Whether that satisfies the clause is Scrydex's call. **The maintainer should describe this architecture to Scrydex and get confirmation before launch**, and should read the terms directly, since this document relies on a summary of them.

### Client side

Module layout follows Campfire:

| Module | Contents |
|---|---|
| `:data:network:api` | `ScrydexApi` interface and network DTOs under `models`. Every call returns `Result<T>`. |
| `:data:network:impl` | `KtorScrydexApi`, the HTTP client module providing a qualified `@ScrydexClient`, session-token handling, `trySendRequest`. |
| `:data:network:test` | `FakeScrydexApi` and JSON fixtures. |

DTO rules, driven by what the docs show:

- Lenient JSON that ignores unknown keys.
- Every numeric price field nullable.
- Variant names as open strings, not an enum.
- Stats such as `hp`, `power` and `cost` as strings.
- Two date formats handled (`YYYY/MM/DD` and `YYYY-MM-DD`).
- Paging keys decoded tolerantly until the casing question in Appendix C is settled.

Mapping DTOs to the domain model belongs to design 0001.

**Configuration.** A Gradle property (`deckbox_api_url`) is written into `BuildConfig`, as Campfire does for its tokens. Release builds point at the production proxy. Debug builds default to the same proxy in the unattested tier, or use an App Check debug token.

#### Local development

Three modes, all possible because the proxy mirrors Scrydex's paths:

| Mode | How | When |
|---|---|---|
| Fixtures | `FakeScrydexApi` or ktor-client-mock with checked-in JSON | Tests and CI. CI never touches the network. |
| Local proxy | `wrangler dev`, with `deckbox_api_url` pointed at it | Working on the proxy itself |
| Direct | `scrydex_api_key` and `scrydex_team_id` Gradle properties; the debug client adds the two headers and uses Scrydex's base URL | Exploring the API |

Direct mode exists only in the debug build type. A build-logic check fails any release build in which those properties are set, so a key cannot reach a shipped binary.

**Fixtures** are small recorded Scrydex responses, a handful per game and endpoint, including awkward cases (missing `low`, Japanese cards with `translation`, multi-face Magic cards). The proxy's tests use the same files.

### Where the backend lives

In this repository, under `backend/proxy/`, as a standalone TypeScript project outside the Gradle build.

- One pull request can change the contract, fixtures and client together, which suits a single maintainer.
- A separate workflow, filtered to that path, runs lint and tests (Vitest with the Workers runtime) on pull requests and deploys with `wrangler deploy` on merge to `modern`.
- The Scrydex key, team id and session-signing secret are Wrangler secrets. GitHub holds only a scoped Cloudflare deploy token. Workflows from forks get no secrets and do not deploy.
- The source being public is acceptable: protection rests on the secrets and the budget, not on obscurity.

## Alternatives considered

- **Key compiled into the app.** Rejected by decision in #388: the key is extractable and overage is billed.
- **Shape (a), thin pass-through.** Rejected: unbounded credits.
- **Shape (b), synced catalog.** Rejected for now: highest cost and operational load, and the weakest position against the terms. It remains the upgrade path if the app outgrows demand-driven caching, and the mirrored contract means the app would not change.
- **Our own app-facing contract.** Rejected: a second contract to design, document and version, with no benefit while Scrydex's shape is adequate. It also removes direct mode.
- **Kotlin backend (Ktor on Fly.io or Cloud Run).** Viable, kept as the fallback. More to operate, and Cloud Run needs a separate cache store.
- **Hand-rolled attestation in place of App Check.** Avoids a Firebase dependency in the app, at the cost of implementing App Attest verification in the Worker. Worth revisiting only if Firebase is unwanted.
- **Mirroring images to object storage.** Cheap, and Scrydex recommends self-hosting, but it means redistributing copyrighted card images ourselves. Deferred.

## Open questions

For the maintainer:

1. **Language.** Is a TypeScript Worker acceptable, or is Kotlin end to end worth running a VM for?
2. **Budget.** Is about $29 a month at launch, rising to about $104 once several games have real usage, acceptable? What is the absolute ceiling?
3. **Firebase App Check.** Is a Firebase dependency in the app acceptable for attestation? Campfire keeps Firebase in an optional build module; the same approach would apply.
4. **Desktop.** Is the unattested tier (cache plus a small shared budget) acceptable for desktop, or should desktop require a user-supplied key?
5. **Domain.** Which hostname should the proxy use: a domain the maintainer controls, or the default `workers.dev` one?
6. **Scrydex.** A Scrydex account, team and key are needed before anything in Appendix C can be checked. Will the maintainer contact Scrydex about the terms?
7. **Cloudflare.** Is there an existing Cloudflare account to deploy into?

Technical, to be settled during implementation: everything in Appendix C.

## Rollout

1. **Account and verification spike.** Obtain a key. Run a scripted pass over Appendix C (well under 100 credits) and record real responses as the first fixtures. Update this document with the results.
2. **Proxy skeleton.** Allow-list, canonicalisation, KV cache with stale serving, credit counter and budget, usage cron and alerts. Deployed, unattested tier only, Pokémon only.
3. **Client module.** `:data:network` against fixtures, with direct mode for development. This is Phase 3 work and depends on design 0001.
4. **Attestation.** Session exchange in monitor-only mode, then enforced before the first public release.
5. **More games.** Add slugs to the allow-list as each game's client work lands. Revisit the plan when the budget is regularly exhausted.
6. **Later.** Webhook-driven invalidation, price history, sold listings, and a separate design for image identification.

---

## Appendix A: Credit budget

All catalog sizes are **assumptions** (order of magnitude, not taken from Scrydex) and must be replaced with real `totalCount` values in the verification spike.

| Game | Assumed cards | Pages of 100 |
|---|---|---|
| Pokémon (English) | 20,000 | 200 |
| Pokémon (Japanese) | 20,000 | 200 |
| Magic: The Gathering | 100,000 | 1,000 |
| Lorcana | 2,500 | 25 |
| One Piece | 5,000 | 50 |
| Gundam | 1,500 | 15 |
| Riftbound | 1,000 | 10 |
| **Total** | **150,000** | **1,500** |

Expansion pages are partly empty, so real page counts are higher than cards ÷ 100. For English Pokémon, about 170 expansions are assumed to make about 280 pages.

**Upper bound: every price refreshed every day**

- English Pokémon only: 280 pages × 30 days = 8,400 credits a month.
- All games: about 1,500 pages × 30 days = 45,000 credits a month, which fits Growth (50,000).

**Launch estimate: English Pokémon, small audience**

| Item | Assumption | Credits per month |
|---|---|---|
| Expansion list | 1 to 2 credits a day | 45 |
| Expansion card metadata | All 280 pages re-fetched about every 7 days (pessimistic; old sets are 30 days) | 280 × 4.3 ≈ 1,200 |
| Prices | 40% of pages viewed on a given day: 112 a day | 112 × 30 = 3,360 |
| Search | 50 distinct uncached queries a day | 50 × 30 = 1,500 |
| **Total** | | **about 6,100** |

That is about 1,100 over Starter's 5,000. Paying overage would cost 1,100 × $0.006 ≈ $6.60. The proposal is instead to cap the proxy at 160 credits a day (160 × 30 = 4,800), accept that some rarely viewed expansions show prices older than 24 hours on a busy day, and move to Growth when that becomes common.

**Later items, not in the launch budget**

- Price history: 3 credits per card and parameter set per day. 20 distinct cards a day = 60 credits a day = 1,800 a month. This alone would exhaust Starter alongside the rest, so it should arrive with or after the move to Growth.
- Webhooks: no credit cost is documented for receiving them. Each one would trigger re-fetching the named expansions' price pages, which the estimates above already cover.

**Plan thresholds** (from Scrydex's pricing page as read on 2026-12-29)

| Plan | Price | Credits | Per day | Overage per credit |
|---|---|---|---|---|
| Starter | $29 | 5,000 | 166 | $0.006 |
| Growth | $99 | 50,000 | 1,666 | $0.002 |
| Professional | $399 | 250,000 | 8,333 | $0.0016 |

## Appendix B: Request flow

```
app ── bearer session token ──▶ Worker
                                  │ 1. validate token, apply per-client limits
                                  │ 2. check route and parameters against allow-list
                                  │ 3. canonicalise → cache key
                                  │ 4. KV lookup
                                  │      fresh  → return
                                  │      stale  → return stale; refresh if budget allows
                                  │      absent → continue
                                  │ 5. take 1 (or 3) from the daily budget
                                  │      none left → 503 + Retry-After
                                  │ 6. fetch Scrydex with X-Api-Key and X-Team-ID
                                  │ 7. store with fresh-until and hard expiry; return
                                  ▼
                               Scrydex
```

## Appendix C: To verify with a live key

No key is available yet. None of the following has been checked.

Affecting this design directly:

1. Whether `select=id,variants` together with `include=prices` returns a narrowed payload.
2. Whether requests that return `404`, `429` or `5xx` consume credits.
3. Whether `GET /account/v1/usage` consumes a credit, and its real field names (the docs show both `remaining_credits` and `credits_remaining`).
4. Paging key casing on search responses (`pageSize`/`totalCount` versus snake case), and what `casing` does on search.
5. The error body format and any rate-limit headers on `429`.
6. Whether Scrydex responses carry `ETag` or `Last-Modified`.
7. Real catalog sizes per game, to replace Appendix A's assumptions.
8. Whether standard plans can register webhooks, and how.
9. Whether any free or development tier exists.

Affecting design 0001 more than this one, listed so they are not lost:

10. Presence and shape of `legalities` for Pokémon and Magic.
11. Whether Pokémon card ids match the ids pokemontcg.io used.
12. Whether Gundam `/expansions` and the undocumented `/sealed` routes for Lorcana, Magic and Gundam work.
13. Language scoping for games other than Pokémon.
14. Image pixel sizes.
15. Price history paging limits, lookback, and the shape of graded rows.
16. The full variant-name vocabulary per game.

## Appendix D: Sources

Scrydex (read 2026-12-29, not re-verified while writing this document):

- https://scrydex.com/docs/getting-started/authentication
- https://scrydex.com/docs/getting-started/api-credits
- https://scrydex.com/docs/getting-started/rate-limits
- https://scrydex.com/docs/getting-started/best-practices
- https://scrydex.com/docs/getting-started/prices
- https://scrydex.com/docs/getting-started/webhooks
- https://scrydex.com/pricing
- https://scrydex.com/terms

Hosting and attestation (checked 2026-12-29 through web search summaries; confirm on the pages before committing to a plan):

- https://developers.cloudflare.com/workers/platform/pricing/
- https://developers.cloudflare.com/kv/platform/pricing
- https://developers.cloudflare.com/d1/platform/pricing/
- https://cloud.google.com/run/pricing
- https://fly.io/pricing
- https://developer.android.com/google/play/integrity/setup
