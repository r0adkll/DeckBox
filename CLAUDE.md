# CLAUDE.md

Guidance for Claude Code and other agents working in this repository.

## Project overview

DeckBox is a Kotlin Multiplatform deck-building and collection app for trading card games, with Android, iOS and desktop targets and a Compose Multiplatform UI. Today it supports only the Pokémon TCG, in English and Japanese. Its card data is to come from [Scrydex](https://scrydex.com/docs), which the app cannot reach yet: development builds show a made-up demo catalog, and release builds have none.

The project is in the middle of a large modernization, tracked in [#388](https://github.com/r0adkll/DeckBox/issues/388):

- bring the codebase to the same standard as [Campfire](https://github.com/r0adkll/Campfire);
- move the data source to Scrydex (#440, with 2027-03-01 as a target, not a hard deadline: do not cut scope or skip review to meet it). The client for the previous API, its models and its database are deleted;
- support every game Scrydex offers, and use its pricing data.

**This file has two halves.** "Current state" describes the code as it is, which is what you will find when you open a file. "Target standard" describes where the code is heading. When you write new code, check which phase the module you are touching is in (see `docs/roadmap.md`) before choosing which half applies.

## Rules that always apply

- **Design review comes first.** Any design change (data model, schema, API surface, architecture that departs from Campfire, user-facing behaviour or UI) needs an approved design doc before implementation. The process is in `docs/design/README.md`. Three things are exempt: mechanical work that brings a module to Campfire parity, plain bug fixes, and changes the maintainer has already decided and recorded under Decisions in `docs/roadmap.md`. The Settings rebuild is not exempt: it is user-facing UI, and its design is 0005.
- **No commit attribution.** Do not add `Co-Authored-By` trailers to commits, and do not add "Generated with" lines to commits or pull request descriptions.
- **Never bypass commit signing.** If this checkout is configured to sign commits, never bypass signing. If signing fails, retry a few times over a few minutes, then stop and report.
- **Use the glossary.** `CONTEXT.md` defines the domain vocabulary. Say "expansion", not "set"; "variant", not "printing" or "finish".
- **Spawned agents.** Agents spawned for this workstream state what they could not verify. They never merge a PR, and they mark a design Accepted only when the coordinator tells them the maintainer has approved it.
- **Never commit secrets.** API keys come from Gradle properties (`~/.gradle/gradle.properties` or `ORG_GRADLE_PROJECT_*`), never from files in the repo.
- **The PR base branch is `modern`.** There is no `main` branch.
- **Merging.** The coordinator is the session the maintainer is directing to dispatch and track this workstream. The coordinator may merge mechanical Phase 1 PRs and docs PRs once CI is green and an independent agent has reviewed them. Design doc PRs are merged only after the maintainer's approval. Everything else (including implementation PRs for accepted designs and bug fixes outside Phase 1 tasks) is merged by the maintainer unless they say otherwise. An agent working a single task never merges. Green CI is necessary, not sufficient.
- **Renovate merges by itself.** Minor, patch and digest updates (`renovate.json`) merge without a human or agent review once the required checks pass. Those checks are `code-style`, `android`, `ios`, `desktop` and `danger-pr`. `ios-test` is not one of them, so an update that breaks only the iOS tests shows up after it merges.

## Where to look

| Need | Read |
|---|---|
| Decisions, phases, what is parked | `docs/roadmap.md` (authoritative for decisions) |
| Phase checklist | Issue [#388](https://github.com/r0adkll/DeckBox/issues/388) |
| Phase 1 (modernize) tasks | Issue [#417](https://github.com/r0adkll/DeckBox/issues/417) |
| How design review works, design doc template | `docs/design/README.md` |
| The card model, the two databases, game modules (accepted design) | `docs/design/0001-multi-game-card-model.md` |
| The backend, wire types, direct mode, hosting (accepted design) | `docs/design/0002-scrydex-access-and-proxy.md` |
| Pricing UI at the switch-over (accepted as the switch-over minimum) | `docs/design/0004-pricing-ui.md` |
| Settings, game and language settings, the desktop key (accepted design) | `docs/design/0005-settings.md` |
| Multi-game UX, what a game module supplies, the filter sheet (accepted design) | `docs/design/0006-multi-game-ux.md` |
| UI and settings work the switch-over needs (accepted with 0006) | `docs/design/switch-over-scope.md` |
| The export file format, and what "Delete my data" removes (accepted design) | `docs/design/0007-export-file-format.md` |
| Domain vocabulary | `CONTEXT.md` |
| Signing and notarising the macOS desktop app (opt-in per build; builds are unsigned by default) | `docs/desktop-signing.md` |
| Issue tracker and label conventions | `docs/agents/issue-tracker.md`, `docs/agents/triage-labels.md` |
| Scrydex API reference | `docs/research/scrydex-api.md` |
| The Campfire standard in detail | `docs/research/campfire-standard.md` |
| What the code looked like before modernization, known bugs | `docs/research/deckbox-inventory-2026-12.md` |

## Current state

Phase 1 progress: #392 to #410, #412 and #413 are done. #409 was hop 4: every library is at Campfire's version. #410 moved the entry points to `app/`. The rest is tracked in [#417](https://github.com/r0adkll/DeckBox/issues/417).

### Commands

```bash
# Formatting (ktlint 0.49.1, downloaded and cached by the script). CI runs the check.
scripts/ktlint --check     # verify; exits non-zero on violations
scripts/ktlint --format    # fix in place

# Tests. See "Where the tests are" below.
./gradlew jvmTest
./gradlew iosSimulatorArm64Test                       # needs a Mac with an iOS simulator runtime
./gradlew testAndroidHostTest                         # the shared tests on Android
./gradlew -p gradle/build-logic :convention:test       # the convention plugins

# Builds, as CI runs them
./gradlew :app:android:build lint -x :app:android:assemble -x :app:android:bundle
./gradlew :app:desktop:packageDistributionForCurrentOS
./gradlew :app:ios:linkDebugFrameworkIosSimulatorArm64

# The server alone, without the app or an Android SDK, as the `backend` CI job builds it.
./gradlew -Pdeckbox.serverOnly=true :backend:contract:build :backend:scrydex:build :backend:server:build

# The iOS app (deployment target iOS 17.5). CI builds it for a simulator in the `ios` job, on pull requests and on `modern`.
# The Xcode build runs Gradle itself, on whatever JDK it finds.
xcodebuild -project app/ios/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'generic/platform=iOS Simulator' ARCHS=arm64 CODE_SIGNING_ALLOWED=NO build
```

Run Gradle on JDK 21.

Known problems with these commands:

- **iOS CI is split.** Pull requests run only `ios`, which builds the simulator app with `xcodebuild` (Debug, unsigned): it compiles the shared main code for iOS and links it, but does not compile or run any iOS test. `ios-test` runs `iosSimulatorArm64Test` and links the debug simulator framework. It runs on every push to `modern`, nightly, and when CI is started by hand. A failure there turns the `modern` run red and opens an issue, or comments on the open one. If you change `iosMain`, or add shared code or tests that may behave differently on Kotlin/Native, run `./gradlew iosSimulatorArm64Test` yourself, or run `gh workflow run build.yml --ref <branch>`.
- **The server has its own workflow**, `backend.yml`. Its `backend` job builds and tests `:backend:*` with the server-only switch, on every push to `modern` and on a pull request that changes the server or something its build reads (the list is in the `backend-changes` job; add to it when the server build comes to read another file). On other pull requests `backend` is skipped. It is not a required check.
- CI does not link the release framework, build for a device or launch the app.
- Kotlin/Native incremental compilation is off (`kotlin.incremental.native=false`), as in Campfire. With it on, an iOS link could fail with `Unknown dependent library DeckBox...` after a module was removed or renamed. An iOS link is slower without it.
- Library modules have a single Android variant, so there are no `debug` or `release` tasks in them. Their Android tests run once, with `testAndroidHostTest`, and `lintAndroidMain` checks their Android code. Only `:app:android` has `testDebugUnitTest` and `lintDebug`, and it has no tests.
- Only runs on `modern` write the CI caches (the Gradle user home with its build cache, and `~/.konan`). Pull requests restore them. The macOS jobs append `.github/ci-macos.gradle.properties` to the runner's Gradle properties, because those runners have 7 GB of memory and the values in `gradle.properties` are for developer machines. The `android` and `desktop` jobs do the same with `.github/ci-linux.gradle.properties` (16 GB runners), and time out after 25 minutes. Pushes to the integration branch `phase3/switch-over` run the same jobs as pushes to `modern`, including `ios-test`, but write neither cache, open no issue when `ios-test` fails, and cancel the older run of that branch.
- The configuration cache is on. After an edit to a build file or to `gradle/build-logic`, the first run stores a new entry. Build code must not read `project` inside a task action.
- `scripts/ktlint` covers `**/src/**/*.kt` and every `*.kts`, including `gradle/build-logic`. It skips `thirdparty/` and `*PagingSource.kt` files under an `impl` directory, as Spotless did. It needs a JDK on the `PATH` and network access on first use.
- `scripts/pre-push` only runs `scripts/ktlint --check`. It does not stash, reformat or commit, so it is safe with shared worktrees. `./gradlew bootstrap` copies it into `.git/hooks`, which works in the main checkout only, not in a linked worktree. The hook is installed in the shared git directory, so it applies to every linked worktree. Agents do not need the hook: run `scripts/ktlint --check` before pushing.
- The CI `code-style` job is check-only. It never pushes formatting fixes to a branch. When it fails it uploads the fixes as the `ktlint-patch` artifact.
- Licence headers are not enforced by any tool. Keep the existing header on files that have one, and do not add or rewrite headers in bulk.
- Danger runs on pull requests and warns when source changes come without a `CHANGELOG.md` entry, unless the PR title contains `#trivial`. It also warns about large PRs, "WIP" in the title, and new changelog entries without a platform tag (`- [iOS] ...`) in a PR that only touches some platforms. It fails a change to a `.sq` file of `:data:db:user` that comes without a `.sqm` migration, unless the PR has the `ignore-db-change` label (for a change to queries only).
- Warnings are errors for every Kotlin compile task (`build.gradle.kts`) except `compileIosMainKotlinMetadata`, where Compose Multiplatform and AndroidX libraries share names, so dependency bumps tend to break the build.

### Stack

| Area | Today |
|---|---|
| Gradle / AGP | 9.9.4 / 9.5.3. Library modules use `com.android.kotlin.multiplatform.library`; AGP compiles Kotlin itself, so there is no `kotlin-android` plugin |
| Kotlin | 2.5.0. There is no KSP |
| Compose Multiplatform | 1.13.0 and Material 3 1.13.0 (its own catalog version, since the two can be released apart), with the `org.jetbrains.kotlin.plugin.compose` compiler plugin. `compose-stability.conf` lists the model classes the compiler treats as stable |
| JDK toolchain | 21 |
| Android SDK | compile 37.1, target 36, min 31. Gradle downloads the platform if it is missing |
| Presentation | Circuit 0.40.0. Screens extend `BaseScreen`, which is a `ParcelableScreen`; Circuit throws when it saves a screen or result that is not one. A screen below the top of the back stack is not composed, so its state must be saveable or retained to survive |
| Paging | AndroidX Paging 3.5.3 (multiplatform) |
| Dates | kotlinx-datetime 0.9.1-0.6.x-compat, with `Instant` and `Clock` from `kotlin.time` |
| DI | Metro 1.6.1, a compiler plugin that also generates the Circuit factories. See "Dependency injection" below |
| Network | Ktor 3.6.3 with OkHttp 5.5.1 |
| Database | SQLDelight 2.4.1 with synchronous generated code (no `generateAsync`; it would mean rewriting the DAOs), Store5 5.0.0 |
| Images | Coil 3.7.0 with its Ktor 3 fetcher, configured in `CoilAppInitializer` |
| Strings | Compose Multiplatform resources, one `composeResources/values/<module_path>_strings.xml` per module (`decks_ui_strings.xml`, `common_compose_strings.xml`). The generated `Res` class is internal, so a string that two modules need is declared in both, as in Campfire |
| Formatting | ktlint 0.49.1 through `scripts/ktlint` |

Targets: Android, JVM desktop, iosArm64, iosSimulatorArm64.

Versions are in `gradle/libs.versions.toml`: kebab-case keys, every entry uses `version.ref`, and no comments on dependency lines. The reasons for a version go here:

- **kotlinx-datetime:** skip 0.9.0, which breaks R8 on Android. 0.9.1 fixed it. The `-0.6.x-compat` variant is the one Campfire uses.
- **material-icons-extended:** 1.7.3 is its last release, so it has its own version.
- **Circuit:** Metro adds `circuit-codegen-annotations` 0.33.0, which holds only annotations. Everything else from Circuit is at the catalog version.
- **target SDK:** stays at 36. Moving to 37 is a separate decision.

Two Compose APIs are deprecated but still used, with `@Suppress("DEPRECATION")`: the `headlineContent` overload of `ListItem`, because its replacement changes the layout, and the value-based `BasicTextField`, because its replacement needs a `TextFieldState`.

Add a class to `compose-stability.conf` only if it is immutable data.

### Module layout

```
:app:android                    Android app: activity, Android DI graph
:app:common                     root UI, shared DI, navigators; aggregates every impl and ui module
:app:desktop                    desktop app (plain JVM module): Main.kt, desktop DI graph and its tests
:app:ios                        iOS framework (`app_ios`): view controller, iOS DI graph; the Xcode project is beside it
:core                           domain models, DI scopes, logging (`bark {}`), dispatchers
:common:{screens,compose}      `CatalogNotice` in `:common:compose` is what a screen says when the catalog cannot be asked (design 0005), and `CatalogStatusPresenter` tells it when. `ErrorView` is for every other failure. `DeviceFormats` there writes dates, times and numbers in the device's locale
:common:test                    shared test helpers: test dispatchers, `testCatalog { }` and `testDatabases { }` (the user and catalog databases together), both in memory
:data:network:api               CatalogApi (design 0002), whose real implementations are not bound yet, `ChargedFailures`, which a *Retry* button tells what may be sent again (through `CatalogStatus.forget`), and direct mode's key store, daily limit and `CreditCosts` (`network.direct`, designs 0002 and 0005), of which the app graphs bind the versions that do nothing, except for the desktop app's key store
:data:network:impl              the app's Ktor `HttpClient`, which only waits for `BackendCatalogApi`. Its Ktor engines are also the ones Coil loads images with, so the module cannot go
:data:network:demo              temporary: `DemoCatalogApi`, a made-up catalog in memory, and `DemoImageFetcher`, which draws its images. Development builds bind it. Removed by the last PR of #440
:data:network:direct            direct mode (designs 0002 and 0005), for JVM and Android because iOS must never link it. `DirectCatalogApi` is the catalog from Scrydex. No app graph binds it until the rest of #431 and #500. `PaidRequests` is the only way to send a request that can cost credits: it reserves them from a `CreditLedger` (which #500 implements), counts what was spent and does not repeat a failure that was paid for until it is forgotten (`ChargedFailures`), the request is made `askedByUser` or a key is saved. Never call `ScrydexApi` for the catalog any other way. Desktop only: `DesktopScrydexCredentialStore` over a `SecretStore`, and the key check, a free request. Only :app:desktop links the module. Its tests use `FakeScrydexApi`, or the real client against `ScrydexServer` on the same machine, and never Scrydex
:data:network:test              FakeCatalogApi, FakeScrydexCredentialStore, FakeDirectModeUsage and wire-type JSON fixtures
:data:db:catalog                the disposable catalog database (design 0001). Change its schema only with a bump of `CATALOG_CONTENT_VERSION`
:data:db:mapping                wire types to catalog rows and domain types, the only builder of card and expansion keys (design 0001), and `CatalogStore`, a Store over the catalog; only the card and expansion repositories use it. Snapshots are mapped in :data:db:user
:data:db:user                   the user database of design 0001, its drivers, reader and single writer; only the repositories in the features' `user` packages use it
:features:{name}:{api,impl,ui}
:ui:{browse,filter}             `ui.filter.sheet` is the filter sheet (design 0006): `FilterPresenter` and `FilterSheet` are its entry points, and a screen searches with `FilterUiState.applied`. Browse and expansion detail use it. A filter that the screen itself sets is a `FixedFilterChip` at the top of the sheet. `AppliedFilters` is the row of removable chips under the search bar of Browse and the card picker. In Browse `FilterUiState.applied` is ahead of the results during the pause after a change: `rememberStartedSearch` decides when a search starts, and everything about the results comes from the started search. While `isSearchPending`, the old results must make no request (`isPaused` on `CardGrid` and its notices), because in direct mode it would cost a credit
:ui:pricing                     `PriceCard`, `ValueSummary` and `formatMoney` (design 0004). Card detail shows the price card; `CardPricesPresenter` in `:features:cards:ui` decides when to fetch, which in direct mode is only for a card that the user opened (not one they swiped to) and whose prices are not stored. The deck and booster pack builders show the value summary; `ValuePresenter` here decides when to fetch, which in direct mode is never without a tap. Both take what blocks the catalog from `CatalogStatusPresenter` and turn it into a `RefreshOffer` with `CatalogStatus.refreshOffer`. The packaged desktop app formats amounts and dates with the `jdk.localedata` module, which tests cannot miss because they run on a full JDK
:games:api                      GameDefinition, deck rules' types, and the plain data shared screens draw: deck sections, counters, pickers, related cards, filter presentation (designs 0001 and 0006)
:games:public-ui                GameUi, the Compose contract a game implements, with GameScope and LocalGameUi (design 0006). `rememberBuilderSlots` passes its symbols and wording to `SectionBuilder` and `SectionList` in `:common:compose`, which cannot depend on this module
:games:pokemon:impl             Pokémon's definition, deck rules and presentation data; only :app:common depends on it, and everything else reads it through GameDefinitions in :games:api. PokemonLabels (keys, arguments, tips) and PokemonIssueCodes.all list what the game's ui module must word
:games:pokemon:ui               Pokémon's GameUi: symbols, the attributes block and wording; only :app:common depends on it. Screens get it through LocalGameUi
:backend:contract               wire types, CardQuery, search schemas (design 0002); the app's catalog modules and :games:api use it. `src/queryFixtures` has the search queries that every query builder and search is tested against, with the `q` that direct mode sends for each
:backend:scrydex                the Scrydex client, `ScrydexApi`, and its DTOs, for the server and direct mode (design 0002). JVM and Android only, because iOS must never link it. `toCardDto` and `toExpansionDto` in its `mapper` package turn them into wire types, with English values for Japanese cards. `CardQuery.toScrydexQuery()` in its `query` package is the only place that writes a search in Scrydex's `q` syntax, and it refuses what Scrydex was seen to get wrong. Direct mode uses it (`:data:network:direct`), and the server will. It sends each request once, because a failed one costs a credit too. Its test answers are written by hand: never commit a real one until Scrydex allows it
:backend:server                 the Ktor server, `/healthz` and `/v1/config` so far, and its Postgres schema, whose migrations are never edited once merged (see its README); not part of the app (app.deckbox.ktor.server)
:infra:secrets:{api,impl,test}   plain JVM modules (design 0005): SecretStore and the store that keeps secrets for this run only, which every system uses until its own store exists and is switched on with the Gradle property `deckbox.desktop.secretStore` (#497 to #499). Only :app:desktop links impl
:thirdparty:shimmer             vendored
```

Features: `expansions`, `cards`, `boosterpacks`, `decks` (also `public-ui`), `collection`, `sharing` (no `ui`), `settings`.

- `api` holds interfaces, `impl` holds implementations, `ui` holds Circuit presenters and UIs. The `public` modules were renamed to `api` in #421.
- Every feature also has a `test` module with hand-written fakes of its `api` interfaces. Only test source sets may depend on `test` modules.
- `:features:decks:public-ui` keeps its module name and holds the package `app.deckbox.features.decks.api.ui`.
- A Circuit screen key lives in the `api` module of the feature that owns it, in the `screen` package. `Screens.kt` in `:common:screens` holds the base classes and the cross-feature keys: `RootScreen`, `UrlScreen` and `OverlayResultScreen`, which no feature owns; `BrowseScreen`, whose module has no `api`; and `BoosterPackBuilderScreen` and `BoosterPackPickerScreen`, because other features open them.
- A module with screen keys applies `app.deckbox.android.library` and `app.deckbox.parcelize`. Without an Android target its keys would not be `Parcelable`, and Circuit would throw when it saves them.
- Screen keys hold ids and keys, never models. A root screen's key is a `GameScreen`, and `Home` builds the tabs from the root key's game. `firstBackStack()` in `:app:common` is every platform's first stack. A screen in an overlay returns ids and names, not models.
- Parcelize does not support value classes. A screen that holds a `CardKey` or an `ExpansionKey` needs `@CommonTypeParceler<CardKey, CardKeyParceler>` or the expansion one. Add a new or changed key to `BackStackRestoreTest` in `:app:common`, which saves it through a real `Parcel` on Android.
- `.idea/fileTemplates` has "Circuit Screen" and "Store Object" templates, which Android Studio lists in its New menu. The Circuit one imports its key from `:common:screens`; change that to the feature's `api` package.
- A new `impl` or `ui` module is added to `app/common/build.gradle.kts`.
- The code in `:app:common`, and the desktop and iOS graphs, keep the package `app.deckbox.shared` from the old `:shared` module.
- `:app:desktop` and `:infra:secrets:*` are not multiplatform, so their test task is `test`. The build files of `:app:desktop` and `:infra:secrets:impl` add a `jvmTest` alias, so `./gradlew jvmTest` runs their tests too.
- Source directories follow their packages. The directories that had literal dots in their names were fixed in #421.
- Convention plugins are in `gradle/build-logic/convention`, with ids `app.deckbox.{root,multiplatform,multiplatform.jvm,compose,di,ui,kotlin.android,kotlin.jvm,ktor.server,android.application,android.library,android.test,parcelize}`. Apply `android.library` before `multiplatform`, which adds the Android target only if it finds the plugin. `multiplatform.jvm` is the same without the iOS targets.

### Dependency injection

- Every module that declares or contributes bindings, or creates a graph, applies `id("app.deckbox.di")`. `app.deckbox.ui` applies it for UI modules.
- **Scopes nest:** `AppScope` > `UserScope` > `UiScope`.

  | Scope | Component | Holds |
  |---|---|---|
  | `AppScope` | `AndroidAppComponent`, `DesktopApplicationComponent`, `IosApplicationComponent`, one `@DependencyGraph` per platform | HTTP client, `CatalogApi`, the catalog database and its card and expansion repositories, image loading, the preferences store, `ThemeSettings`, dispatchers |
  | `UserScope` | `UserComponent` | The user database, decks, booster packs, collection, favorites, `DisplaySettings`, `GameSettings`, deck export |
  | `UiScope` | `ActivityComponent`, `WindowComponent`, `HomeUiControllerComponent` | `Circuit`, every presenter and UI, `ShareManager`, the root content |

- `UserComponent` and the `UiScope` components are `@GraphExtension`s whose factories are contributed to the parent scope. In Campfire the UI components are children of `AppScope`; here they are children of `UserScope`, because presenters need both `ShareManager`, which needs the activity, and user data.
- `AppInitializers.initialize()` creates the `UserComponent` with `UserSession.Anonymous` before anything else runs, using the session id that `SessionSettings` keeps in the app-wide store, and `UserComponentManager` keeps it in `ComponentHolder`. Entry points get their component with `ComponentHolder.component<ActivityComponent.Factory>()`.
- **Two settings stores.** `ObservableSettings` and `CoroutineScope` are bound once per scope and injected with Metro's `@ForScope(AppScope::class)` or `@ForScope(UserScope::class)`. The `UserScope` store is the app-wide one with every key prefixed with `user:<sessionId>:`. Never call `clear()` on the app-wide store: it holds the session id. A per-user key is at most 38 characters, because desktop rejects keys over 80.
- The card pager shows the stored cards of an expansion or a search (`CatalogCardRepository.observeListedCards`) and fetches the next page only near its end (`fetchNextPage`). Card detail's related rows are searches, so in direct mode they show only what is stored, and a row that is not offers to load it with its cost.
- `@CircuitInject(XScreen::class, UiScope::class)` goes on both the presenter and the UI function. Presenters are plain `@Inject` classes: the screen and `Navigator` are ordinary constructor parameters.
- Each game contributes its `GameDefinition` into a `Map<Game, GameDefinition>` in `AppScope` with `@ContributesIntoMap` and `@GameKey`, and its `GameUi` into a `Map<Game, GameUi>` the same way. The `:games:api` and `:games:<game>:impl` build files turn Metro's Circuit code generation off, because it adds the Compose runtime. A presenter must not take one of these maps as a constructor parameter: its generated Circuit factory then fails with a `ClassCastException` when it is created (Metro 1.6.1). Take `GameDefinitions` from `:games:api`, the shared lookup by game, or put another map in an `@Inject` class like it. `DesktopGraphTest` creates every presenter, so it catches this.
- Other assisted injection uses `@AssistedInject` and an `@AssistedFactory fun interface`. Metro reads `() -> T` as a provider and does not tell typealiases apart, so never bind a function typealias.
- `./gradlew :app:desktop:compileKotlin -Pdeckbox.metro.reports=true --rerun` writes the desktop graph to `app/desktop/build/reports/metro`.

### Things that will surprise you

- **What is special to a game belongs in its `:games:<game>:*` modules.** The domain model, both databases, the repositories and the shared widgets work for any game (`docs/design/0001-multi-game-card-model.md`), and Pokémon is the only one with a definition. A shared screen asks `GameDefinitions` and `LocalGameUi`, and never looks for Pokémon.
- **The desktop app keeps its databases in the OS application-data directory** (`DeckBox`); tests give the graph a temporary one. A `deckbox.db` there or in the app's storage on a phone is from a build before #440. Nothing opens or deletes it.
- **Cards and expansions come from `CatalogCardRepository` and `CatalogExpansionRepository`,** in the `catalog` packages of `:features:cards` and `:features:expansions`, over `CatalogApi` and `:data:db:catalog`. Expansion detail lists the expansion itself, and searches within it only while the user has a filter on, because a search costs a credit in direct mode. How long data counts as fresh is in `CatalogFreshness` alone. `CatalogMode`, which follows `SettingsCapabilities.dataSource`, decides whether stale data is fetched again without being asked: in direct mode it never is, because each request costs the user a credit. A refresh that the user asks for there fetches every stored page of a listing again, each of which stays until its new one is there, and its button names the cost of all of them (`CardListingFetcher.refreshStored`).
- **Every catalog call goes through `GatedCatalogApi`.** It fails a call without sending it when this build has no catalog, when direct mode has no readable key, and at the daily credit limit. `CatalogConnection` in `:core` says which. A screen injects `CatalogStatusPresenter`, shows `CatalogErrorView` only where nothing is stored, and never offers a way to settings that do not list the key's page. When a block ends, a screen repeats its request through `OnCatalogUnblocked` or `RetryOnceUnblocked`. In direct mode they do so only if the user saved a key or raised the limit, never because a new day started the count again, and only if the block is why the request failed (`repeatsOnceUnblocked`), because any other failure may have been charged. Retry names its cost there: `CatalogStatus.retryAfter` gives the `RetryOption` of a failure, and there is no button after a `CatalogRefusedException`, which direct mode returns for a request that would fail again. The demo catalog is always open, so on desktop these states show only in a packaged app.
- **`CatalogApi` is a stand-in until #440 is done.** `CatalogApiComponent` in `:app:common` binds `DemoCatalogApi` when `ApplicationInfo.debugBuild` is true and `UnavailableCatalogApi`, whose every call fails, when it is not. That is `BuildConfig.DEBUG` on Android, `Platform.isDebugBinary` on iOS, and on desktop any run that is not from a packaged app. Demo cards are stored in the databases like real ones: raise `CATALOG_CONTENT_VERSION` when the demo catalog is removed.
- **Card detail does not use `observeCard`.** It reads what is stored and fetches through `refreshPrices`, which brings the card too, leaves out cards reported missing and is finished even if the user leaves the screen. A retry of a missing card goes through `refresh`.
- **A card can have near-mint prices in two currencies.** `valuationCurrency` in `:core` decides which one it counts in, for the card before the variant: JPY for a Japanese card, USD for an English one, and the other if that is missing. `nearMint` and `nearMintPrice` take its result. Never pick a near-mint row another way, and never add totals in two currencies.
- **Cards are drawn with `CardTile`, `CardGrid` and `CardList`** in `:common:compose`. The key of a lazy item is `card.key.value`: Android cannot save a `CardKey` in a `Bundle`.
- **Text printed on a card is tagged with its language.** Draw a printed name or an expansion's name with `printedText`, describe an image of a card with `spokenName`, and show `englishNameBeside` next to it (`PrintedNames.kt` in `:common:compose`). Such a description is set as text, because a content description cannot have a language, so a test finds a Japanese card with `onNodeWithText`. `CardTile(showLanguage = true)` draws the "JA" badge, only in lists that mix languages: decks, booster packs and favorites.
- **The repositories of user data,** over `:data:db:user`, are in the `user` packages of the features and bound in `UserScope`. The deck builder fetches nothing but prices: a tip shows the card it suggests only if that is stored. The repositories read snapshots, so they never need the catalog, and only `refreshPrices` on the deck and booster pack repositories makes a request. A builder calls it by itself, once, only when `observePriceRefresh` is `Automatic`, which it never is in direct mode, and the catalog is not blocked; `ValuePresenter` in `:ui:pricing` does that for both. `UserComponentManager` calls `UserCardRepository.keepCurrent()` once for each session, off the main thread, because creating the repository opens both databases: it purges, repairs snapshots and refreshes them as cards are fetched. New decks and booster packs are drafts in memory until their first change; "Delete my data" must also call `clearDrafts()` on both repositories. Deck checks are kept in memory by the deck's `updated_at` and its newest snapshot, so every write to a deck must move `updated_at` forward. The list's format tags come from those checks through `observeFormatTag`, only for the decks on screen unless the legality order is chosen.
- **Deck text assumes how Scrydex forms ids.** `DecklistIds` in `:features:decks:impl` turns an expansion and a number into a card id, for import and export alike. It is provisional until #425, and the only place that may do so. The importer looks up all cards together once typing stops. In direct mode that pass (`DeckTextParser.parse`) reads only what is stored, and the requests are made when the user presses Import (`lookUp`), whose button names their cost (`DeckSpec.lookUpCost`). A request that fails leaves its lines unchecked and sets `DeckSpec.isLookUpFailed`: only an answer can mark a card as not found.
- **A row of a game this build does not know must not break a list.** A newer version of the app may have written it. In `:data:db:user` its adapters throw, so read a query that can return rows of any game with `decodeAsList` or `decodeAsOneOrNull`, which skip and log it, and never with `executeAsList`. Test it with `insertUnknownGameRows()`.
- **`:data:db:user` has migrations.** After a schema change, add `<current version>.sqm` under its `sqldelight/migrations`, then run `:data:db:user:generateCommonMainUserDatabaseSchema` and commit the new `databases/<version>.db`. Never change a dump or migration that is merged. `verifySqlDelightMigration` checks them, and `jvmTest` runs it. Migrations run with foreign keys off. Its tests use the real driver of each platform, with Robolectric on Android.
- **Where the tests are**: model tests in `:core`, screen key tests in `:features:cards:api`, presenter tests in every feature's `ui` module and in `:ui:browse`, back stack and tab row tests in `:app:common`, settings tests in `:features:settings:impl` and `:features:settings:ui` (its `jvmTest` has Compose UI tests), import/export tests in `:features:decks:impl`, tests of the deck rules in `:games:api` and `:games:pokemon:impl`, Compose UI tests (`runComposeUiTest`, in `jvmTest`) in `:common:compose`, `:games:public-ui`, `:games:pokemon:ui`, `:ui:browse`, `:ui:filter`, `:ui:pricing`, `:features:expansions:ui` and `:features:collection:ui`, a DI graph smoke test in `:app:desktop`, and tests over the real databases in `:data:db:*` and, built on `testDatabases { }` and `testCatalog { }`, in the features' `impl` modules. Tests use kotlin-test and assertk; `:common:test` and the `test-common`, `test-impl` and `test-ui` catalog bundles are the shared stack.
- **`tournament` and `playtest` are gone.** They were removed from the build in #420 and stay in git history.
- **Settings has three panes: Games and languages, Appearance and, on desktop only, Scrydex connection** (`ScrydexPane`, with `ScrydexConnection` behind it). That one is listed where the build has `keyEntry` and the bound `ScrydexCredentialStore` says `acceptsKeys`. On desktop a key is kept until the app quits and can be checked, but nothing else uses it until #431, and the daily limit goes back to "No limit" until #500. **Saving a key there sends a real request to Scrydex,** so use fakes in tests, and block the network when you try the pane by hand. `GameSettings` stores the card languages that are on, and the language last searched in, which the switch on Browse, Expansions and the card picker reads and writes (`LanguageScopeSwitch`). The switch is drawn only while a game has more than one language on. A screen that lists one language starts at the top in another one: key its scroll state on the language. A pane is an entry in `SettingsPanes` plus its content (and its line in the list) in `SettingsUi`; what a platform supports comes from `SettingsCapabilities`, which each app graph provides. State that costs I/O goes through `ShownPage.collectWhileShown`.
- **Escape goes back only in settings.** On desktop `PlatformBackHandler` does nothing, so `Main.kt` turns Circuit's back handler on for `SettingsScreen` alone; elsewhere Escape would skip an open filter or sheet.
- **Known bugs** are listed in `docs/research/deckbox-inventory-2026-12.md`. Check there before diagnosing odd behaviour in the data layer.

## Target standard

DeckBox follows Campfire. When this section is not specific enough, read Campfire's code and its `CLAUDE.md` on GitHub `main`; do not rely on Campfire's `docs/architecture`, which lags its code. `docs/research/campfire-standard.md` has a fuller summary.

### Toolchain

Track Campfire's `gradle/libs.versions.toml` on GitHub `main`. At the time of writing: Gradle 9.9.4, Kotlin 2.5.0, AGP 9.5.3, Compose Multiplatform 1.13.0, JDK 21, Metro 1.6.1, Circuit 0.40.0, SQLDelight 2.4.1, Store5 5.0.0, Ktor 3.6.3, Coil 3.7.0. kotlinx-datetime 0.9.1; 0.9.0 is skipped because it breaks R8 on Android. There is no KSP.

Targets: Android (minSdk 31), JVM desktop, iosArm64, iosSimulatorArm64. iosX64 is dropped.

### Modules

```
:app:{android,common,desktop,ios}
:core
:common:{screens,compose,test}
:data:network:{api,impl,direct,test}    CatalogApi and its backend, direct-mode and fake implementations (design 0002)
:data:db:{catalog,user,mapping}         the two databases and the wire type to DB to domain mappers (design 0001)
:games:api              game definitions and the data shared UI draws; no Compose (design 0006)
:games:public-ui        the Compose contract a game's UI implements (design 0006)
:games:<game>:{impl,ui} one module group per game: rules, filters and formats in impl (no Compose), UI in ui
:games:test             a fake second game for tests of shared screens (design 0006)
:backend:{contract,scrydex,server}      wire types and search schemas; Scrydex client and mapper; the Ktor server (design 0002)
:features:{name}:{api,impl,ui,test}     includes :features:settings (design 0005)
:features:userdata:{api,impl,test}      export and delete of user data (design 0007)
:infra:*          cross-cutting infrastructure; :infra:secrets:{api,impl,test} is design 0005's
:ui:*             shared UI; :ui:pricing is design 0004's
```

The modules are laid out in design 0001 section 10, design 0002 ("Module layout" and "Client side"), design 0004 section 9, design 0005 section 1, design 0006 section 3 and design 0007 section 10. The `:games:test` and `:features:userdata:*` modules do not exist yet.

- `api`: interfaces and that feature's screen keys. Depends only on `:core`, `:common:screens` and other `:api` modules.
- `impl`: bindings and data access. Only the app depends on it.
- `ui`: Circuit presenters and UIs. Depends on `:api` modules, never on `:impl`.
- `test`: hand-written fakes and fixtures. No mocking library.
- The `:games:*` modules have their own dependency rules; see design 0006 section 3.
- New modules are added to `app/common/build.gradle.kts`, except `:backend:server`, `:backend:scrydex`, `:data:network:direct` and `:infra:secrets:impl`; see designs 0002 and 0005.

### Architecture

- **DI:** Metro, with one `@DependencyGraph(AppScope::class)` per platform, and a `UserScope` that holds a single anonymous session until accounts exist. The usual binding is `@SingleIn(AppScope::class) @ContributesBinding(AppScope::class) @Inject class Impl(...) : Api`. Never bind a function-type typealias; use a `fun interface`.
- **Screens:** one each of `XScreen`, `XPresenter`, `XUi`, `XUiState` (state plus a sealed `XUiEvent`). `@CircuitInject` goes on both the presenter and the UI. The screen and `Navigator` are plain constructor parameters.
- **Data:** offline-first. A repository interface in `api`, a Store-backed implementation in `impl`, and the database as the source of truth. Three model layers: network models, database models and domain models, with mappers between them. For the catalog the network models are design 0002's wire types, and catalog search is online only.
- **Network:** an API interface plus a `KtorXApi` implementation. Every call returns `Result<T>`. For the catalog the real names are `CatalogApi`, `BackendCatalogApi` and `DirectCatalogApi`; see "Client side" in design 0002.
- **Database:** SQLDelight with numbered `.sqm` migrations. A schema change without a migration fails CI. Under design 0001 this applies to the user database; the catalog database has no migrations and is replaced by a new versioned file instead.
- **Errors:** `Result` at the network edge, `LoadState` (Loading / Loaded / Error) in UI state.
- **Dispatchers:** inject `DispatcherProvider`; do not reference `Dispatchers.*` directly.

### Decided, not yet built

These designs are accepted and carry the detail. Read the relevant one before touching anything it covers:

- [`docs/design/0001-multi-game-card-model.md`](docs/design/0001-multi-game-card-model.md): the multi-game card model, the two databases, card snapshots, prices, game modules and the switch-over.
- [`docs/design/0002-scrydex-access-and-proxy.md`](docs/design/0002-scrydex-access-and-proxy.md): the backend, its API and wire types, search, direct mode, the credit ledger, the admin page, hosting and rollout.
- [`docs/design/0004-pricing-ui.md`](docs/design/0004-pricing-ui.md): the pricing UI, accepted as the switch-over minimum.
- [`docs/design/0005-settings.md`](docs/design/0005-settings.md): the settings rebuild.
- [`docs/design/0006-multi-game-ux.md`](docs/design/0006-multi-game-ux.md): multi-game UX.
- [`docs/design/0007-export-file-format.md`](docs/design/0007-export-file-format.md): the export file, saving and sharing it, and "Delete my data". Both come before the first public release, after the switch-over.
- [`docs/design/switch-over-scope.md`](docs/design/switch-over-scope.md): the shared list of UI and settings work for the switch-over.

Build these only through their implementation issues, in the order each doc's Rollout gives. If implementation shows a design is wrong, stop and open a PR that amends the doc; do not quietly diverge from it.

- **Backend:** the mobile apps call a Kotlin Ktor server at `api.deckboxtcg.app`. It holds the Scrydex key, keeps a scheduled, synced copy of the catalog and current prices in Postgres, and answers every app request from that copy. The mobile apps never call Scrydex directly.
- **Direct mode:** the app calls Scrydex itself, through the same client and mapper the backend uses. In design 0002's words, "Direct mode exists on desktop and in Android debug builds": desktop uses a key the user supplies, and Android debug builds use a developer key from Gradle properties. It is never in release mobile builds and never on iOS ("iOS never links `:backend:scrydex`"). Direct mode is built first; the backend is built in parallel once the contract module exists.
- **Wire types:** the backend and apps exchange separate, versioned wire types from a shared contract module (`:backend:contract`), not the domain models.
- **Two databases:** a disposable catalog database and a protected user database, emptied only when the user asks to delete their data (design 0007). The user database keeps a snapshot of every card the user has touched, so decks work with the catalog absent.
- **One module group per game,** laid out like a feature: `:games:<game>:impl` (rules, filters, formats; no Compose) and `:games:<game>:ui`, beside `:games:api` and `:games:public-ui`; see design 0006 section 3. Filter options are bundled in each game's search schema in the contract module; game modules add presentation only.
- **Hosting and release:** Fly.io for release. Until then the maintainer self-hosts the backend for testing. The official public mobile release waits for Scrydex's written confirmation of its terms; private and tester builds may use the backend meanwhile.
- **Distribution:** mobile ships through Google Play and the App Store only. Desktop does not ship until direct mode is complete.
- **Accounts and monetization:** a free, ad-supported tier with limited API access and paid subscription tiers are intended. This is direction only, with no accepted design yet (design 0003); do not build any of it. See "Backend, accounts and monetization" in `docs/roadmap.md`.

### Quality

- ktlint through `scripts/ktlint` (no Spotless), two-space indent, 120 columns, trailing commas. This part is already in place; the rules live in `.editorconfig`, which matches Campfire's.
- Tests use kotlin-test, assertk, Turbine, Burst and circuit-test, with fakes from `:test` modules and an in-memory database helper.
- Danger checks for a changelog entry and guards migrations.
