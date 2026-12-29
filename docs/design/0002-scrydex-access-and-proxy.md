# Design 0002: Scrydex access and backend

## Status

**Draft, revision 2, awaiting maintainer approval.** Tracking issue: #388. First written 2026-12-29; revised the same day after the independent design review and the maintainer's later decisions.

Nothing here has been tested against the live Scrydex API, because the project has no Scrydex key yet. Statements about Scrydex come from its public docs and from the reviewer's reading of its pricing and terms pages on 2026-12-29. Hosting prices were checked through web search summaries, which disagreed with each other in places; they are ranges, not quotes. Items marked *unverified* are listed in [Appendix C](#appendix-c-to-verify).

## Changes since review

Maintainer decisions that changed the design:

| Decision | Effect |
|---|---|
| Kotlin Ktor server, as a real backend that can later carry accounts and deck sync | Replaces the TypeScript Worker. The backend gets its own database from day one. |
| Scrydex Starter ($29) now; Growth ($99) is a later, explicit decision | The budget section is rewritten around what Starter can really sustain. |
| Firebase App Check now; accounts through this backend are likely later | No session token. The App Check token is verified directly. An auth seam is reserved, matching the app's `UserScope`. |
| Desktop uses a user-supplied Scrydex key | There is no unattested tier. Desktop talks to Scrydex directly. |
| `api.deckboxtcg.app`, Cloudflare account available | Cloudflare sits in front for DNS, TLS and rate-limit rules. |
| Japanese Pokémon cards in the first release | Language is part of the contract, the sync plan and the credit arithmetic. |
| Collection entries are per variant, with optional condition and grade | The price contract serves every raw and graded price row for a card's variants, not one headline price. |
| Marketplace buy links are dropped | The backend does not source TCGPlayer or Cardmarket links. |
| Phase 3 builds the new data layer unused, then switches every feature at once | The backend has to be ready by that switch-over, not earlier. |
| The project will be monetized: an ad-supported free tier with limited access, and subscription tiers with more | Limits and fresh-fetch allowances are keyed by an entitlement tier. The design of accounts, entitlements and monetization is left to a later document (provisionally 0003). |
| The maintainer will obtain a key and ask Scrydex about the terms | Rollout waits for Scrydex's answer before anything public is deployed. |

How each "must fix" from the review is resolved:

| Review item | Resolution |
|---|---|
| 1. Launch budget exhausted daily; overage not zero | Ordinary client requests no longer spend credits. Only the server calls Scrydex, through one ledger, and the one client-triggered spend (an on-demand refresh) is capped by its own small partition. The daily allowance is derived from Scrydex's reported remaining credits and the days left in the cycle, with a reserve. See [Credit budget](#credit-budget). |
| 2. "Growth covers all six games daily" unsupported | Withdrawn. With the partial-page uplift applied to every game, a full daily refresh is about 63,000 credits a month, over Growth. See [Appendix A](#appendix-a-credit-arithmetic). |
| 3. Per-client limits unenforceable | Limits no longer guard the budget; the ledger does. They guard server load, bulk copying and a small on-demand allowance. The doc states what App Check does not provide, drops the session token, and says where limit state lives. See [Abuse protection](#abuse-protection). |
| 4. Cache-key space open | There is no client-controlled `select`, `orderBy`, alias or raw `q`. The app sends a structured query that the server validates against a per-game schema and answers from its own database. See [App-facing API](#app-facing-api). |
| 5. Terms section contradicts the design | Rewritten with both clauses quoted in full. No unattested access exists. Public deployment is gated on Scrydex's answer. See [Scrydex's terms](#scrydexs-terms). |
| 6. Miss path uncoordinated | There is no miss path. Sync jobs are deduplicated by a database row per page, and the ledger is a single transactional counter. |
| 7. Conflicts with design 0001 | Batch card and price routes, "evolves to" as a local query, one set of freshness rules, a price timestamp in every payload, and language in the contract. See [What this changes in design 0001](#what-this-changes-in-design-0001). |

Responses to the "should consider" items are in [Appendix D](#appendix-d-responses-to-should-consider-items).

## Context

DeckBox is moving its data source from pokemontcg.io to [Scrydex](https://scrydex.com/docs). Three facts about Scrydex shape how the app can reach it:

- **It is paid and metered.** Starter is $29/month for 5,000 credits. Most requests cost 1 credit, price history costs 3, image identification costs 5.
- **Overage is billed, not blocked.** When credits run out, requests keep working and the extra is charged at the start of the next cycle.
- **Keys must not ship in clients.** Every request needs both `X-Api-Key` and `X-Team-ID`, and the docs say not to expose the key in client-side code.

The maintainer has decided that a backend holds the key, and that the backend is a Kotlin Ktor service intended to grow beyond Scrydex access (accounts, server-side deck storage) later. This document decides what that service does for catalog and price data, where it runs, what it costs, and how the app talks to it. Design 0001 defines the app's domain model and database.

## Goals and non-goals

**Goals**

- The project's Scrydex key never leaves the backend.
- Scrydex spend cannot exceed the plan, whatever clients do.
- One person can run it, with a flat hosting bill.
- Adding a game is configuration plus that game's mapper, not a new service.
- The app stays offline-first; its own database remains the source of truth for what it shows.
- Nothing in the first version blocks adding accounts and user data later.
- Access limits hang off an entitlement tier, so paid tiers can be added without reworking the budget or the API.

**Non-goals**

- Designing accounts, entitlements, subscriptions, billing, ads, deck sync or any user data. Only the seams are reserved; see [Monetization (future)](#monetization-future).
- A public API. The backend serves attested DeckBox builds only.
- Image identification (Scrydex Vision), price history and sold listings. They are later additions with their own budget lines.
- Marketplace buy links. Scrydex does not provide them and the maintainer has dropped them.
- Mirroring card images.

## Proposal

### Summary

Run a **Ktor server with a Postgres database that keeps a synced copy of the catalog and current prices** for the games DeckBox supports. A single scheduler inside the server is the only code that calls Scrydex, and every call passes through one credit ledger. The app talks to the backend through **DeckBox's own versioned API**, whose ordinary requests are answered from Postgres and never cost a credit. Price freshness, not availability, is what the credit budget limits: popular and recent expansions are refreshed daily, the long tail less often.

### Backend shape

The review asked for the shapes to be re-evaluated now that the backend has a durable store.

| | (a) Pass-through + cache | (b) Synced catalog | (c) Hybrid: demand-driven cache |
|---|---|---|---|
| Who spends credits | Any client request that misses | Only the server's scheduler | Client requests that miss, up to a budget |
| What a spent budget means | Bills | Older prices on rarely viewed sets | Errors for uncached requests |
| Search | Forwarded; key space unbounded | Answered locally; free | Forwarded; key space unbounded |
| Abuse can cost money | Yes | No | No, but it can deny service to everyone |
| Backend work | Small | Sync job, schema, search over our own data | Medium |

**Recommendation: (b), with prices refreshed in demand order.** Revision 1 chose (c) because (b) needed a database and its own search, which was too much for a stateless edge function. Both objections are gone: the backend now has Postgres regardless, and design 0001 already defines a structured card query, so the server needs a translator from that structure to SQL, not a parser for Scrydex's query language.

What (b) buys:

- **Reading costs nothing.** Browsing, search, decks and prices are served from stored data. No read request reaches Scrydex.
- **The hard budget is enforced in one place.** The only client-triggered spend is an explicit on-demand refresh, which draws on a small partition of the same ledger and on the caller's tier allowance.
- **Credits do not grow with users.** Cost depends on catalog size and how fresh prices should be, plus whatever on-demand allowance the tiers are given.
- **The app never sees "budget spent" when reading.** Every read is answered; some prices are older.

What it costs: a one-time backfill per game, a sync job to maintain, and a full copy of the supported games' data on our server, which sharpens the question for Scrydex (see [Scrydex's terms](#scrydexs-terms)).

### How sync works

1. **Backfill.** For each game and language, page through every expansion with `GET /<game>/v1/[<lang>/]expansions/<id>/cards?include=prices&page=N&page_size=100`. This one request returns card metadata and prices together, so there is no separate metadata fetch.
2. **Raw pages are stored.** Each response body is kept as fetched, alongside the mapped rows. A mapper fix or a new field is applied by re-mapping stored pages, with no credits spent.
3. **Expansion lists** are polled once a day per game and language to discover new sets.
4. **Price refresh** re-fetches pages in priority order until the day's allowance is used. Because the same request carries metadata, corrections arrive with it.
5. **Deduplication.** Each page is a row with a status and a lease. A job claims a row in a transaction before fetching, so a page cannot be fetched twice concurrently.

Priority for refresh is the sum of three things: how recently the expansion was released, how many distinct clients asked for it in the last 7 days, and how old its prices are. Age guarantees that every page is eventually refreshed, so demand can reorder the queue but never starve the tail.

Webhooks are treated as unavailable: Scrydex's pricing page lists them only under Enterprise. If Scrydex grants them, a price-updated webhook simply raises the priority of the named expansions.

### Credit budget

Arithmetic and assumptions are in [Appendix A](#appendix-a-credit-arithmetic). Catalog sizes are assumptions until a key is available.

**One ledger.** A row per billing cycle in Postgres holds the credits the backend believes remain. Every Scrydex call takes its cost from the ledger in the same transaction that claims the work; if the take fails, the call is not made. A request that fails is still counted until it is known whether Scrydex charges for failures.

**The allowance follows Scrydex's own count.** A few times a day the server reads `GET /account/v1/usage` and resets the ledger to Scrydex's reported remaining credits, minus a reserve of 10% of the plan. The daily allowance is the result divided by the days left in the cycle. Anything that spends outside the ledger (development against the same key, a charged usage poll) is therefore absorbed at the next reconcile instead of becoming overage. The allowance is released hourly, not all at midnight.

**Partitions on Starter** (about 150 credits a day after the reserve):

| Partition | Per day | Used for |
|---|---|---|
| Catalog | 10 | Expansion lists for each game and language; first fetch of newly released sets |
| Price refresh | 125 | Re-fetching expansion pages in priority order |
| Interactive | 10 | On-demand refreshes requested by clients, within their tier's allowance. Later also price history. |
| Reconcile | 4 | Usage polls, counted as if each costs a credit |

A partition cannot borrow from another during the day. Unspent credits roll into price refresh in the last hours of the day.

**What Starter sustains,** under the assumed catalog sizes:

- English and Japanese Pokémon, about 560 pages. The backfill costs about 560 credits once, which is four days of allowance and should be done before launch.
- Prices on recent and popular expansions refreshed daily, and on everything else about once every 8 days.
- A small game such as Lorcana (about 35 pages) in addition.

**What Starter does not sustain:**

- Every Pokémon price refreshed daily. That is about 16,800 credits a month.
- Long-tail prices fresher than about a week. A 3-day cycle needs about 6,800 credits a month.
- Magic: The Gathering. Its backfill alone is about 1,400 credits, and a weekly refresh is about 200 a day.
- Price history at any volume. At 3 credits a request, ten cards a day is 900 a month.

**Entitlement tiers.** Every request carries an entitlement tier, resolved in the auth seam (see [Abuse protection](#abuse-protection)). A tier is a named set of limits held in server configuration:

| Limit | What it controls |
|---|---|
| Request rate | Requests per minute and per day against stored data |
| Fresh-fetch allowance | On-demand refreshes per day, each costing credits from the interactive partition |
| Feature access | Later, credit-costing features such as price history and image identification |

The first version defines one tier, `anonymous`, which is also the model for a free tier: cache-first, with a small fresh-fetch allowance (one on-demand refresh per client per day to start). Paid tiers would be further rows in the same table with larger allowances, and the interactive partition would be sized to match. What the tiers are, what they cost and how a client proves one are left to design 0003.

Two limits on what this achieves today:

- Whatever the tiers allow, total on-demand spend cannot exceed the interactive partition, because it goes through the ledger.
- For anonymous clients the per-client allowance is approximate. App Check identifies the app, not the device, so it is counted per IP address. Reliable per-user allowances need accounts.

So the move to Growth is forced by adding Magic, by wanting week-old prices to be fresher, or by adding price history, whichever comes first. Growth in turn does not cover all six games daily; it covers Pokémon and the four small games daily with Magic about every two days.

### App-facing API

**DeckBox's own versioned contract, not a mirror of Scrydex's.** Revision 1 mirrored Scrydex's paths and JSON so that a stateless proxy needed no model of its own. With a synced catalog the server must map Scrydex's payloads into its own rows anyway, and mirroring would mean re-implementing Scrydex's query language on top of them. A contract of our own lets the server accept only requests it can validate, and lets the contract types be Kotlin classes shared by server and app.

All routes are under `/v1`. Everything except the refresh route is answered from Postgres.

| Route | Purpose |
|---|---|
| `GET /v1/config` | Supported games and languages, minimum supported app version |
| `GET /v1/{game}/expansions?language=` | Expansion list |
| `GET /v1/{game}/expansions/{id}` | One expansion |
| `GET /v1/{game}/expansions/{id}/cards?page=` | Cards in an expansion, with raw prices |
| `GET /v1/{game}/cards/{id}` | One card, with raw and graded prices |
| `POST /v1/{game}/cards/batch` | Up to 100 cards by id, for decks and collections |
| `POST /v1/{game}/cards/search` | Structured query: filters, sort, page |
| `GET /v1/{game}/filters?language=` | The values each filter can take (rarities, subtypes, types), computed from the catalog |
| `POST /v1/{game}/prices/batch` | Prices only, for up to 100 card ids; `graded` flag |
| `GET /v1/{game}/expansions/{id}/prices` | Prices only, for a whole expansion; `graded` flag |
| `POST /v1/{game}/expansions/{id}/prices/refresh` | Ask for this expansion's prices to be re-fetched now. Costs credits; subject to the tier's fresh-fetch allowance and the interactive partition. Refused with `429` when either is spent, and a no-op if the stored prices are under 24 hours old. |
| `GET /healthz` | Liveness, unauthenticated |

Rules that close the request space the review identified:

- **No raw query strings.** Search takes a JSON body of filters, each naming a field from that game's published schema, an operator and a value. Unknown fields, operators or sort keys are rejected with `400`.
- **No field selection.** Each route returns one fixed shape. The only option is the boolean `graded` flag on price routes.
- **Bounded paging.** Page size is fixed per route. A page past the end returns an empty page, not an error, and costs one indexed query.
- **Language is explicit.** `language` is `en` or `ja` for Pokémon. A card or expansion id belongs to exactly one language, and Japanese ids keep Scrydex's `_ja` form.
- **Unknown ids are cheap.** A made-up id is a primary-key lookup that returns `404`. Nothing is fetched or stored.

**Prices keep every row Scrydex returns.** The collection design needs a value for a specific variant in a specific condition or grade, so the backend stores and serves the full set, per variant:

| Field | Raw row | Graded row |
|---|---|---|
| `type` | `raw` | `graded` |
| Key | `condition` (NM, LP, MP, HP, DM) | `company` and `grade` |
| Flags | `isPerfect`, `isSigned`, `isError` | same |
| Values | `low`, `market` | `low`, `mid`, `high`, `market` |
| `currency` | USD, or JPY for Japanese cards | same |
| `trends` | 1, 7, 14, 30, 90 and 180 days | same |
| `fetchedAt` | When the backend received the row from Scrydex | same |

Every value is nullable. List routes carry raw rows only, to keep pages small; graded rows come with the single-card route and with the price routes when `graded=true`.

**Timestamps in the body.** The app shows price age from `fetchedAt`, never from its own fetch time. Card and expansion payloads carry `updatedAt`.

**Freshness, stated once for both designs.** The server sets `Cache-Control` and `ETag`. The app treats card and expansion metadata as fresh for 7 days and search results for 24 hours. It asks for prices again when `fetchedAt` is more than 24 hours old, at most once per expansion per hour, and labels any price older than 48 hours with its date.

**Versioning.** Changes within `/v1` are additive. The app sends its platform and version in a header, and `/v1/config` lets the server ask old builds to update.

### What this changes in design 0001

| Topic | Change |
|---|---|
| Network DTOs | The app's DTOs are DeckBox contract types, strict and normalised. Scrydex's quirks (numbers as strings, two date formats, mixed casing) are handled once, in a shared mapper. |
| Loading decks | Cards are loaded with the batch route: one request per 100 cards, no credits. The 60-requests-per-deck problem is gone. |
| "Evolves to" | A search with an `evolvesFrom` filter, answered locally. |
| Filter option lists | `GET /v1/{game}/filters` replaces the pokemontcg.io `/rarities` and `/subtypes` endpoints, which Scrydex does not have. |
| Per-card price tracking | Works as 0001 describes: prices can be requested by card id or by expansion. |
| Collection value | Raw-by-condition and graded rows are available per variant, matching collection entries keyed by variant with optional condition and grade. |
| Search freshness | 24 hours, as 0001 says. The 72-hour figure in revision 1 is withdrawn. |
| Language | `CardQuery.languageCode` maps to the `language` parameter. |
| Buy links | None in the contract. |

### Abuse protection

Because reads cannot spend credits and on-demand refreshes are capped by the ledger, protection is about two smaller things: keeping the server responsive, and not handing the dataset to anyone who asks.

1. **Firebase App Check, verified directly.** Android uses Play Integrity and iOS uses App Attest. The app sends the App Check token in a header on every request. The server verifies it locally as a signed JWT against Firebase's published keys and checks the issuer, audience, expiry and that the app id is one of ours. There is no session-token exchange and no signing secret of our own.
2. **What App Check does not give us.** A token identifies the app, not the device, and can be replayed by whoever captures it until it expires. A replayed token buys read access at the rate limit and a share of the small interactive partition, and nothing more. Token lifetime starts at Firebase's default of one hour. Replay protection, which costs a network call per verification, is reserved for sensitive endpoints added later; whether the Java Admin SDK supports it is *unverified*.
3. **Rate limits, by tier.** The limits come from the caller's entitlement tier and are counted per IP address (from Cloudflare's forwarded header) and per token: a request rate, a daily cap on batch and search calls, and the fresh-fetch allowance. State lives in the server's memory, which is sufficient while there is one instance, and moves to Postgres if a second is ever added. A Cloudflare rate-limit rule on `api.deckboxtcg.app` stops floods before they reach the server.
4. **Demand signals are capped.** Each IP counts once per expansion per day toward refresh priority, so one client cannot steer the price budget.
5. **Rollout.** Monitor-only first, enforced before the first public release.

**The auth seam.** The app will have a `UserScope` from Phase 1 holding a single anonymous session. The backend mirrors that:

- Authentication is a Ktor plugin with one provider today (App Check), yielding an anonymous principal. A user provider can be added beside it without touching catalog routes.
- Every principal carries an **entitlement**: the name of its tier. Today the plugin always assigns `anonymous`. Later, an account's subscription state sets it. Rate limiting, the fresh-fetch allowance and feature checks read only the entitlement, never how it was established, so App Check, accounts and subscriptions all plug into the same place.
- Routes under `/v1/me` are reserved for user data.
- User data will live in its own Postgres schema, empty for now, separate from the catalog schema.
- On the client, the backend HTTP client takes its credentials from the current session, so signing in later changes what the session supplies, not how calls are made.
- If accounts become mandatory, per-user limits replace per-IP ones.

**Builds that cannot attest** get no backend access:

| Build | How it gets data |
|---|---|
| Desktop | The user's own Scrydex key, entered in settings; the app calls Scrydex directly |
| Android emulator and iOS simulator | App Check debug provider. Debug tokens are secrets and are never committed. |
| Debug builds on a developer's machine | Fixtures, a local backend, or a developer key (see [Local development](#local-development)) |
| Release APKs installed outside Google Play | Not served. Offering the "own key" mode on mobile is an open question. |

Desktop therefore needs a paid Scrydex plan of the user's own, which makes it a developer and enthusiast target for now. The app must say so plainly on first launch.

### Monetization (future)

The maintainer's stated intent, recorded here so later work does not have to rediscover it: Scrydex's pricing means the project will need income. The planned model is a free tier supported by embedded ads with limited API access, for which serving stored data is fine, and subscription tiers that grant more access. This sits alongside the backend and user accounts.

What this document provides for it:

- Limits and allowances keyed by an entitlement tier, with the free tier's behaviour already defined.
- An entitlement on every authenticated request, set in one place.
- A credit ledger with a partition for client-triggered spend that can be resized as tiers are added.
- Reserved `/v1/me` routes and a separate database schema for user data.

What is left to design 0003 (accounts, entitlements and monetization): sign-in, the subscription products and their prices, store billing and receipt validation, ads and their placement, what each tier includes, and how desktop fits.

Plan upgrades are meant to be paid for by that income. Until it exists, the Scrydex plan and hosting are a cost the maintainer carries.

### Scrydex's terms

The reviewer read https://scrydex.com/terms on 2026-12-29 and quoted two bullets from section 4. They prohibit, in full:

> Resell, sublicense, redistribute, mirror, or commercially exploit the Services without prior written authorization from Scrydex.

> Use the Services primarily as a substitute backend, proxy, or wholesale data source for a competing commercial product or service without written authorization from Scrydex.

Separately, Scrydex's best-practices page recommends caching, keeping a local database and refreshing it with background jobs.

Facts about this design that bear on those clauses, with no conclusion drawn:

- The backend holds a full copy of card data and current prices for each supported game, refreshed on a schedule.
- It serves that data to attested DeckBox apps on Android and iOS. There is no unattested access, no documentation for third parties and no API keys for others.
- Attestation limits who can call the API; it does not prevent a determined person from extracting data through a genuine app.
- This repository is public, so the backend's source and hostname are visible.
- DeckBox is a deck-building and collection app for end users, not a data service.
- The app is intended to carry ads on a free tier and to sell subscriptions that grant more access to data served by this backend. Both bullets above use the word "commercial": the first prohibits "commercially exploit[ing] the Services" without authorization, and the second concerns a "competing commercial product or service".
- Desktop users bring their own Scrydex key and never touch the backend.

**Questions for the maintainer to put to Scrydex** before anything is public:

1. Is a first-party backend that keeps a synced copy and serves only our own attested apps permitted on a standard plan?
2. Does "redistribute" or "mirror" cover serving that copy to our own app's users?
3. Is there a spend cap, or a second key or team for development?
4. Are webhooks available below Enterprise?
5. Do failed requests and the usage endpoint consume credits?
6. May we keep daily price snapshots to build our own history?
7. Is it permitted for the app to show ads, and to sell subscriptions that give users more access to Scrydex-sourced data through our backend? If it needs written authorization or a particular plan, what are the terms?

### Hosting

The server is one always-on JVM process with a scheduler, plus Postgres. Prices below come from search summaries on 2026-12-29 and several sources disagreed; treat them as ranges.

| Option | Rough monthly cost | Burden | Notes |
|---|---|---|---|
| **Fly.io Machine + Fly Managed Postgres** | About $6 to $9 for a shared-CPU machine with 1 GB, plus $4 for the Developer Postgres plan (announced 2026-11; the Basic plan is $38) | Low: deploy an image, managed backups, private networking between the two | One region. Fixed-size machine, so the bill is flat. |
| Cloud Run + Neon | About $0 to $10. Neon's free plan allows 1 GB and suspends compute when its monthly limit is hit. | Medium: scale-to-zero means JVM cold starts of several seconds, and the scheduler needs Cloud Scheduler or a minimum instance, which is billed | Same Google project as Firebase. Cloud Run's free CPU allowance depends on billing mode (180,000 or 240,000 vCPU-seconds). |
| Railway (service + Postgres) | About $15 to $20 ($5 plan, then roughly $10 per GB of RAM) | Low | Simple, but Postgres backups are more manual |
| VPS (Hetzner or similar) | Reported at $20 or more for 2 GB in US regions after 2026 price rises (*unverified*) | High: the operating system, Postgres and backups are all ours | Not recommended |

**Recommendation: Fly.io, one 1 GB shared-CPU Machine and Fly Managed Postgres, behind Cloudflare.** It is the least to operate for an always-on JVM, the database is managed and backed up, and nothing autoscales, so hosting cost cannot spike. If the $4 Postgres plan proves unsuitable (its limits are *unverified*), Neon's pay-as-you-go plan is the fallback before paying $38.

**Cloudflare** provides DNS for `api.deckboxtcg.app`, TLS, and rate-limit rules. Edge caching stays off in the first version: a cached response would be served without the App Check verification that the terms discussion depends on.

**Postgres over SQLite.** SQLite on a volume would be cheaper, but accounts and user data are the stated reason for this backend, and that is where Postgres is the ordinary choice. Card attributes are stored as `jsonb` with indexes on the fields each game's filters use.

**The old Ktor template** on `origin/dh/ktor-template` is not reused. It is a `serverApp` module of about 560 lines of 2023 generator output: sample city and user schemas, a sample resource, and a kotlin-inject component that Phase 1 removes.

### Where the code lives

In this repository, as Gradle modules, so the server and the app share Kotlin types.

| Module | Kind | Contents |
|---|---|---|
| `:backend:contract` | Multiplatform | The `/v1` request and response types. The app's network layer and the server both depend on it. |
| `:backend:scrydex` | Multiplatform | Ktor client for Scrydex, Scrydex's own DTOs, the mapper from those to contract types, and the renderer from a structured query to Scrydex's `q` syntax |
| `:backend:server` | JVM | Ktor server, sync scheduler, ledger, Postgres access and migrations |

`:backend:scrydex` is multiplatform because the desktop app uses it for direct mode. The same mapper runs on the server and on desktop, so both produce identical contract types.

Database access uses SQLDelight's PostgreSQL dialect with numbered migrations, matching the app. If the dialect falls short on `jsonb` queries, the fallback is plain JDBC for those queries; this is to be confirmed in the first implementation task.

Backend modules are created after Phase 1 reaches Kotlin 2.5 and Metro (#407), so they are not written against a toolchain that is about to be replaced.

### Client side

| Module | Contents |
|---|---|
| `:data:network:api` | `CatalogApi` interface; every call returns `Result<T>` |
| `:data:network:impl` | `BackendCatalogApi` (Ktor client for `/v1`, App Check header, qualified `@BackendClient`) and `DirectScrydexCatalogApi` (wraps `:backend:scrydex` with a user-supplied key) |
| `:data:network:test` | `FakeCatalogApi` and JSON fixtures |

The rest of the app sees only `CatalogApi` and cannot tell which implementation is bound. Mobile release builds bind the backend. Desktop binds direct mode.

**Direct mode spends the user's own credits,** so it leans on the app database from design 0001: expansion pages are cached, prices are requested per expansion page at most daily, and search is the only request passed through on demand. The key is stored with the operating system's credential store where one is available.

**Configuration.** A Gradle property for the backend URL is written into `BuildConfig`, as Campfire does for its tokens. A build-logic check fails any release build in which a developer Scrydex key property is set.

#### Local development

| Mode | How | Needs a key |
|---|---|---|
| Fixtures | `FakeCatalogApi`, or ktor-client-mock with checked-in JSON. CI uses only this. | No |
| Local backend | The server run from Gradle against a local Postgres seeded from fixture pages, with sync disabled | No |
| Direct | Developer key and team id as Gradle properties, debug builds only; or entered in desktop settings | Yes |

Fixtures are small recorded Scrydex pages, a few per game, including awkward cases (a missing `low` price, graded rows, Japanese cards with translations, multi-face Magic cards). Server tests and client tests share them.

### Operations

| Concern | Approach |
|---|---|
| Build and test | A path-filtered workflow builds the backend modules and runs unit tests plus integration tests against a throwaway Postgres, with Scrydex mocked from fixtures |
| Deploy | On merge to `modern`, an image tagged with the commit is built and deployed to Fly, behind a GitHub environment that requires the maintainer's approval. Dependency-update PRs therefore cannot deploy on their own. Forks get no secrets. |
| Rollback | Redeploy the previous image tag: one documented command. Migrations are additive first and destructive only in a later release, so the previous image always runs against the current schema. |
| Kill switch | A configuration flag disables the sync scheduler, which stops all Scrydex spend while the API keeps serving stored data. The last resort is revoking the key in Scrydex's account hub. |
| Secrets | Scrydex key and team id, and database credentials, as Fly secrets. A written rotation procedure covers each. App Check verification needs no secret. |
| Cost visibility | An internal status page, not publicly routable, showing the ledger, each partition, the next allowance, and a histogram of price age. A daily digest carries the same numbers. |
| Alerts | Sent when the cycle's credits reach 50%, 80% and 100%; when the ledger and Scrydex's count drift apart by more than a set margin; when sync has not succeeded for 24 hours; and when the health check fails. Destination is an open question. |
| Bad data | Re-map from stored raw pages, or mark pages for re-fetch. Neither needs a deploy. |
| Backups | Managed Postgres backups. The catalog can be rebuilt from Scrydex, but only by spending the backfill again. |

## Alternatives considered

- **Key compiled into the app.** Rejected by decision in #388.
- **TypeScript Worker on Cloudflare (revision 1).** Cheapest to run, but it cannot grow into accounts and sync. Superseded by the maintainer's decision.
- **Demand-driven cache on the Ktor server (shape c).** Keeps clients able to exhaust the budget and leaves search unbounded. Rejected now that a database exists.
- **Mirroring Scrydex's contract.** Would keep one set of DTOs and make direct mode a base-URL swap, but forces the server to accept Scrydex's query language. Rejected; direct mode is kept through the shared mapper instead.
- **SQLite on a volume.** Cheaper and simpler today; a migration later when user data arrives. Rejected.
- **Hand-rolled Play Integrity and App Attest verification.** Avoids Firebase in the app at the cost of owning two attestation protocols. Rejected by the maintainer's decision to use App Check.
- **A shared unattested tier for desktop.** Rejected by the maintainer's decision; it also conflicted with the terms discussion.
- **Mirroring images.** Deferred. The app uses the image URLs in the payload, so the backend could rewrite them later without an app release.

## Open questions

For the maintainer:

1. **Price freshness on Starter.** Is "recent and popular sets daily, everything else about weekly" acceptable for the first release?
2. **Hosting.** Is Fly.io acceptable, at roughly $10 to $13 a month on top of Scrydex?
3. **Alerts.** Where should they go (email, a Discord or Slack webhook), and who else, if anyone, can act on them?
4. **Sideloaded Android builds.** Should mobile also offer the "own Scrydex key" mode, or are builds outside Google Play unsupported?
5. **Desktop wording.** Is it acceptable that desktop requires each user to hold a paid Scrydex plan?
6. **Price snapshots.** If Scrydex permits it, should the backend keep daily price snapshots from the start, to build history without paying 3 credits a request later?
7. **Scrydex.** The seven questions under [Scrydex's terms](#scrydexs-terms) need sending, along with obtaining the key.

Technical, to be settled in the verification spike: everything in Appendix C.

## Rollout

Phase 3 builds the app's new data layer as unused modules and then switches every feature over at once. The backend has to be serving real data by that switch-over; until then the new modules run against fixtures and a local backend.

1. **Key and questions to Scrydex.** The maintainer obtains a key and sends the terms questions.
2. **Verification spike.** A script, run locally, works through Appendix C in well under 100 credits and records real responses as the first fixtures. This document and design 0001 are updated with the results, including real page counts.
3. **Contract and Scrydex modules.** `:backend:contract` and `:backend:scrydex` against fixtures. Needs Phase 1 at #407 and design 0001 approved. The app's new network module is built against these in parallel.
4. **Server, private.** Sync, ledger, API and App Check in monitor-only mode, deployed where only the maintainer can reach it. Backfill English and Japanese Pokémon.
5. **Gate: Scrydex's answer.** No public deployment, and no app build that points at the backend is distributed, until Scrydex has answered question 1. Nothing is monetized until it has answered question 7. If the answer is no, the fallback is to discuss terms with Scrydex or to ship "own key" mode only.
6. **Switch-over.** The app's features move to the new data layer in one change, bound to the backend, with App Check enforced. Then the first public release.
7. **More games.** Each game adds a mapper, a filter schema and a backfill. The plan is revisited before Magic.
8. **Later.** Price history, sold listings, image identification; accounts, entitlements and monetization under design 0003.

---

## Appendix A: Credit arithmetic

Card counts are **assumptions** (orders of magnitude, not from Scrydex) and are replaced with real figures in the spike. Expansion pages are partly empty, so pages are taken as cards ÷ 100 × 1.4 for every game, the uplift revision 1 applied only to English Pokémon.

| Game | Assumed cards | Pages |
|---|---|---|
| Pokémon (English) | 20,000 | 280 |
| Pokémon (Japanese) | 20,000 | 280 |
| Magic: The Gathering | 100,000 | 1,400 |
| Lorcana | 2,500 | 35 |
| One Piece | 5,000 | 70 |
| Gundam | 1,500 | 21 |
| Riftbound | 1,000 | 14 |
| **Total** | **150,000** | **2,100** |

Graded prices add no credits: they arrive in the same priced page as raw prices.

**Starter allowance**

- Plan: 5,000 credits. Reserve 10%: 500. Usable: 4,500, or 150 a day over 30 days.
- Partitions: catalog 10, price refresh 125, interactive 10, reconcile 4. Total 149.
- Reconcile at 4 polls a day is 120 a month if each poll costs a credit (*unverified*).

**Pokémon, English and Japanese, on Starter**

- Backfill: 560 pages = 560 credits, once. At 135 a day (catalog plus price refresh) that is a little over 4 days.
- Assume 60 pages belong to recent or popular expansions and are refreshed daily. That leaves 125 − 60 = 65 a day for the other 500 pages: 500 ÷ 65 ≈ 7.7, so about 8 days per cycle.
- Full daily refresh: 560 × 30 = 16,800 a month. Over Starter by more than three times.
- Tail on a 3-day cycle: 60 + 500 ÷ 3 ≈ 227 a day ≈ 6,800 a month. Over Starter.

**Adding games on Starter**

- Lorcana: 35 pages. Backfill 35; adds 5 pages a day at a weekly cycle. Fits.
- Magic: backfill 1,400, which is 28% of a month's plan. A weekly cycle is 200 a day. Does not fit.

**Growth**

- Plan: 50,000. Reserve 5,000. Usable: 45,000, or 1,500 a day.
- All six games daily: 2,100 × 30 = 63,000. Does not fit.
- Pokémon (560) plus the four small games (140) daily: 700 a day, leaving 800 a day for Magic's 1,400 pages, a cycle of about 1.75 days. Fits.

**Later features**

- Price history: 3 credits per card and parameter set. 10 a day = 900 a month; 50 a day = 4,500 a month.
- A possible saving to test in the spike: fetching several small expansions in one full page through a search on expansion id, which would remove most of the 1.4 uplift.

**Plan prices** (Scrydex pricing page, as read by the reviewer on 2026-12-29)

| Plan | Price | Credits | Overage per credit |
|---|---|---|---|
| Starter | $29 | 5,000 | $0.006 |
| Growth | $99 | 50,000 | $0.002 |
| Professional | $399 | 250,000 | $0.0016 |

**Monthly cost**

| Stage | Scrydex | Hosting | Total |
|---|---|---|---|
| Launch: Pokémon, English and Japanese | $29 | about $10 to $13 | **about $40 to $45** |
| With Magic and the other games | $99 | about $15 to $25 (a larger database) | **about $115 to $125** |

If Fly's $4 Postgres plan cannot be used and the $38 plan is needed, add about $34.

The second row is meant to be funded by subscriptions and ads (see [Monetization (future)](#monetization-future)). Paid tiers with larger fresh-fetch allowances would raise credit use beyond these figures, and that has to be priced into the tiers in design 0003.

## Appendix B: Data flow

```
                        ┌────────────── backend (Ktor) ───────────────┐
Android / iOS           │                                             │
  App Check token ───▶  │  /v1 API ──────────▶ Postgres               │
                        │   (verify JWT,        ▲   catalog, prices,  │
                        │    rate limit)        │   raw pages,        │
                        │                       │   ledger, demand    │
                        │  sync scheduler ──────┘                     │
                        │   claim page → take credits → fetch ────────┼──▶ Scrydex
                        └─────────────────────────────────────────────┘

Desktop
  user's own key ──▶ :backend:scrydex (same client and mapper) ───────────▶ Scrydex
```

## Appendix C: To verify

No key is available yet. None of the Scrydex items has been checked.

Affecting this design:

1. Real card and page counts per game and language, to replace Appendix A.
2. Whether requests that return `404`, `429` or `5xx` consume credits.
3. Whether `GET /account/v1/usage` consumes a credit, and its real field names (the docs show both `remaining_credits` and `credits_remaining`).
4. Whether the priced expansion-cards request returns everything a card-by-id request does, including graded price rows.
5. Whether several expansions can be fetched in one page through a search on expansion id, with prices.
6. Paging key casing, and what `casing` does on list responses.
7. The error body format and any rate-limit headers on `429`.
8. How Japanese expansions and cards are identified, and whether the language-scoped paths behave as documented.
9. Whether any free or development tier, second key or spend cap exists.
10. Whether webhooks are available below Enterprise.

Hosting and attestation:

11. Current Fly.io prices for a 1 GB shared-CPU Machine, and the limits of the $4 Managed Postgres plan.
12. Whether SQLDelight's PostgreSQL dialect handles the `jsonb` queries the filters need.
13. Whether the Firebase Admin Java SDK supports App Check replay protection.
14. Play Integrity quota use at the default one-hour token lifetime.

Affecting design 0001 more than this one, kept here so they are not lost:

15. Presence and shape of `legalities` for Pokémon and Magic.
16. Whether Pokémon card ids match the ids pokemontcg.io used.
17. Whether Gundam `/expansions` and the undocumented `/sealed` routes work.
18. Image pixel sizes.
19. The full variant-name vocabulary per game.

## Appendix D: Responses to "should consider" items

| Item | Response |
|---|---|
| One request for metadata and prices | Adopted. The priced expansion-cards request is the only sync request. |
| Drop the session token | Adopted. The App Check token is verified directly. |
| Free-plan failure modes on Workers | No longer applies. The equivalent here is a single machine: if it is down the app falls back to its own database. A Cloudflare rate-limit rule guards against floods. |
| "Hard ceiling" on hosting | Hosting is a fixed-size machine and a fixed database plan with no autoscaling, so the bill is flat. |
| Desktop and debug | No unattested tier. Desktop uses the user's own key; emulators use debug-provider tokens kept out of the repository; sideloaded release builds are not served. |
| Operations | Added as a section: alerts, kill switch, rotation, purge, deploy approval. |
| Webhooks | Treated as unavailable until Scrydex says otherwise. |
| Cloud Run free tier figure | Corrected: the allowance depends on billing mode. |

## Appendix E: Sources

Scrydex (docs read 2026-12-29; pricing and terms as read by the reviewer the same day):

- https://scrydex.com/docs/getting-started/authentication
- https://scrydex.com/docs/getting-started/api-credits
- https://scrydex.com/docs/getting-started/rate-limits
- https://scrydex.com/docs/getting-started/best-practices
- https://scrydex.com/docs/getting-started/prices
- https://scrydex.com/docs/pokemon/api-reference
- https://scrydex.com/pricing
- https://scrydex.com/terms

Hosting and attestation (search summaries, 2026-12-29; confirm on the pages before committing):

- https://fly.io/docs/about/pricing/ and https://fly.io/pricing-update/
- https://fly.io/docs/mpg and https://fly.io/changelog/highly-available-managed-postgres-for-4-a-month/
- https://cloud.google.com/run/pricing
- https://neon.com/pricing
- https://railway.com/pricing
- https://firebase.google.com/docs/app-check/custom-resource-backend
- https://firebase.google.com/docs/app-check/android/play-integrity-provider
