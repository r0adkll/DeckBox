# CLAUDE.md

Guidance for Claude Code and other agents working in this repository.

## Project overview

DeckBox is a Kotlin Multiplatform deck-building and collection app for trading card games, with Android, iOS and desktop targets and a Compose Multiplatform UI. Today it supports only the Pokémon TCG and reads from the pokemontcg.io API.

The project is in the middle of a large modernization, tracked in [#388](https://github.com/r0adkll/DeckBox/issues/388):

- bring the codebase to the same standard as [Campfire](https://github.com/r0adkll/Campfire);
- move the data source to [Scrydex](https://scrydex.com/docs), since pokemontcg.io stops serving existing keys on 2027-03-01;
- support every game Scrydex offers, and use its pricing data.

**This file has two halves.** "Current state" describes the code as it is, which is what you will find when you open a file. "Target standard" describes where the code is heading. When you write new code, check which phase the module you are touching is in (see `docs/roadmap.md`) before choosing which half applies.

## Rules that always apply

- **Design review comes first.** Any design change (data model, schema, API surface, architecture that departs from Campfire, user-facing behaviour or UI) needs an approved design doc before implementation. The process is in `docs/design/README.md`. Three things are exempt: mechanical work that brings a module to Campfire parity, plain bug fixes, and changes the maintainer has already decided and recorded under Decisions in `docs/roadmap.md`. The Settings rebuild is not exempt: it is user-facing UI and needs a design.
- **No commit attribution.** Do not add `Co-Authored-By` trailers to commits, and do not add "Generated with" lines to commits or pull request descriptions.
- **Never bypass commit signing.** If this checkout is configured to sign commits, never bypass signing. If signing fails, retry a few times over a few minutes, then stop and report.
- **Use the glossary.** `CONTEXT.md` defines the domain vocabulary. Say "expansion", not "set"; "variant", not "printing" or "finish".
- **Never commit secrets.** API keys come from Gradle properties (`~/.gradle/gradle.properties` or `ORG_GRADLE_PROJECT_*`), never from files in the repo.
- **The PR base branch is `modern`.** There is no `main` branch.
- **Merging.** The coordinator is the session the maintainer is directing to dispatch and track this workstream. The coordinator may merge mechanical Phase 1 PRs and docs PRs once CI is green and an independent agent has reviewed them. Design doc PRs are merged only after the maintainer's approval. Everything else (including implementation PRs for accepted designs and bug fixes outside Phase 1 tasks) is merged by the maintainer unless they say otherwise. An agent working a single task never merges. Green CI is necessary, not sufficient, while the `ios-test` job runs no tests.

## Where to look

| Need | Read |
|---|---|
| Decisions, phases, what is parked | `docs/roadmap.md` (authoritative for decisions) |
| Phase checklist | Issue [#388](https://github.com/r0adkll/DeckBox/issues/388) |
| Phase 1 (modernize) tasks | Issue [#417](https://github.com/r0adkll/DeckBox/issues/417) |
| How design review works, design doc template | `docs/design/README.md` |
| Domain vocabulary | `CONTEXT.md` |
| Issue tracker and label conventions | `docs/agents/issue-tracker.md`, `docs/agents/triage-labels.md` |
| Scrydex API reference | `docs/research/scrydex-api.md` |
| The Campfire standard in detail | `docs/research/campfire-standard.md` |
| What the code looked like before modernization, known bugs | `docs/research/deckbox-inventory-2026-12.md` |

## Current state

### Commands

```bash
# Formatting (ktlint 0.49.1, downloaded and cached by the script). CI runs the check.
scripts/ktlint --check     # verify; exits non-zero on violations
scripts/ktlint --format    # fix in place

# Tests. All existing tests are in :core.
./gradlew jvmTest
./gradlew iosX64Test

# Builds, as CI runs them
./gradlew :androidApp:build lint -x :androidApp:assemble -x :androidApp:bundle
./gradlew :desktopApp:packageDistributionForCurrentOS
```

Known problems with these commands:

- The `ios-test` CI job currently executes no tests: its test-results upload finds no files. It only proves that the iOS targets compile, so a green `ios-test` says nothing about behaviour until Phase 1 fixes it.
- `scripts/ktlint` covers `**/src/**/*.kt` and every `*.kts`, including `gradle/build-logic`. It skips `thirdparty/` and `*PagingSource.kt` files under an `impl` directory, as Spotless did. It needs a JDK on the `PATH` and network access on first use.
- `scripts/pre-push` only runs `scripts/ktlint --check`. It does not stash, reformat or commit, so it is safe with shared worktrees. `./gradlew bootstrap` copies it into `.git/hooks`, which works in the main checkout only, not in a linked worktree. Agents do not need the hook: run `scripts/ktlint --check` before pushing.
- The CI `code-style` job is check-only. It never pushes formatting fixes to a branch.
- Licence headers are not enforced by any tool. Keep the existing header on files that have one, and do not add or rewrite headers in bulk.
- Danger runs on pull requests and warns when source changes come without a `CHANGELOG.md` entry, unless the PR title contains `#trivial`.
- Warnings are errors for every Kotlin compile task (`build.gradle.kts`), so dependency bumps tend to break the build.

### Stack

| Area | Today |
|---|---|
| Gradle / AGP | 8.14.9 / 8.6.0 |
| Kotlin / KSP | 1.9.24 / 1.9.25-1.0.20 |
| Compose Multiplatform | 1.6.11 |
| JDK toolchain | 17 |
| Android SDK | compile 34, target 34, min 26 |
| Presentation | Circuit 0.20.0 |
| DI | kotlin-inject 0.7.2 plus a home-grown Anvil-style KSP processor in `:di:kotlin-inject-merge` |
| Network | Ktor 2.3.13 |
| Database | SQLDelight 2.0.2, Store5 |
| Images | qdsfdhvh image-loader 1.8.3 |
| Strings | Lyricist 1.7.0 |
| Formatting | ktlint 0.49.1 through `scripts/ktlint` |

Targets: Android, JVM desktop, iosX64, iosArm64, iosSimulatorArm64.

### Module layout

```
:androidApp, :desktopApp        app entry points
:shared                         umbrella module and iOS framework; root UI and DI
:core                           domain models, DI scopes, logging (`bark {}`), dispatchers
:common:{screens,compose,resources:strings,settings}
:data:network:{public,impl}     pokemontcg.io client
:data:db                        SQLDelight schema, adapters, mappers
:features:{name}:{public,impl,ui}
:ui:{browse,filter,settings}
:di:kotlin-inject-merge, :di:kotlin-inject-merge-annotations
:thirdparty:shimmer             vendored
```

Features: `expansions`, `cards`, `boosterpacks`, `decks` (also `public-ui`), `collection`, `tournament`, `playtest`, `sharing` (no `ui`).

- `public` holds interfaces, `impl` holds implementations, `ui` holds Circuit presenters and UIs.
- All Circuit screen keys live in one file in `:common:screens`.
- Some source directories have literal dots in their name, for example `features/decks/ui/src/commonMain/kotlin/app.deckbox.ui.decks/`. Search by file name, not by package path.
- Convention plugins are in `gradle/build-logic/convention`, with ids `app.deckbox.{root,multiplatform,compose,ui,kotlin.android,kotlin.jvm,android.application,android.library,android.test}`.

### Things that will surprise you

- **Pokémon is assumed everywhere.** The `Card` model, the `cards` table, deck validation rules, filters and UI components have no concept of a game. Do not try to generalize them piecemeal; the multi-game model is a design doc (`docs/design/0001-*`).
- **The database has no migrations**, and the desktop app uses an in-memory database.
- **There are almost no tests**: nine `@Test` functions, all in `:core`.
- **`tournament` and `playtest` are being parked.** Do not invest in them. `:ui:settings` is a mock and will be rebuilt.
- **Known bugs** are listed in `docs/research/deckbox-inventory-2026-12.md`. Check there before diagnosing odd behaviour in the data layer.

## Target standard

DeckBox follows Campfire. When this section is not specific enough, read Campfire's code and its `CLAUDE.md` on GitHub `main`; do not rely on Campfire's `docs/architecture`, which lags its code. `docs/research/campfire-standard.md` has a fuller summary.

### Toolchain

Track Campfire's `gradle/libs.versions.toml` on GitHub `main`. At the time of writing: Gradle 9.9.4, Kotlin 2.5.0, AGP 9.5.3, Compose Multiplatform 1.13.0, JDK 21, Metro 1.6.1, Circuit 0.40.0, SQLDelight 2.4.1, Store5 5.0.0, Ktor 3.6.3, Coil 3.7.0. kotlinx-datetime is held below 0.9.0 because 0.9.0 breaks R8 on Android. There is no KSP.

Targets: Android (minSdk 31), JVM desktop, iosArm64, iosSimulatorArm64. iosX64 is dropped.

### Modules

```
:app:{android,common,desktop,ios}
:core
:common:{screens,compose,test}
:data:{network,db,...}:*
:features:{name}:{api,impl,ui,test}
:infra:*          cross-cutting infrastructure
:ui:*             shared UI
```

- `api`: interfaces and that feature's screen keys. Depends only on `:core` and other `:api` modules.
- `impl`: bindings and data access. Only the app depends on it.
- `ui`: Circuit presenters and UIs. Depends on `:api` modules, never on `:impl`.
- `test`: hand-written fakes and fixtures. No mocking library.
- New modules are added to `app/common/build.gradle.kts`.

Today's `public` modules become `api`.

### Architecture

- **DI:** Metro, with one `@DependencyGraph(AppScope::class)` per platform, and a `UserScope` that holds a single anonymous session until accounts exist. The usual binding is `@SingleIn(AppScope::class) @ContributesBinding(AppScope::class) @Inject class Impl(...) : Api`. Never bind a function-type typealias; use a `fun interface`.
- **Screens:** one each of `XScreen`, `XPresenter`, `XUi`, `XUiState` (state plus a sealed `XUiEvent`). `@CircuitInject` goes on both the presenter and the UI. The screen and `Navigator` are plain constructor parameters.
- **Data:** offline-first. A repository interface in `api`, a Store-backed implementation in `impl`, and the database as the source of truth. Three model layers: network DTOs, database models and domain models, with mappers between them.
- **Network:** an API interface plus a `KtorXApi` implementation. Every call returns `Result<T>`.
- **Database:** SQLDelight with numbered `.sqm` migrations. A schema change without a migration fails CI.
- **Errors:** `Result` at the network edge, `LoadState` (Loading / Loaded / Error) in UI state.
- **Dispatchers:** inject `DispatcherProvider`; do not reference `Dispatchers.*` directly.

### Decided, pending design docs

These are settled in `docs/roadmap.md`; the design docs carry the detail. Do not build any of them ahead of the accepted doc.

- **Backend:** the mobile apps call a Kotlin Ktor server at `api.deckboxtcg.app`, which holds the Scrydex key and caches responses. They never call Scrydex directly. Desktop is the exception: it uses a Scrydex key supplied by the user.
- **Wire types:** the backend and apps exchange separate, versioned wire types from a shared contract module, not the domain models.
- **Two databases:** a disposable catalog database and a protected user database.
- **Distribution:** mobile ships through Google Play and the App Store only. Desktop does not ship until bring-your-own-key is ready.
- **One module per game.**
- **Accounts and monetization:** a free, ad-supported tier with limited API access and paid subscription tiers are intended. This is direction only; see "Backend, accounts and monetization" in `docs/roadmap.md`.

### Quality

- ktlint through `scripts/ktlint` (no Spotless), two-space indent, 120 columns, trailing commas. This part is already in place; the rules live in `.editorconfig`, which matches Campfire's.
- Tests use kotlin-test, assertk, Turbine, Burst and circuit-test, with fakes from `:test` modules and an in-memory database helper.
- Kover with a 50% line minimum.
- Danger checks for a changelog entry and guards migrations.
