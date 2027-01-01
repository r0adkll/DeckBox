# Roadmap: modernization and multi-game support

This file is authoritative for the workstream's decisions. The tracking issue, [#388](https://github.com/r0adkll/DeckBox/issues/388), is the phase checklist and points here.

## Goals

- Bring the project to the same standard as [Campfire](https://github.com/r0adkll/Campfire): toolchain, module structure, build logic, architecture, quality tooling and CI.
- Move the data source from pokemontcg.io to [Scrydex](https://scrydex.com/docs). pokemontcg.io's deprecation notice says existing keys stop working on **March 1, 2027**. The app no longer uses it.
- Support every game Scrydex offers.
- Use Scrydex pricing data (raw and graded prices, trends, history) as the only pricing source.
- Make the project pay for its own API costs (see "Backend, accounts and monetization").

## Decisions

Made by the maintainer on 2026-12-29, except where a row says "delegated": the maintainer handed those to the coordinator, who decided them the same day (round 8). Where a design doc covers a topic, the accepted doc is authoritative for the detail. Designs [0001](design/0001-multi-game-card-model.md) (multi-game card model and schema) and [0002](design/0002-scrydex-access-and-proxy.md) (Scrydex access and backend) were accepted on 2026-12-29.

### Workstream

| Topic | Decision |
|---|---|
| Workstream home | GitHub Issues for tasks, `docs/design/` for design docs. |
| Design review | Every design change gets a design doc PR in `docs/design/`, an independent agent critique, then maintainer approval before implementation. See `docs/design/README.md`. |
| Exempt from design review | Mechanical Campfire-parity work, plain bug fixes, and changes already recorded in these tables. The Settings rebuild is not exempt: it is user-facing UI and needs a design. |
| Merging | The coordinator is the session the maintainer is directing to dispatch and track this workstream. The coordinator may merge mechanical Phase 1 PRs and docs PRs once CI is green and an independent agent has reviewed them. Design doc PRs are merged only after the maintainer's approval. Everything else (including implementation PRs for accepted designs and bug fixes outside Phase 1 tasks) is merged by the maintainer unless they say otherwise. An agent working a single task never merges. Green CI is necessary, not sufficient, while the `ios-test` job runs no tests. |
| Order of work | Modernize first, with the design track in parallel. |
| Switch-over date | 2027-03-01 is a target for merging the Phase 3 switch-over (#440), not a hard deadline. The app is unreleased, so the only consequence of missing it is that development builds on `modern` show no card data until the switch-over lands. Scope is not cut and review is not skipped to meet it. (Delegated.) |
| Switch-over decision dates | On 2027-02-01 (the generic filter sheet is merged, unused) and 2027-02-08 (a signed build reads its own Keychain item back) the coordinator reports status and asks the maintainer. The fallbacks in the switch-over scope do not apply automatically. (Delegated.) |
| Commits | No co-author trailers or generated-with lines. |
| Renovate backlog | The 17 stale Renovate PRs were closed; the toolchain upgrade supersedes them. Renovate has been paused (#392, PR #420) until #415 re-enables it. |

### Product

| Topic | Decision |
|---|---|
| App identity and data | Fresh app. The current schema is replaced, with numbered migrations enforced from then on. No import from the legacy app or from today's `modern` database. |
| Targets | Match Campfire: Android minSdk 31, JVM desktop (with a persistent database), iosArm64, iosSimulatorArm64. iosX64 is dropped. |
| Game order | Pokémon first, then Lorcana and Magic: The Gathering, then Gundam, One Piece and Riftbound. The model is designed for all six from the start. |
| Japanese Pokémon cards | In the first release. |
| Language | English by default. Japanese is switched on per game. |
| Japanese cards in deck validation | Japanese and English prints count as the same card. A card with no translation is reported as "could not be checked". |
| Text on Japanese cards | English text is shown where available, with the printed name always visible. |
| Mobile distribution | Google Play and the App Store only. |
| Desktop release | Desktop does not ship until direct mode (a Scrydex key supplied by the user) is complete. |
| Desktop key storage | Storing the user's Scrydex key in the operating system's credential store is a gate for the Phase 3 switch-over. The key is never saved unprotected: with no usable credential store it is kept for the current run only. The gate is satisfied by the macOS Keychain store working in a signed, notarised build and checked by hand. The Windows and Linux stores are not a gate: each is enabled once it has been checked by hand on that system, and until then that system keeps the key for the current run only. (What satisfies the gate: delegated.) |
| Desktop test machines | Windows and Linux test machines are available for those checks. |
| Desktop with no key | The app opens normally. Decks and collection work; catalog screens show a "Connect Scrydex" state that links to the settings pane. There is no blocking first-run gate. (Delegated.) |
| Desktop spend | Direct mode never spends a Scrydex credit automatically on data it already has: stale data shows its age with an explicit refresh. Loading something not yet stored still costs a credit. A local daily credit limit, adjustable by the user, applies, and the app tells users that Scrydex bills overage and to set Scrydex's own cap. |
| Desktop packaging | Compose Multiplatform's own native packaging and signing (jpackage through the Compose Gradle plugin), not Conveyor. |
| Desktop signing | An Apple Developer ID certificate and notarisation credentials are available. Setting them up is a maintainer action, preceded by a deliverable: a step-by-step setup wizard, an interactive script that walks through creating and exporting the certificate, storing the notarisation credentials, the Gradle signing configuration and the CI secrets. |
| Device backups | On Android and iOS, backups include the app preferences and the user database, and exclude the catalog database and the image cache. The anonymous session id is backed up with the preferences, so a restored app opens its restored user database. (Delegated.) |
| Export and delete of user data | A one-way export file and a delete-everything action ship before the first public release. Import is left to design 0003. (Delegated.) The file has per-user settings and no prices. It can be saved on every platform, and also shared on Android and iOS. Delete also removes the downloaded catalog, the image cache and the desktop Scrydex key. (Maintainer, round 13; design 0007.) |
| Attribution | The app credits Scrydex by name as the source of card data and prices, in addition to the card copyright holders. The wording is drafted in design 0005, and the maintainer must read and approve it before public release. (Delegated.) |
| Privacy policy and terms | Static pages on `deckboxtcg.app`. Needed before the public release, not for the switch-over. |
| Public release | The official public mobile release waits for Scrydex's written confirmation of its terms. Private and tester builds may use the backend meanwhile. |
| Deck validation without legality data | Where a game has no legality data, the app validates construction rules only (deck size, copy limits, required card types) and the UI says so. Decided for Magic. Scrydex's documented card fields include no legality data for any game; whether Pokémon cards carry it is still to be verified. |
| Deck boards | In the schema from the start. |
| Collection | Counted per variant, with optional condition and grade. |
| Catalog search | Online only. No offline catalog search. Desktop and mobile search may behave slightly differently. |
| Filter sheet | The generic, schema-driven filter sheet is rebuilt for the Phase 3 switch-over, not deferred to Phase 4. |
| Filter options | Bundled, not fetched: the option lists are part of each game's search schema in the shared contract module and ship inside the app. Game modules add presentation only. The backend's sync alerts the maintainer when a bundled list is missing a value. |
| Deck legality | Validation and legality are computed on demand from card snapshots, not stored. |
| "Evolves into" | Dropped entirely. Scrydex documents no `evolves_to` field, only `evolves_from`. |
| Price freshness | At launch, prices for long-tail cards may be up to about 8 days old. The UI shows the date on any price fetched more than 48 hours ago. |
| Pricing UI at the switch-over | Cut to the minimum, design 0004: pricing rules, money formatting, a price card with raw prices only, a value summary in the deck and booster pack builders, and removal of the marketplace cards and buy buttons. Prices on tiles and rows, sort by price, collection value, graded prices, trends and condition or grade on collection entries move to a Phase 5 pricing design. |
| Deck and booster pack value | Each card counts at its cheapest priced variant (near-mint raw market price), as today. The headline price in design 0001 and the price sort in design 0002 are unchanged. |
| Cardmarket euro prices | Their loss is accepted: no EUR prices, trend, averages or EUR deck total until Scrydex provides them. |
| Stale prices on tiles | When tiles gain prices (Phase 5), a stale price shows a clock icon on the tile and its date on card detail. |
| Graded prices and trends | Optional throughout. They may be absent on the Starter plan; where they are, the app hides graded valuation instead of showing zero. |
| Marketplace buy links | Dropped. Scrydex documents no marketplace URLs. |
| Pokémon artwork | Pokémon character art, Poké Ball loaders and bundled real card-back images are removed before the first public release, replaced by a neutral card back. Card attribution is added as a section of the About pane in settings, crediting the card copyright holders and Scrydex by name; it is not a separate screen. |
| Game symbols | Today's energy symbols stay. Each new game's symbols are decided in its Phase 4 review. |
| Beta games | Listed in the game list with a Beta label. |
| App name and store listing | The app keeps the name DeckBox, with a game-neutral subtitle. Supported games are listed in the store description, not the title. The icon is revisited before public release. |
| Parked | Tournaments and playtest are removed from the build during modernization and revisited after multi-game ships. They stay in git history. Settings is rebuilt on Campfire's settings pattern. |

### Architecture

| Topic | Decision |
|---|---|
| Scrydex access | The mobile apps call the DeckBox backend, which holds the Scrydex key, keeps a scheduled, synced copy of the catalog and current prices, and answers every app request from that copy. It is not a cache filled on demand. No key ships in the mobile apps. |
| Backend | A Kotlin Ktor server at `api.deckboxtcg.app`, not a serverless proxy. Chosen so it can later support accounts and server-side deck storage and sync. |
| Scrydex plan | Starter ($29/month) now. Moving to Growth is an explicit later decision, when multi-game is ready. |
| Abuse protection | Firebase App Check now. Accounts may become required later. |
| Backend sequencing | The contract module, the Scrydex module and direct mode are built first, so the 2027-03-01 target does not depend on the backend. The backend is built in parallel once the contract exists, and is not gated on Scrydex's reply about its terms. Of the Phase 3 work, only the public mobile release waits for that reply; monetization and serving price snapshots also wait on Scrydex's answers. |
| First backend version | Minimal: a scheduled sync from Scrydex, one credit ledger with adjustable limits, read routes (expansions, cards, batch, search, prices), App Check verification, an entitlement name on every request (always `anonymous`), daily price snapshots that are collected and not yet served, and a small authenticated admin web page (usage, limits, kill switch, sync control). Deferred to design 0003 or later: on-demand price refresh, tiers and per-tier allowances, demand-weighted refresh order, budget partitions, a public status page, a price-history route and user routes. |
| Credit limits | Adjustable at runtime from the admin page. Spend is capped at the current Scrydex plan unless the maintainer explicitly sets an overage allowance (default 0), which can never exceed Scrydex's own overage cap. |
| Scrydex overage cap | Set to its minimum in Scrydex's dashboard. It is the outer hard stop behind the ledger. |
| Wire format | Separate, versioned wire types in a shared contract module (`:backend:contract`). The backend and apps do not share the domain card type. Direct mode returns the same wire types. |
| Price snapshots | The backend keeps its own price snapshots from the first version: raw prices only, written when a price it fetched has changed, so a variant and condition has a point only for days its price was fetched. They are collected and not yet served. Whether Scrydex permits this is one of the questions put to them. |
| Hosting | Fly.io for release. Until then the maintainer self-hosts the backend for testing: Docker Compose (the backend image plus Postgres), reached through a Cloudflare Tunnel on a non-production hostname. See "Self-hosted testing" in design 0002. |
| Alerts | Sent to email or a private Discord webhook. |
| Desktop | Direct mode: desktop calls Scrydex with a key supplied by the user, not the backend. |
| Databases | Two: a disposable catalog database, and a protected user database that keeps a snapshot of every card the user has touched. |
| Game modules | One module group per game, laid out like a feature: `:games:<game>:impl` (rules, filters, formats; no Compose) and `:games:<game>:ui`. Design 0006, section 3 ("Shared screens and what a game supplies"), settles the names: `:games:api`, `:games:public-ui` (the Compose contract), `:games:<game>:impl`, `:games:<game>:ui` and `:games:test`. |
| Game and language settings | Owned by design 0005 (settings), as one interface in the settings feature's `api` module. Design 0006 (multi-game UX) consumes it. |
| Switch-over scope | One shared list of the UI and settings work required at the switch-over (#440), with sizes, risks and cut order, is kept in `docs/design/switch-over-scope.md`, accepted with design 0006. |
| Per-login scope | A `UserScope` with a single anonymous session is added during the Metro migration. |
| Cut-over to the new model | Phase 3 builds the new data layer as unused modules, then switches every feature over in one change. It is a hard cut-over with no data carried across, since the app is a re-release. |

## Phases

| Phase | What | Gate |
|---|---|---|
| 0. Groundwork | Agent docs, design-review process, tracker, CI green | None |
| 1. Modernize | Campfire parity on the existing Pokémon app. Tracked in [#417](https://github.com/r0adkll/DeckBox/issues/417) | None (mechanical) |
| 2. Design track | Design docs, written in parallel with Phase 1 | Design review for each |
| 3. Pokémon on Scrydex | Backend, new data layer and pricing on the new model, at feature parity | Designs 0001 and 0002 accepted (done). The pricing UI, settings and multi-game UX designs gate only their own screens at the switch-over. |
| 4. More games | Lorcana and Magic, then Gundam, One Piece, Riftbound | Per-game design review |
| 5. Expanded features | Price history, graded prices, sealed products, listings, card scanning, release automation | Design review for each |
| 6. Accounts and monetization | User accounts, entitlements, ads and subscriptions | Backend live (Phase 3); design 0003 accepted |

Phase 6 is a workstream more than a step in a sequence: it depends only on the backend, so it can run alongside Phases 4 and 5.

### Phase 0: Groundwork

**Complete.**

- `CLAUDE.md`, `CONTEXT.md`, `docs/agents/`, `docs/design/README.md`, this roadmap and the research in `docs/research/` (#391).
- Triage and workstream labels on GitHub.
- CI green on `modern`. The desktop job failed because a test library needs Java 17 bytecode and the toolchain was JDK 11; fixed in #418.

### Phase 1: Modernize

Tracked in [#417](https://github.com/r0adkll/DeckBox/issues/417), with tasks #392 to #416.

**In progress.** Done: #392 (remove parked features and dead code, pause Renovate) in PR #420, #393 (rename `public` modules to `api`, fix dotted source directories) in PR #421, #394 (test infrastructure and `:common:test`) in PR #470, and #400 (replace Spotless with `scripts/ktlint`) in PR #469. In progress: #395, #396 and #399.

Bring the existing Pokémon app to Campfire parity without changing what it does.

- Tests for the database and network layers first, since neither has any today.
- A staged toolchain upgrade in four hops (see #417), ending at Gradle 9, Kotlin 2.5, AGP 9, Compose Multiplatform 1.13, JDK 21.
- Metro replaces kotlin-inject and the custom KSP merge processor. KSP is removed. A `UserScope` with a single anonymous session is added as part of this.
- Circuit 0.40.
- Module layout: `:app:{android,common,desktop,ios}`, `public` renamed to `api` (done, #393), `test` modules with fakes.
- Coil 3 replaces image-loader. Compose Multiplatform resources replace the KSP-generated strings.
- ktlint via `scripts/ktlint` replaces Spotless. Danger, Renovate rules and CI workflows follow Campfire.
- Tournaments and playtest have left the build, and `.github/workflows/todo.yml` (the TODO-to-issue bot) is deleted (#392, PR #420).
- Settings is rebuilt, after its design is accepted.
- The `ios-test` CI job is made to run tests; today it executes none.
- Known bugs in `docs/research/deckbox-inventory-2026-12.md` are fixed where the affected code survives.

### Phase 2: Design track

Runs alongside Phase 1 and produces documents, not code.

| Doc | Subject | Status |
|---|---|---|
| [0001](design/0001-multi-game-card-model.md) | Multi-game card model and schema | Accepted (2026-12-29) |
| [0002](design/0002-scrydex-access-and-proxy.md) | Scrydex access and backend | Accepted (2026-12-29) |
| 0003 (provisional) | Accounts, entitlements and monetization | To draft |
| [0004](design/0004-pricing-ui.md) | Pricing UI for the switch-over | Accepted (2026-12-29) as the switch-over minimum; the rest awaits a Phase 5 pricing design |
| [0005](design/0005-settings.md) | Settings rebuild | Accepted (2026-12-29) |
| [0006](design/0006-multi-game-ux.md) | Multi-game UX: game switching, per-game filters, deck rules and theming | Accepted (2026-12-29) |
| [0007](design/0007-export-file-format.md) | Export file format, and what "Delete my data" removes | Accepted (2026-12-30) |
| Planned | Product scope: sealed products, listings, card scanning | To draft |

Live verification against Scrydex needs an account and key, which the maintainer is setting up. The maintainer is also putting the questions listed under "Scrydex's terms" in design 0002 to Scrydex, and asking for the answer in writing. The items to verify with a key are listed in both designs and at the end of `docs/research/scrydex-api.md`.

### Phase 3: Pokémon on Scrydex

- A verification spike against the live Scrydex API once a key exists, recording real responses as the first fixtures.
- The contract module, the Scrydex module and direct mode first. This gives the app Scrydex data on desktop and in debug builds without the backend. The backend modules need Phase 1 to have reached #407.
- The backend from design 0002 in its minimal first version, built in parallel once the contract exists. It runs self-hosted for testing first and moves to Fly.io before the public release.
- A new network layer, the two databases, the Pokémon game module and the domain model from design 0001, built as new modules. Done.
- Pricing from Scrydex, replacing the TCGPlayer- and Cardmarket-shaped tables. The prices and their UI are done; real data waits for the Scrydex client.
- The generic, schema-driven filter sheet, rebuilt for the switch-over. Done.
- One change that switches every feature to the new modules and removes the old ones. Every feature has moved and the old modules are gone, on the branch `phase3/switch-over`. It merges once the real `CatalogApi` replaces the demo catalog (#440).
- English and Japanese Pokémon cards, with English as the default.
- Feature parity with the Pokémon app as it stood at the end of Phase 1, minus marketplace buy links and "evolves into".
- Target, not a hard deadline: the switch-over is merged before March 1, 2027.
- Before the first public release: Pokémon character art, Poké Ball loaders and bundled real card-back images are removed, the icon is revisited, export and delete of user data ship, and the maintainer approves the attribution wording.
- The official public mobile release waits for Scrydex's written confirmation. Private and tester builds may use the backend before then. Desktop ships when direct mode is complete.

### Phase 4: More games

Lorcana and Magic: The Gathering first, since they are generally available on Scrydex and well documented. Then Gundam, One Piece and Riftbound. One Piece and Riftbound are in beta on Scrydex, and its terms allow beta features to be withdrawn. Each game is its own module group.

### Phase 5: Expanded features

A pricing design for what design 0004 deferred (prices on tiles and rows, sort by price, collection value, graded prices, trends, condition and grade on collection entries). Price history, graded prices and population reports, sealed products, listings, card scanning through Scrydex's vision endpoint, and release automation. Each needs its own design doc.

### Phase 6: Accounts and monetization

See the next section. Nothing here is designed yet.

## Backend, accounts and monetization

**Status: direction from the maintainer, not a design.** Nothing in this section may be implemented until design 0003 (accounts, entitlements and monetization) has been through design review.

Scrydex bills per request and has no free tier, so the project needs to pay for itself. The intended model:

- **A free tier supported by embedded ads**, with limited API access. Serving free users from cached responses is fine.
- **Subscription tiers** that grant more API access.
- **User accounts** on the DeckBox backend, which the tiers attach to.

The first backend version deliberately leaves tiers and on-demand refresh out; design 0003 adds them.

This is why the backend is a Ktor server and not a thin serverless proxy: it is expected to grow into accounts, entitlements, and server-side deck storage and sync. Accounts may also replace or supplement Firebase App Check as the way the backend decides who may call it.

Design 0003 needs to settle at least:

- what "API access" means as something a tier can limit (fresh versus cached data, request quotas, features such as price history or card scanning that cost more credits);
- account and sign-in model, and what works without an account;
- how entitlements are verified on the backend across Android, iOS and desktop stores;
- which ad formats and placements, and on which platforms;
- how desktop's user-supplied Scrydex key fits with tiers;
- whether Scrydex's terms allow paid access to features built on its data. As read from the public terms, they prohibit reselling or redistributing the service without written permission, so this needs an answer from Scrydex before the design is accepted.

Designs 0001 and 0002 were accepted without waiting for this, and leave room for it. The first backend version puts an entitlement name on every request (always `anonymous` for now) and reads its rate limits from that name, so design 0003 can add accounts and per-tier limits without changing the catalog routes. User data is kept in a per-session user database shaped for later sync.
