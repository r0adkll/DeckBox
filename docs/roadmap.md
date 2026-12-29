# Roadmap: modernization and multi-game support

This mirrors the tracking issue, [#388](https://github.com/r0adkll/DeckBox/issues/388). If the two disagree, the issue is authoritative; fix this file.

## Goals

- Bring the project to the same standard as [Campfire](https://github.com/r0adkll/Campfire): toolchain, module structure, build logic, architecture, quality tooling and CI.
- Move the data source from pokemontcg.io to [Scrydex](https://scrydex.com/docs). pokemontcg.io's deprecation notice says existing keys stop working on **March 1, 2027**.
- Support every game Scrydex offers.
- Use Scrydex pricing data (raw and graded prices, trends, history) as the only pricing source.

## Decisions (2026-12-29)

| Topic | Decision |
|---|---|
| Scrydex access | A small caching proxy backend holds the key. No key ships in the app. |
| Workstream home | GitHub Issues for tasks, `docs/design/` for design docs. |
| Design review | Every design change gets a design doc PR in `docs/design/`, an independent agent critique, then maintainer approval before implementation. Mechanical Campfire-parity work is exempt. See `docs/design/README.md`. |
| App identity and data | Fresh app. The current schema is replaced, with numbered migrations enforced from then on. No import from the legacy app or from today's `modern` database. |
| Targets | Match Campfire: Android minSdk 31, JVM desktop (with a persistent database), iosArm64, iosSimulatorArm64. iosX64 is dropped. |
| Order of work | Modernize first, with the design track in parallel. |
| Game order | Pokémon first, then Lorcana and Magic: The Gathering, then Gundam, One Piece and Riftbound. The model is designed for all six from the start. |
| Parked | Tournaments and playtest are removed from the build during modernization and revisited after multi-game ships. They stay in git history. Settings is rebuilt on Campfire's settings pattern. |
| Commits | No co-author trailers or generated-with lines. |

## Phases

| Phase | What | Gate |
|---|---|---|
| 0. Groundwork | Agent docs, design-review process, tracker, CI green | None |
| 1. Modernize | Campfire parity on the existing Pokémon app | None (mechanical) |
| 2. Design track | Design docs, written in parallel with Phase 1 | Design review for each |
| 3. Pokémon on Scrydex | New data layer and pricing on the new model, at feature parity | Phase 2 designs accepted |
| 4. More games | Lorcana and Magic, then Gundam, One Piece, Riftbound | Per-game design review |
| 5. Expanded features | Price history, graded prices, sealed products, listings, card scanning, release automation | Design review for each |

### Phase 0: Groundwork

- `CLAUDE.md`, `CONTEXT.md`, `docs/agents/`, `docs/design/README.md`, this roadmap and the research in `docs/research/`.
- Triage and workstream labels on GitHub.
- CI green on `modern`. The desktop job fails today because a test library needs Java 17 bytecode and the toolchain is JDK 11.

### Phase 1: Modernize

Bring the existing Pokémon app to Campfire parity without changing what it does.

- Tests for the database and network layers first, since neither has any today.
- One coordinated toolchain upgrade: Gradle 9, Kotlin 2.5, AGP 9, Compose Multiplatform 1.13, JDK 21.
- Metro replaces kotlin-inject and the custom KSP merge processor. KSP is removed.
- Circuit 0.40.
- Module layout: `:app:{android,common,desktop,ios}`, `public` renamed to `api`, `test` modules with fakes.
- Coil 3 replaces image-loader. Compose Multiplatform resources replace Lyricist.
- ktlint via `scripts/ktlint` replaces Spotless. Danger, Kover, Renovate rules and CI workflows follow Campfire.
- Tournaments and playtest leave the build. Settings is rebuilt.
- Known bugs in `docs/research/deckbox-inventory-2026-12.md` are fixed where the affected code survives.

The task breakdown is filed as issues under #388.

### Phase 2: Design track

Runs alongside Phase 1 and produces documents, not code.

| Doc | Subject |
|---|---|
| 0001 | Multi-game card model and schema |
| 0002 | Scrydex access and proxy backend |
| Planned | Pricing model and UI |
| Planned | Multi-game UX: game switching, per-game filters, deck rules and theming |
| Planned | Product scope: sealed products, Japanese cards, listings, card scanning |

Live verification against Scrydex needs an account and key, which the maintainer provides. The open items are listed at the end of `docs/research/scrydex-api.md`.

### Phase 3: Pokémon on Scrydex

- The proxy backend from design 0002.
- A new network layer, schema and domain model from design 0001.
- Pricing from Scrydex, replacing the TCGPlayer- and Cardmarket-shaped tables.
- Feature parity with the Pokémon app as it stood at the end of Phase 1.
- Target: before March 1, 2027.

### Phase 4: More games

Lorcana and Magic: The Gathering first, since they are generally available on Scrydex and well documented. Then Gundam, One Piece and Riftbound. One Piece and Riftbound are in beta on Scrydex, and its terms allow beta features to be withdrawn.

### Phase 5: Expanded features

Price history, graded prices and population reports, sealed products, listings, card scanning through Scrydex's vision endpoint, and release automation. Each needs its own design doc.
