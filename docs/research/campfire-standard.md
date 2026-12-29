# The Campfire standard

Surveyed 2026-12-29. [Campfire](https://github.com/r0adkll/Campfire) is the reference for how DeckBox should be structured.

**How to read this.** The survey read files only: no builds were run. It read a checkout that was 42 commits behind GitHub `main` (at commit `b4070661`, 2026-12-16) and diffed key files against GitHub `main` (`e39fad6e`, 2026-12-29); differences are in the "GitHub main" column. Everything is verified by reading files unless marked **[inferred]** or **[not checked]**. Paths are relative to the Campfire repository root.

This is a snapshot. Campfire moves quickly, so read its code on GitHub `main` before copying a version number or a file.

## Read these first

1. **Campfire's docs lag its code.** Its `CLAUDE.md` names older Kotlin and Compose versions than the catalog. `docs/architecture/DATA_LAYER.md` and `DI_GRAPH.md` are stubs. `MODULARIZATION.md` names modules that are not in `settings.gradle.kts`. Use the code and `CLAUDE.md` as the standard, not `docs/architecture`.
2. **No commit attribution.** Campfire's `CLAUDE.md` says not to co-sign commits. DeckBox follows the same rule.
3. **No KSP.** DI and Circuit code generation both come from the Metro compiler plugin.

## Toolchain (`gradle/libs.versions.toml`)

| Item | Surveyed checkout | GitHub main |
|---|---|---|
| Gradle | 9.9.4 | same |
| Kotlin | 2.4.21 | **2.5.0** |
| AGP | 9.5.3 | same |
| Compose Multiplatform | 1.13.0 | same |
| JetBrains Compose Material3 (expressive) | 1.12.0-alpha03 | **1.13.0** |
| Material3 adaptive | 1.3.0 | same |
| KSP | none | none |
| Metro | 1.6.1 | same |
| Circuit | 0.40.0 | same |
| SQLDelight | 2.4.1 | same |
| Store5 | 5.0.0 | same |
| Ktor | 3.6.2 | **3.6.3** |
| Coil 3 | 3.6.3 | **3.7.0** |
| androidx paging | 3.5.3 | same |
| coroutines / serialization-json | 1.11.0 / 1.13.0 | same |
| kotlinx-datetime | 0.8.0-0.6.x-compat | same, **held below 0.9.0** |
| multiplatform-settings | 1.3.0 | same |
| Burst / Turbine / assertk | 2.15.0 / 1.2.1 / 0.28.1 | same |
| Kover (in `settings.gradle.kts`) | 0.9.11 aggregation | not diffed line by line |

- **datetime hold:** `renovate.json` on GitHub main says 0.9.0 breaks R8 on Android (`ZoneRulesProvider`). They updated, then reverted.
- **SDK and JDK:** compileSdk 37 (minor 1), targetSdk 37, minSdk 31, in `Versions.kt`. JVM toolchain is 21.
- **Logging:** no library. It is a homegrown Timber-like API, `Heartwood` / `bark {}` / `Cork`, in `core/.../logging/`, with `LogRedaction`. DeckBox already has an older copy of the same API in `:core`.
- **Also used:** Molecule, kotlinx-immutable, connectivity (jordond), AboutLibraries, LeakCanary, and the maintainer's own Livewire (debug inspector), Swatchbuckler (image colors) and Drop (alpha/beta distribution).
- **gradle.properties:** configuration cache, build cache and parallel are on; 11 GB heap; the version name and code live here. `enableMavenLocal` and `enableSnapshots` default to false.

## Module structure

**Targets:** Android, JVM desktop, iosArm64, iosSimulatorArm64. No iosX64, web or wasm.

`settings.gradle.kts` uses `includeBuild("gradle/build-logic")`, `TYPESAFE_PROJECT_ACCESSORS`, and one `include(...)` block per module group:

```
:app:{android,common,desktop,ios,baselineprofile}
:core
:common:{screens,compose,test}
:data:{account,analytics,bookinfo,crashreporting,network,db}:*
:features:{name}:{api,impl,ui,test}
:infra:{audioplayer,offline,socket,updates,whats-new,covers,...}:*
:ui:{appbar,attribution}, :ui:{navigation,theming,widgets}:*
:thirdparty:*  (vendored)     :scripts:app
```

### Split rules

From `docs/architecture/MODULARIZATION.md` and `CLAUDE.md`:

- `api`: interfaces, plus that feature's screen keys. Depends only on `:core` and other `:api` modules.
- `impl`: bindings and data access. Only the app depends on it.
- `ui`: Circuit presenters and UIs. Consumes `:api` modules, never `:impl`.
- `test` (optional): hand-written fakes and fixtures. Exposes only `:api`.
- `public-ui` (rare): feature-specific UI shared with other features.
- Vendor implementations get their own sibling module, for example `:data:analytics:mixpanel`, `:data:crashreporting:firebase`, `:data:bookinfo:{audible,hardcover,openlibrary}`.

**Best end-to-end example to copy:** `features/series/{api,impl,ui,test}`.

**Naming:** the package is `app.campfire.<module>.<sub>`. The Android namespace and iOS framework base name are computed from the project path. String files are named `<module_path>_strings.xml`, for example `podcasts_ui_strings.xml`.

### Entry points

- `app/common/build.gradle.kts`: aggregates every `impl` and `ui` as `api(projects...)`. New modules must be added here.
- `app/android`: `CampfireApplication.kt` creates the graph, then calls `startupInitializer.initialize()`. `MainActivity.kt` creates `ActivityComponent`, then `component.campfireContent(...)`. Flavors are standard / alpha / beta / foss; extra build types are benchmarkRelease and nonMinifiedRelease.
- `app/desktop/src/main/kotlin/app/campfire/Main.kt`: a plain JVM module, not KMP. Packaged with Conveyor and ProGuard (shrink only).
- `app/ios`: the KMP framework module and `iosApp.xcodeproj` share a directory. `iOSApp.swift` calls `createIosApplicationComponent()`, then `ComposeUIViewController`. Integration is through `embedAndSignAppleFrameworkForXcode`; no CocoaPods or SPM setup was seen.

**Intermediate source sets** are made per module when needed: `skikoMain` (JVM + Apple) and `jvmCommon` (Android + JVM) in `common/compose`. `data/crashreporting/impl` calls the same idea `jvmShared`. DeckBox should pick one name.

## Build logic (`gradle/build-logic/convention`)

| Plugin id | Does |
|---|---|
| `app.campfire.root` | No-op |
| `app.campfire.multiplatform` | KMP plugin, all targets, default hierarchy, opt-ins (Material3, Uuid, Time), `-Xexpect-actual-classes`, `-lsqlite3`, JDK 21 |
| `app.campfire.android.library` | `com.android.kotlin.multiplatform.library` + cache-fix. **Apply before `multiplatform`**, which checks for it |
| `app.campfire.compose` | Compose Multiplatform + Compose compiler, `compose-stability.conf`, optional compiler reports |
| `app.campfire.di` | Metro with `enableCircuitCodegen` and `enableSwitchingProviders`; graph reports through a Gradle property |
| `app.campfire.parcelize` | Parcelize with a custom common `@Parcelize` annotation |
| `app.campfire.ui` | The four above (library, multiplatform, compose, di) + `:common:compose`, Compose and Circuit dependencies, `:common:test`, UI test dependencies |
| `app.campfire.android.application` / `.android.test` / `.kotlin.android` / `.kotlin.jvm` | App, benchmark and JVM modules |
| `app.campfire.changelog` | Turns `CHANGELOG.md` into a `changelog.json` resource for the in-app What's New |
| `app.campfire.firebase` | Separate `:firebase` build module; skips itself without `google-services.json` |

- **Typical `ui` build file:** just `plugins { id("app.campfire.ui") }` plus dependencies.
- **Typical `impl`:** `android.library`, `multiplatform`, `kotlin.serialization`, `di`, optionally `burst`.
- **`test` and light `api` modules:** often only `multiplatform`.
- **No custom module DSL.** Helpers are functions such as `campfireVersionCode()`, `campfireBuildCommit()`, `deriveVersionCode()`. Build logic has its own unit tests, run in CI.
- **Catalog:** kebab-case keys, `version.ref`, and three bundles: `test-common`, `test-impl`, `test-ui`. No comments on dependency lines; explain in the PR instead.
- **API keys:** `providers.gradleProperty("mixpanel_token")` into the gmazzo BuildConfig plugin (`data/analytics/mixpanel/build.gradle.kts`). CI passes `ORG_GRADLE_PROJECT_*`. A key compiled into an app is extractable, which is why DeckBox's Scrydex key lives on the backend instead.

## Architecture

### DI (Metro)

- Scopes are plain objects in `core/.../di/`: `AppScope`, `UserScope` (one per login), `UiScope`.
- One `@DependencyGraph(AppScope::class)` per platform: `AndroidAppComponent`, `DesktopApplicationComponent`, `IosApplicationComponent`, all extending `SharedAppComponent` (`app/common/.../di/`).
- `UserComponent` and the UiScope components are `@GraphExtension`s whose factories are contributed to `AppScope`. iOS is the exception: its factory is implemented on the root graph so Swift can see it.
- Usual binding: `@SingleIn(X) @ContributesBinding(X) @Inject class Impl(...) : Api`. Multibindings use `@ContributesIntoSet`.
- Qualifiers: `@ForScope(X::class)`, `@Named`, `@RootScreen`.
- `ComponentHolder` is the lookup for framework-created objects. Lifecycle hooks: `AppInitializer` (a prioritized set) and `Scoped` (onCreate/onDestroy per user session).
- Gotchas from `CLAUDE.md`: never bind a function-type typealias (use a `fun interface`); specify `binding = binding<T>()` when there are several supertypes; default parameter values are ignored on Circuit-injected parameters.

Campfire's `UserScope` exists for multi-server login. DeckBox adds one during the Metro migration, holding a single anonymous session until accounts exist (decided 2026-12-29).

### Circuit UI

- Files per screen: `XScreen`, `XPresenter`, `XUi`, `XUiState` (state plus a sealed `XUiEvent`). `@CircuitInject(Screen::class, UserScope::class)` goes on both presenter and UI.
- `Navigator` and the screen are plain constructor parameters, with no `@Assisted`.
- Screens extend `BaseScreen(name)` with a `Presentation` (hide bottom navigation, detail screen, and so on) in `common/screens`. New keys go in feature `:api` modules.
- Root navigation is `app/common/.../root/ui/LoggedIn.kt`: a main back stack plus a second one for the supporting pane, an intercepting navigator, and analytics and logging navigation listeners.

### Data layer (offline-first)

- Repository interface in `api`; `StoreXRepository` in `impl`.
- `store/XStore.kt` (Key + Factory), `XFetcherFactory`, `XSourceOfTruthFactory`. The database is the source of truth, with a 5-minute memory cache.
- Paging: `paging/XPagerFactory`, `XPagingInput` and `XRemoteMediator` with page tables in SQLDelight and a 24-hour freshness check (as implemented in series).
- Three model layers: network DTOs (`data/network/api/models`), database models, and domain models (`core/model`). Mappers `asDbModel()` / `asDomainModel()` live in `data/db/mapping`.
- Store workaround: the reader returns null for empty lists.

### Database

One `CampfireDatabase` in `data/db/core`, `generateAsync = true`, `.sq` files under `sqldelight/app/campfire/data`, numbered `.sqm` migrations, and a schema dump verified by a Gradle task. Smaller separate databases exist for theming and bookinfo.

### Network

API interface in `data/network/api`, `KtorXApi` in `impl`. Every call returns `Result<T>` through `trySendRequest` (`SendRequests.kt`). Qualified clients (`@BaseClient`, `@UserClient`, `@DownloadClient`...) are built in `di/HttpClientModule.kt`. JSON is lenient and ignores unknown keys. Request logging is off in release.

### Cross-cutting

- **Errors:** `Result` at the network edge, `FetcherResult` in Store, `LoadState` (Loading / Loaded / Error) in UI state, `UiMessageManager` for snackbars.
- **Dispatchers:** an injected `DispatcherProvider` with io, databaseWrite (parallelism 1), databaseRead (4), computation and main.
- **Settings:** interfaces in `features/settings/api`; implementations delegate to `AppSettings` property helpers. Each setting has a `var` and an `observeX(): StateFlow`.
- **Theming:** `CampfireTheme` in `common/compose/theme` wraps `MaterialExpressiveTheme`. Shared widgets are in `common/compose/widgets`; user-selectable themes are in `ui/theming/*`. Icons are project-owned `ImageVector`s on `CampfireIcons`; the material-icons library is banned.
- **Images:** `CoilAppInitializer` sets the singleton loader using a Ktor client.

## Quality tooling

- **Format:** ktlint 0.49.1 through `scripts/ktlint`, which downloads a pinned binary. No Spotless or detekt. Two-space Kotlin, 120 columns, trailing commas (`.editorconfig`). A GPL SPDX header is in `config/license-header.txt`; no tool was seen enforcing it.
- **Hook:** `./gradlew bootstrap` installs `scripts/pre-push`.
- **Tests** (Kotlin files in the surveyed checkout): 294 in commonTest, 77 in jvmTest, 1 iosTest, 1 androidHostTest.
  - kotlin-test, assertk, Turbine, circuit-test `FakeNavigator`, Burst for parameterized tests, ktor-client-mock.
  - Fakes; no mocking library in the catalog.
  - Database tests use an in-memory `testDb { }` (`data/db/test`).
- **Screenshot tests:** no Paparazzi or Roborazzi. `*RenderTest.kt` in jvmTest renders with `ImageComposeScene`, writes PNGs to `build/renders/` for review, and asserts on pixels. These are not golden comparisons (one was read in full).
- **Coverage:** Kover, 50% line minimum. CI comments the figure on PRs; the changed-file gate is commented out.
- **Danger** (`Dangerfile.df.kts`, danger-kotlin): changelog entry, platform tags, PR size warnings (300/500 lines), WIP; **fails** on `.sq` changes without a migration and on edits to merged migrations.

### CI (`.github/workflows/`)

| Workflow | Purpose |
|---|---|
| `build.yml` | Danger; ktlint (auto-commits fixes to PRs); coverage with `jvmTest` (PR only); Android compile; PR APK to Drop; desktop release package; iOS simulator app build |
| `alpha-release.yml` | Every push to main goes to Firebase App Distribution and Drop |
| `release.yml` | On GitHub release: beta, Play, FOSS, desktop (Conveyor + Homebrew), version bump |
| `baseline-prof.yml` | Weekly baseline profile |
| `play-metadata.yml`, `play-rollout.yml`, `todo.yml`, `fork-apk-comment.yml` | Store listing, staged rollout, TODO to issue, fork APK links |

- CI only builds the iOS app; it does not run iOS tests. There is no iOS release automation yet.
- **Renovate:** automerges minor, patch and digest; blocks snapshots; restricts Compose to stable/alpha/beta/rc; groups Kotlin.
- **Release:** `scripts/release` is a guided script. Fastlane only uploads to Play. versionCode is derived as MMmmppRR and checked in CI.

## Agent-facing docs

- **`CLAUDE.md`:** overview, commands, stack, module patterns, Circuit template, DI rules, coverage, conventions, changelog rules, migration rules, and pointers to `docs/agents`.
- **`CONTEXT.md`:** a domain glossary with "Avoid" synonyms.
- **`docs/agents/`:** `issue-tracker.md` (GitHub Issues through `gh`), `triage-labels.md` (needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix), `domain.md`.
- **ADRs:** `docs/adr/` is referenced but does not exist. No `AGENTS.md`.
- **`.claude/skills/`**
  - Reusable: `create-subproject`, `compose-ui`, `compose-modifier`, `iconbutton-a11y`, `i18n-compose`, `pr-stack`, `ios-simulator`.
  - Campfire-specific: `add-theme-icons`, `fdroid-reproducible-foss`, `socket-event-listener`.
- **`.claude/agents/`:** a device tester (runs scenarios on an emulator against a throwaway server and returns pass/fail with recordings) and an API explorer with committed memory.
- **Other config:** `.mcp.json` (Compose Hot Reload MCP server) and named run configurations.
- **`CONTRIBUTING.md`:** AI-assisted code must be reviewed and cleaned up by a human before a PR.

## Worth copying

1. `.idea/fileTemplates/` "Circuit Screen" and "Store Object" templates.
2. `compose-stability.conf`, which marks `core.model.**` stable without compiling it with Compose.
3. The changelog as one source for in-app What's New and store notes, with `[Android]`-style tags.
4. Danger's migration guard plus the SQLDelight verification task.
5. Fakes in `:test` modules.
6. `tools/testbed` and `tools/screenshots`, sharing `tools/harness`.
7. The `data/bookinfo` provider/registry pattern (provider interface, `ProviderCapabilities`, `ProviderId`, a set of implementations). Its files were listed but not read; it may suit per-game differences in DeckBox. **[inferred]**
8. An API-explorer agent with committed memory, which maps well to Scrydex. **[inferred]**

Probably skip at first (the surveyor's judgment): the F-Droid/FOSS flavor and reproducible-dex work, Conveyor, the audio, socket and OIDC infrastructure, AI theming, emulator.wtf, and the vendored libraries.

## Not checked

- That Campfire builds locally, or test results beyond CI status (the latest CI run on GitHub `main` succeeded).
- Most feature modules beyond `series`, and Xcode project settings.
- Where the `@CircuitInject` annotation artifact comes from. The catalog has no `circuit-codegen-annotations` entry, so check how it resolves when setting up Metro.
