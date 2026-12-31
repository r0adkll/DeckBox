# DeckBox inventory, December 2026

Surveyed 2026-12-29 on branch `modern` at commit `e7274cad`, before the modernization began. This is a snapshot: it describes the starting point and will not be kept in step with the code. Since it was taken, #418 has moved the JVM toolchain to 17 and kotlin-inject to 0.7.2, which fixed the desktop CI failure described below.

**Note, 2026-12-29.** Two later changes make paths in this snapshot differ from the code. #420 removed the tournaments and playtest features. #421 renamed the `public` modules to `api` and moved the source directories with literal dots in their names to ordinary package paths. The snapshot below is left as it was taken.

**Note, 2026-12-30.** #410 moved `androidApp` to `app/android`, `desktopApp` to `app/desktop`, `shared` to `app/common` and `app/ios`, and `iosApp` to `app/ios`. The snapshot still uses the old paths.

**How to read this.** No builds were run and nothing was changed. Read-only `gh` queries were used for CI, PRs and issues. Markings:

- **[V]**: read in source or CI output.
- **[I]**: inferred, not confirmed by running anything.

Paths are relative to the repository root. `<m>` stands for `src/commonMain/kotlin/app/deckbox`. In `features/{cards,decks,expansions}/ui`, `features/expansions/*` and `shared`, some source directories have literal dots in the name (for example `src/commonMain/kotlin/app.deckbox.ui.decks/`).

## Main points

1. **The last human feature commit on `modern` was 2024-05-27.** Everything since is Renovate, and its PRs for Kotlin, Compose-adjacent libraries, Circuit and AGP are stuck open. [V]
2. **CI on `modern` is red, but the code compiles.** In the latest run surveyed, the android, ios-test and code-style jobs pass and desktop fails. [V]
   - Cause: Strikt 0.35.1 needs Java 17 bytecode, but the toolchain is JDK 11, so all 8 `EvolutionTest` cases fail.
   - Every run returned by `gh` (December 2026) failed. Why the earlier ones failed was not investigated.
3. **Pokémon is baked in at every layer** (schema, domain, queries, validation, UI). There is no concept of a game anywhere.
4. **`modern` has no pricing side-project.** Prices already come embedded in pokemontcg.io card responses. The old separate pricing service exists only on `origin/legacy`.
5. **There is no backend, auth, sync, analytics or crash reporting on `modern`.**
6. **Likely data-loss bug on Android:** re-fetching a card probably wipes its collection counts (see "Bugs and oddities").
7. **There are no database migrations.**

## 1. Modules (41, `settings.gradle.kts`)

**Apps and root**

- `:androidApp`: Application, MainActivity, root DI component
- `:desktopApp`: a single `Main.kt`
- `:shared`: umbrella and iOS framework; root UI (`Home.kt`), DI, navigators
- `:core`: domain models, DI scopes, logging ("Heartwood"/`bark`), dispatchers, settings types

**Common**

- `:common:screens`: all Circuit `Screen` definitions, in one file (`Screens.kt`)
- `:common:compose`: theme, icons, widgets, image loader. The largest UI module, about 140 files.
- `:common:resources:strings`: KSP-generated strings (English only) and currency formatting
- `:common:settings`: multiplatform-settings preferences

**Data**

- `:data:network:public`: API interface
- `:data:network:impl`: Ktor client
- `:data:db`: SQLDelight schema, adapters, mappers

**Features** (`public` / `impl` / `ui` unless noted)

- `expansions`, `cards`, `boosterpacks`, `collection`, `tournament`
- `decks` (also `public-ui`)
- `playtest` (`public` and `impl` are empty)
- `sharing` (`public` / `impl` only)

**Other**

- `:ui:browse` (search), `:ui:filter` (filter sheet and specs), `:ui:settings`
- `:di:kotlin-inject-merge` and `:di:kotlin-inject-merge-annotations`: a home-grown Anvil-style KSP processor
- `:thirdparty:shimmer`: vendored library

**Build logic:** included build `gradle/build-logic/convention`.

- Plugins: `app.deckbox.{root,ui,compose,multiplatform,kotlin.android,kotlin.jvm,android.application,android.library,android.test}`
- `UiConventionPlugin` wires Compose, Circuit, KSP and `:common:compose`.
- KSP runs through `kspCommonMainMetadata` with a manual `dependsOn` workaround in `KotlinMultiplatformConventionPlugin.kt`. That is fragile under KSP2 and Kotlin 2. [I]

## 2. Toolchain (`gradle/libs.versions.toml`) [V]

| Item | Version |
|---|---|
| Gradle / AGP | 8.14.9 / 8.6.0 |
| Kotlin / KSP | 1.9.24 / **1.9.25-1.0.20** (mismatched) |
| Compose Multiplatform | 1.6.11 (pre-K2 compiler plugin setup, strong skipping on) |
| compileSdk / target / min | 34 / 34 / 26 |
| Java toolchain | 11 (CI JDK is 17) |
| Circuit | 0.20.0 |
| kotlin-inject | 0.7.1 + custom merge processor |
| Ktor / OkHttp | 2.3.13 / 4.12.0 |
| SQLDelight / Store | 2.0.2 / store5 5.0.0 |
| Paging | androidx 3.3.0-alpha02, app.cash 3.3.0-alpha02-0.5.1 |
| Coroutines / serialization / datetime | 1.9.0 / 1.6.3 / 0.5.0 |
| Images | qdsfdhvh image-loader 1.8.3 (open issue #296: move to Coil) |
| Strings | A KSP-generated strings library (open issue #297: move to Compose Multiplatform resources, partly started) |
| insetsx / chrisbanes window-size-class | 0.1.0-alpha10 / 0.5.0 |
| ktlint / Spotless | 0.49.1 / 6.25.0 |

- **Firebase:** analytics, crashlytics and perf are in the catalog, but no module uses them. The plugins are commented out in `build.gradle.kts`.
- **Also in the catalog but unused:** Turbine, LeakCanary, Robolectric, `sqldelight-paging`.
- **Warnings are errors** for all Kotlin tasks (`build.gradle.kts`), so version bumps will surface as many build breaks. [I]
- **Stuck Renovate PRs:** Kotlin 2 (#299), Circuit 0.40.0 (#309), AGP 8.13.2 (#370), Gradle 9 (#387), kotlin-inject 0.9.0 (#363), Paging 3.5.3 (#278), datetime 0.9.0 (#290), serialization 1.13.0 (#318).

**Targets:** Android, JVM desktop, iosX64, iosArm64, iosSimulatorArm64. No web.

**iOS app (`iosApp/`):**

- A plain Xcode project: two Swift files, deployment target 16.4, bundle id `app.deckbox`, an `embedAndSignAppleFrameworkForXcode` build phase, no SPM or CocoaPods.
- Info.plist still requires `armv7`.
- CI runs only `iosX64Test`; the iOS app job is commented out, so whether the app builds today is unknown.

## 3. Network and persistence

### API [V]

- Interface: `data/network/public/<m>/network/PokemonTcgApi.kt`
- Client: `data/network/impl/<m>/network/KtorPokemonTcgApi.kt`, base URL `https://api.pokemontcg.io/v2/`
- DTOs and mapping: `data/network/impl/<m>/network/api/{NetworkModels,ModelMapper}.kt`
- Endpoints: `cards`, `cards/{id}`, `sets`, `sets/{id}`, `sets?q=ptcgoCode:…`, `rarities`, `subtypes`
- The interface returns domain models, which makes it a useful seam. However, Lucene query strings are built outside it, in `features/cards/public/<m>/features/cards/public/model/CardQuery.kt`, and by hand in `CardDetailPresenter`.

**API key:** the Gradle property `POKEMONTCG_API_KEY` goes to BuildConfig (`data/network/impl/build.gradle.kts`) and is sent as `X-Api-Key`. It defaults to an empty string and ships inside the client.

### Consumers of the API

- `features/cards/impl`: `StoreCardRepository`, `CachingExpansionCardRepository`, `StoreRarityStore`, `StoreSubtypesStore`, and `paging/{DatabaseCardRemoteMediator,CachingExpansionCardPagingSource,NetworkCardPagingSource}`. The last has its DI binding commented out, so it is dead.
- `features/expansions/impl`: `StoreExpansionsRepository`

**Second network source:** HTML scraping of limitlesstcg.com for tournaments and deck lists, in `features/tournament/impl/<m>/tournament/{limitless,xml}/`.

### Database

`DeckBoxDatabase`, with `.sq` files in `data/db/src/commonMain/sqldelight/app/deckbox/sqldelight/`.

- Cards: `cards`, `abilities`, `attacks`, `expansions`, `rarities`, `subtypes`, `favorites`
- Prices: `tcgPlayerPrices`, `cardMarketPrices`
- User data: `decks`, `deck_card_join`, `booster_packs`, `booster_pack_join`, `collection`
- Query cache: `RemoteKey`, `RemoteKeyCardJoin`
- Tournaments: `tournaments`, `participants`, `deck_lists`, `deck_list_cards`, `deck_list_card_join`
- No `.sqm` migration files.
- **Desktop uses an in-memory database**, so nothing persists between launches (`data/db/src/jvmMain/.../SqlDelightDatabasePlatformComponent.kt`).
- User tables and cached catalog tables share one database and are linked by foreign keys on the API's card id.
- No cache expiry was seen for cards or prices. Expansions use `INSERT OR IGNORE`, so existing rows never update.

## 4. Domain model (`core/<m>/core/model/`)

### Heavily Pokémon-specific

- `Card`: hp, types, evolvesFrom/To, ancientTrait, abilities, attacks, weaknesses, resistances, retreatCost, nationalPokedexNumbers. It also has a fixed 5-value `Variant` enum and price structures shaped to TCGPlayer and Cardmarket.
- Enums: `Type` (11 energy types plus UNKNOWN), `SuperType` (Pokemon/Trainer/Energy), `Format`
- `Legalities`: fixed standard/expanded/unlimited fields
- `Evolution` (deck grouping), `SearchFilter`, `SearchField`
- `Expansion`: has `ptcgoCode`

### Mostly generic

`Deck` and `BoosterPack` (apart from legalities), `Stacked`, `Collected`, `Collection`. `CollectionCount` hard-codes the five variants as fields.

### How deep it goes

- **Schema: very deep.** Every `cards` attribute is a column, the variants are columns in `collection` and `tcgPlayerPrices`, and there is no game column. Lists are comma-joined strings with no escaping, so a rule text or name containing a comma is split on read.
- **Domain: very deep.** 80 files import `Card` directly.
- **Rules:** six validators in `features/decks/impl/<m>/decks/impl/validation/rules/` (60 cards, 4 copies, a Basic, ACE SPEC, Radiant, Prism Star). They are multibound behind a `Rule` interface, so per-game rule sets are feasible.
- **Import, export and energy tips:** rely on PTCGO codes, an assumed `{set}-{number}` id format, and the hard-coded `sve` energy set.
- **UI:** `PokemonCard*`, `PokemonEvolution`, Pokéball loaders, Pokémon icons and card backs, energy icons, filter specs for HP/attack/retreat/weakness, and Pokémon-only copy.
- **Reusable:** the module structure, the Circuit pattern, the Store and paging infrastructure, deck and booster pack CRUD, and the `Rule` and `FilterSpec` abstractions.

The surveyor's read [I]: multi-game support needs a redesigned card model (a generic core plus per-game attributes), a new schema with a game discriminator and variants and prices as rows, and per-game rules, filters and theming. It is not a rename or a DTO swap.

## 5. Pricing

### On `modern` [V]

- Stored in the two price tables above.
- Shown in `features/cards/ui/.../composables/{TcgPlayerPriceCard,CardMarketPriceCard}.kt`, `features/decks/ui/.../builder/composables/DeckPrices.kt`, `features/boosterpacks/ui/.../builder/composables/PackPrices.kt`, and the collection editor.
- Deck and pack totals are computed in presenters from the lowest TCGPlayer market price and the Cardmarket average sell price.
- Tournament deck lists carry separate scraped USD/EUR prices and purchase links (`deck_lists`, `deck_list_cards`, `DeckListParser.kt`).
- `TcgPlayerModel` reads the JSON key `updated`, while its Cardmarket sibling reads `updatedAt`. If the API sends `updatedAt`, TCGPlayer's "last updated" always shows today. [I]

### On `origin/legacy` only

A custom "TcgReplayer" REST service with price history and Room caching (`app/src/main/java/com/r0adkll/deckbuilder/arch/data/features/marketplace/`). There is nothing to remove from `modern`, though the history and sparkline idea is prior art.

## 6. Screens (16 routed Circuit screens)

| Area | Screens | State |
|---|---|---|
| Decks | list, builder, picker, text importer | Working in code; the "Purchase @" button does nothing |
| Booster packs | list, builder, picker | Same dead purchase button |
| Expansions | list, detail | Two no-op icon buttons (`LargeExpansionCard`, `SmallExpansionCard`) |
| Browse | search and filter | Present |
| Cards | detail, detail pager | Present; pricing, evolutions, similar cards |
| Collection | per-card editor overlay | No standalone collection screen |
| Tournaments | list, detail, deck list | Depends on the Limitless HTML layout |
| Playtest | one screen | **Prototype** |
| Settings | one screen | **Mock** |

- **Playtest:** reachable from the deck menu. `Board.kt` deals random damage, poison and burn, and only the bench renders. `origin/dh/play-tester` has two unmerged commits (+991 lines).
- **Settings:** a hard-coded placeholder account, empty click handlers, version "0.1".
- **Desktop sharing:** `TODO()`, so it will crash (`features/sharing/impl/src/jvmMain/...`).
- **Large screens:** the rail's create button is a no-op. A list/detail side pane exists and applies to `ExpansionDetailScreen`.

## 7. Backend, CI, tests, docs

- **Backend:** none. `origin/dh/ktor-template` is a 2023 Ktor server template with sample routes and schemas. Legacy used Firebase Auth, Firestore and Remote Config.
- **App ids:** legacy Android is `com.r0adkll.deckbuilder`; `modern` is `app.deckbox.android`, versionCode 1.
- **CI:** `.github/workflows/build.yml` runs Danger, Spotless, android, desktop and iosX64 tests. Release and publish jobs are commented-out leftovers from the Tivi template. `todo.yml` triggers on `main`, a branch that does not exist on the remote.
- **Tests:** 9 `@Test` functions, all in `:core` (1 `SearchFilterTest`, 8 `EvolutionTest`). None cover network, database, presenters or UI, and there are no screenshot tests.
- **Lint and format:** Spotless with ktlint, `.editorconfig`, Danger, `scripts/pre-push`. No detekt.
- **Docs at the time:** `README.md` (marks 2.0 as work in progress, inspired by Tivi), `CONTRIBUTING.md`, `di/README.md`, a near-empty `CHANGELOG.md`.

## 8. Bugs and oddities

1. **Collection data loss on Android [I, strong].** `Card.sq` inserts with `INSERT OR REPLACE`; `collection.cardId` is `ON DELETE CASCADE`; Android turns foreign keys on. Re-inserting a card, which happens on browse and similar-card fetches, should delete its collection row. iOS and desktop do not enable foreign keys, so they should be unaffected. Worth a test before touching the database.
2. **Range filters build broken queries [V by reading].** In `CardQuery.kt`, `appendRange` calls `append(...)` inside the `when`, which writes to the query itself and returns the builder. This affects HP, retreat, attack cost and damage.
3. **Single-item fetch likely fails [I].** `getCard` and `getExpansion` parse the body as a bare model, but the v2 API wraps single results in `data`. Database hits would hide this.
4. **Wrong table in two delete queries [V].** `delete` in `BoosterPackCardJoin.sq` and `DeckListCardJoin.sq` targets `deck_card_join`.
5. **Swallowed error [V].** `CardDetailPresenter.loadQueryState` has `.catch { LoadState.Error }` without `emit`, so failures stay on Loading.
6. **Dead weight [V].** About 2,000 lines of captured HTML in production source (`TournamentsResponse.kt`, unreferenced), and the empty `playtest:public` and `playtest:impl` modules.
7. **Android image disk cache is capped at 5 GB** (`PlatformImageLoaderComponent.kt`). [V]
8. **TODO clusters:** database-side card querying is unimplemented (`SqlDelightCardDao.kt`), overlay back handling (`BottomSheetOverlay.kt`, `FullScreenOverlay.kt`), and the DI processor.
9. **Script flags [V].** `scripts/spotlessApply` and `scripts/pre-push` pass `-P gradle/build-logic` where `-p` (project directory) is meant, and `scripts/pre-push` uses a bare `git stash` / `git stash pop`.

## Implications for sequencing [I]

- Get CI green first (move the toolchain to 17 or later), then do Kotlin 2, Compose, AGP and Circuit as one coordinated upgrade.
- Replacing kotlin-inject and the merge processor touches nearly every module.
- Add database and network tests before the Scrydex work, since neither layer has any.
- Settle the multi-game card model, card ids and schema before writing Scrydex DTOs.

## Not checked

Whether the apps run, and whether Limitless scraping or pokemontcg.io still work.
