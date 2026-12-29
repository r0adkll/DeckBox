# Design 0005: Settings rebuild

## Status

**Draft.** Written 2026-12-29. Tracking issue: #463 (parent #388). PR: to be filled in when opened.

Campfire facts below were read from its code on GitHub `main` on 2026-12-29. Nothing here has been prototyped; what still has to be checked is listed under [Open questions](#open-questions).

## Context

**What exists.**

- `:ui:settings` is a mock: a hard-coded placeholder account, ten rows whose click handlers are empty, hard-coded English text and the version "0.1". Its presenter only handles Back.
- `:common:settings` is real and in use. `DeckBoxSettings` holds nine preferences over multiplatform-settings: theme, dynamic colour, two sort orders, two card grid styles, the expansion card style, the deck card layout and the image export layout. Browse, expansions, decks and booster packs read them. The settings screen changes none of them.
- Every preference is bound in `AppScope`, and each `observeX()` call returns a new cold `Flow`.

**Why it has to change.**

- The roadmap says Settings is rebuilt on Campfire's settings pattern, and that the rebuild needs a design because it is user-facing UI.
- Design 0001 makes English the default card language and says Japanese "is switched on per game in settings". No such setting exists.
- Design 0002 makes desktop a direct-mode client that uses a Scrydex key the user enters, stored "in the operating system's credential store where one exists", with a settings screen that "says plainly that desktop needs the user's own paid Scrydex plan and shows the cost of each kind of action". Desktop does not ship without it.
- The switch-over (#440) must merge before 2027-03-01 and needs both of those.

**What Campfire does** (the standard to match; file map in [Appendix D](#appendix-d-campfire-reference-and-departures)).

- **Data.** One small interface per concern in `features/settings/api`; each setting is a `var` plus an `observeX(): StateFlow`. Implementations extend an `AppSettings` base class whose property helpers return the same shared `StateFlow` on every call.
- **Scope.** App-wide settings use the app's `ObservableSettings`. Per-account settings use the same store through `UserPrefixedSettings`, which prefixes every key with `user:<id>:` and is provided in `UserScope`.
- **Screen.** One `SettingsScreen(page)`, one presenter, and one state carrying an info class per pane. Panes are composables, not screens. Wide windows show the list and the selected pane side by side. Licences are a separate `AttributionScreen`.
- **Campfire has no secure storage on desktop.** Android tokens go to keystore-backed settings and iOS tokens to the Keychain, but the JVM target writes them to plain `java.util.prefs`. Desktop key storage is therefore new design, not parity work.

## Goals and non-goals

**Goals**

1. A settings data layer that matches Campfire's, with app-wide and per-user settings separated before any user exists.
2. The settings the first release needs, each with a type, a default and a named reader.
3. A stated minimum subset for the switch-over (#440).
4. Desktop key entry, validation and storage that meet design 0002's requirements.
5. A screen structure that works on a phone, a tablet and desktop, with a place for an account section that shows nothing until design 0003.
6. No hard-coded text, and a screen that is usable with a screen reader and a keyboard.

**Non-goals**

- Accounts, sign-in, tiers, subscriptions, ad preferences and consent: design 0003.
- Whether the user can choose the condition used for valuation: the pricing design (#462). This document only reserves the setting.
- Game switching and per-game theming: the multi-game UX design (#464).
- Importing user data, and syncing settings between devices.
- Crash-reporting and analytics toggles. Design 0002 puts Firebase in the mobile apps solely for App Check, so there is nothing to toggle.
- A what's-new screen, in-app update checks and a developer pane, all of which Campfire has. `SettingsScreen.Page` can gain them later.
- Translating the interface. It ships in English. **Card language is a different thing from interface language** and is the only language setting here.

## Proposal

### Summary

Five recommendations:

1. **Copy Campfire's settings data layer as it is**: interfaces in `:features:settings:api`, `AppSettings` property helpers in `:impl`, fakes in `:test`.
2. **Two stores from the start**: app-wide settings in `AppScope`, per-user settings in `UserScope` under keys prefixed with the session id, exactly as the user database file is named by session id.
3. **One `SettingsScreen` with pages and one presenter**, as in Campfire, shown as a list on phones and as list and detail panes at expanded width.
4. **Desktop key storage is a small project-owned `SecretStore`** over each operating system's credential store, with a session-only fallback when there is none. No abandoned third-party library.
5. **Card language is a set of enabled languages per game**, English always on. It is the only new setting the switch-over needs on mobile.

### Wireframes

Low fidelity: structure and wording, not visual design.

![Settings on a phone: the root list with a reserved account slot, and the Games and languages pane](assets/0005/settings-phone.svg)

![Settings on desktop: list and detail panes with the Scrydex connection pane open](assets/0005/settings-desktop-scrydex.svg)

### 1. Modules

| Module | Contents |
|---|---|
| `:features:settings:api` | Settings interfaces, their value types, `SettingsScreen`, `DataControls`. Depends on `:core` only. |
| `:features:settings:impl` | `AppSettings`, the `*SettingsImpl` classes, `UserPrefixedSettings`, the per-platform `ObservableSettings` providers, `DataControls` over the databases and image cache. |
| `:features:settings:ui` | `SettingsPresenter`, `SettingsUi`, `SettingsUiState`, pane composables, shared row composables, strings. |
| `:features:settings:test` | Fakes for every interface in `api`. |
| `:ui:attribution` | `AttributionPresenter`, `AttributionUi`, `AttributionUiState` for open-source licences. Its `AttributionScreen` key lives in `:common:screens` as a cross-feature key, since `:ui:*` modules have no `api`. |
| `:infra:secrets:{api,impl,test}` | `SecretStore` and its implementations. JVM only for now. |
| `:data:network:api` (design 0002's module) | Gains `ScrydexConnection`, implemented in `:data:network:direct` over `:infra:secrets:api`. An addition to that module, not a change to design 0002's behaviour. |

`:common:settings` and `:ui:settings` are deleted. All new modules are added to `app/common/build.gradle.kts`.

### 2. The data layer

**Shape.** Each concern is an interface in `api`. Each setting is a `var` and an `observeX(): StateFlow<T>`. Implementations extend `AppSettings`, copied from Campfire with its `SettingsProperty.observe()` contract: the same flow instance on every call, shared eagerly in the scope the settings object lives in. That contract matters because presenters call `observeX()` during composition, where a fresh flow per call restarts collection on recomposition.

```kotlin
// :features:settings:api
interface ThemeSettings {                      // AppScope
  var themeMode: ThemeMode                     // System | Light | Dark
  fun observeThemeMode(): StateFlow<ThemeMode>
  var useDynamicColors: Boolean
  fun observeUseDynamicColors(): StateFlow<Boolean>
}

interface CatalogSettings {                    // UserScope
  fun enabledLanguages(game: Game): Set<String>
  fun observeEnabledLanguages(game: Game): StateFlow<Set<String>>
  fun setLanguageEnabled(game: Game, language: String, enabled: Boolean)
  fun searchLanguage(game: Game): String       // last scope used on the search screen
  fun setSearchLanguage(game: Game, language: String)
  var defaultGame: Game
  fun observeDefaultGame(): StateFlow<Game>
}
```

`CatalogSettings` departs from the `var` form where a setting is keyed by game; the observation contract is the same. `DisplaySettings` and `PriceSettings` are in [Appendix B](#appendix-b-interface-and-state-sketches).

**Scoping.**

| Store | DI scope | Keys | Holds |
|---|---|---|---|
| App-wide | `AppScope` | as written, for example `pref_theme` | Theme mode, dynamic colour, the settings version marker |
| Per-user | `UserScope` | `user:<sessionId>:<key>` | Card languages, default game, display options, sort orders, valuation condition |
| Secrets | `AppScope` | one item in the OS credential store | The desktop Scrydex team id and key |

- **Rule for choosing.** A setting is per-user if it describes how one person's decks, collection or catalog are shown or scoped. It is app-wide if it must be readable before a session exists (theme) or belongs to the device.
- **Why prefix now, with one anonymous session.** Phase 1 adds `UserScope` with a single anonymous session (#407), and design 0001 names the user database `user-<sessionId>.db`. Using the same id for settings keys means an account added by design 0003 gets its own settings with no key migration. The cost is one copied class and one provider.
- **The Scrydex key is app-wide.** It pays for the catalog, which all sessions share (design 0001, section 5).
- **Key length.** Desktop's `java.util.prefs` rejects keys over 80 characters. The prefix with a UUID is 42, so per-user keys stay at 38 or fewer, enforced by a test as in Campfire.
- **What happens to the anonymous session's settings when an account is created** (adopt, copy or start fresh) is design 0003's decision.

**Migration.** The app is a fresh re-release and `modern` is unreleased, so there is no migration code.

- **Kept:** `pref_theme` and `pref_dynamic_colors`, with the same keys and values.
- **Dropped:** the stored values of every other existing preference (grid styles, card styles, sort orders, deck card and image export layouts). Their types and defaults carry over, but they are now per-user under the prefix, and nobody has a released build whose values are worth copying.
- **Dropped:** anything the legacy app left behind, if the re-release reuses its application id.

One guard does the dropping: the app-wide store carries `settings_version = 1`. If the marker is absent at start, every key except the two theme keys is removed and the marker is written. It gives later releases a hook for real migrations.

`PokemonGridStyle` is renamed `CardGridStyle`, keeping its storage values, since it is not specific to Pokémon.

### 3. The settings

The full catalogue, with keys and readers, is [Appendix A](#appendix-a-settings-catalogue). The rows that carry a decision:

| Setting | Type and default | Decision |
|---|---|---|
| Card languages per game | `Set<String>`, default `{en}` | English cannot be switched off. The pane lists the languages `GameCapabilities.languages` offers for each game, so Pokémon shows a "Japanese cards" switch and other games show none until their languages are verified. |
| Search language per game | `String`, default `en` | Not shown in settings. It remembers the search screen's scope and resets to `en` when that language is switched off. |
| Default game | `Game`, default Pokémon | Stored now, hidden until a second game ships. |
| Theme mode | System, Light, Dark; default System | Unchanged. |
| Dynamic colour | `Boolean`, default off | Shown on Android only. Off by default so the app's own palette is what a new user sees. |
| Card grid density (browse, expansion), expansion card style, deck card layout | Today's types and defaults | Kept. The settings screen finally exposes them; the in-place controls on their own screens stay. |
| Sort orders, image export layout | Today's types and defaults | Stored per-user, edited where they are used, not listed in settings. |
| Currency | No setting | Prices are shown in the currency Scrydex gives them in, and never converted (design 0001, section 3). The Games and languages pane says so beside the Japanese switch. |
| Condition used for valuation | `String`, default `NM` | **Reserved, not shown.** Design 0001 values unrefined collection entries at the near-mint raw price and stores a near-mint headline price on each card. A user-chosen condition would have to change both, which is the pricing design's call. |

**Turning Japanese off deletes nothing.** Decks and collections may mix languages (design 0001), so Japanese cards already in them stay and still display, validate and price. Only browsing and search stop offering the Japanese scope.

**What reads the language setting.** The expansion list and the search screen read `observeEnabledLanguages(game)` to decide whether to offer a language switch, and pass the chosen language to the repository, which puts it in the route (design 0002) and in the cached request's key (design 0001). Nothing below the presenters reads settings.

### 4. Desktop: the Scrydex connection

Shown only in direct mode. Mobile builds never show it; iOS never links the Scrydex client at all (design 0002).

**The interface.**

```kotlin
// :data:network:api, bound in AppScope by :data:network:direct
interface ScrydexConnection {
  fun observe(): StateFlow<ScrydexConnectionState>      // NoKey | Saved(keyHint, check, storage)
  suspend fun save(teamId: String, apiKey: String): ScrydexConnectionState   // stores, then checks
  suspend fun check(): ScrydexConnectionState           // re-checks the stored key
  suspend fun remove()
}
```

A saved key's check is one of: not checked (saved offline), checking, valid, rejected, credit cap reached, or failed (network or server error). The types are in Appendix B.

- **Validation** is one request to Scrydex's usage endpoint (`/account/v1/usage`). A success proves the key and team id and returns the credits used and remaining, which the pane shows. It is counted as one credit until the spike measures it, and the button says so.
- **Checks happen on save and on request, never in the background.** Scrydex's figure lags by 20 to 30 minutes; the pane says that instead of polling.
- **The key is write-only in the UI.** After saving, only its last four characters are kept outside the secret store.
- **A failed check never discards the key.** Only "Remove key" or saving a new one does.

**Storage.** `SecretStore` is a three-function interface (`get`, `put`, `remove`) in `:infra:secrets:api`. The team id and key are stored together as one item.

| OS | Store | How |
|---|---|---|
| macOS | Keychain, a generic password item for the app | The Security framework through JNA |
| Windows | A file in the app-data directory, encrypted with DPAPI for the current Windows user | `Crypt32Util` in JNA's platform library |
| Linux | The Secret Service (GNOME Keyring, KWallet) | `secret-tool`, with the secret passed on standard input |
| Any, when the store is missing or refuses | Memory, for this run only | The pane says the key will be asked for again next time |

**What this protects against:** the key sitting in a preferences file that is backed up, synced or readable by another user of the machine. **What it does not:** software running as the same user. The pane therefore says "stored in the macOS Keychain", not "secure". Mechanics per OS, and what must be checked on real machines, are in [Appendix C](#appendix-c-desktop-key-storage).

**What the pane says.** Design 0002 requires two things in plain words; the wireframe shows both.

- A notice at the top: the desktop app needs the user's own paid Scrydex plan, DeckBox does not include or sell one, and every request is billed to the user's Scrydex account. It links to Scrydex's pricing page and **states no price**, since the price is Scrydex's to change.
- A table of what each kind of action costs, taken from design 0002's direct-mode table and worded for users ([Appendix E](#appendix-e-wording)). It is labelled as an estimate.
- A count of requests this app has sent today, kept locally by the direct-mode client. It costs nothing and is the only figure that is current.

**With no key.** The app opens normally: decks, collections and favorites work from the user database (design 0001, section 5.2). Catalog screens get one specific error state, "Connect Scrydex to browse cards", with a button that opens `SettingsScreen(Page.Scrydex)`. There is no blocking first-run gate.

**Android debug builds** in direct mode take a developer key from Gradle properties (design 0002) and show no key entry.

### 5. Data and storage

`DataControls` in `api` is the one interface the pane talks to; its implementation in `impl` reaches the databases and the image cache.

| Action | Effect | Confirmation |
|---|---|---|
| Clear catalog cache | Empties every table of the catalog database in one transaction. Decks, collections and favorites are untouched and stay usable, because the user database holds card snapshots (design 0001). Prices show as unavailable until refetched. | Yes. **In direct mode the dialog adds that downloading the catalog again spends the user's Scrydex credits.** |
| Clear image cache | Empties the image loader's disk cache. | No |
| Export my data | Writes one versioned JSON file of decks, collection entries, favorites and booster packs through the platform's share or save dialog. | No |
| Delete my data | Deletes every row in the user database for this session and that session's per-user settings. | Two steps; the default button is Cancel. |

- The pane shows the size of each database and of the image cache.
- Clearing empties tables instead of deleting the file, so no open driver has to be closed and reopened.
- **Export and delete are not needed for the switch-over.** The export format is a contract, and is specified with design 0003's sync or in a short follow-up to this document, whichever comes first.

### 6. About, and Help and diagnostics

**About.**

- Links: source on GitHub, report an issue, privacy policy, terms. URLs come from an `ApplicationUrls` value in `:core`, as in Campfire.
- Open-source licences: opens `AttributionScreen`, generated by AboutLibraries.
- Card attribution: one notice per game in the build naming the copyright holders and stating that DeckBox is not affiliated with them, plus "Card data and prices from Scrydex". Scrydex's docs recommend attribution to copyright holders and require none to Scrydex (`docs/research/scrydex-api.md`). The draft wording is in Appendix E and **needs the maintainer's review before public release**.

**Help and diagnostics** is read-only: the data source (the DeckBox backend and its host, or "Scrydex, with your key"), whether the backend is reachable and when it last answered, an "update required" row when `/v1/config` asks for a newer build, the app version, version code and build commit, the OS, and the catalog's content version. "Copy diagnostics" copies those rows as text and never includes the Scrydex key or team id.

### 7. The account slot

Nothing about accounts, tiers, subscriptions or ads is shown, stored or stubbed until design 0003 is accepted. The mock's placeholder account is deleted, not replaced.

How the slot is kept without faking one:

- **The root list is data.** The presenter gives the UI an ordered `List<SettingsPane>`, and the UI draws what is in it. An account pane is a new first element, a new `SettingsPane` value and a new `SettingsScreen.Page` value: additive changes with nothing to move.
- **The first position is reserved.** The wireframes mark it. In two-pane layouts the first pane in the list is selected by default, so an account pane becomes the default when it exists, as in Campfire.
- **The presenter is already in `UserScope`** and can read the session. Where subscription and ad preferences go is design 0003's choice.
- **The Scrydex connection pane stays separate from the account pane.** How desktop's own key fits with tiers is an open item for design 0003; keeping the two apart means that answer moves nothing here.

### 8. Screen structure and navigation

**One screen key, with pages.**

```kotlin
// :features:settings:api
@Parcelize
data class SettingsScreen(val page: Page = Page.Root) : BaseScreen(name = "Settings.$page") {
  enum class Page { Root, Games, Appearance, Scrydex, Data, About, Diagnostics }
}
```

`SettingsPresenter`, `SettingsUi` and `SettingsUiState` follow the `X*` naming convention, with `@CircuitInject(SettingsScreen::class, UserScope::class)` on both. The state carries one immutable info class per pane and a sealed `SettingsUiEvent` grouped per pane (Appendix B).

| Width | Layout | Navigation |
|---|---|---|
| Compact and medium (phones, small tablets, split screen) | Root list. Tapping a pane pushes `SettingsScreen(page)`, which shows that pane alone with a back button. | Circuit back stack, so system back and predictive back work |
| Expanded (840 dp and wider: tablets, desktop) | Root list on the left, selected pane on the right. Selecting a pane changes local state, not the back stack. | Back leaves settings |

- A deep link to a page, such as the "Connect Scrydex" button, works in every layout: `page` selects the pane.
- On desktop the screen is also opened from the application menu (Preferences, with the platform's shortcut).
- Panes: Games and languages; Appearance; Scrydex connection (direct mode only); Data and storage; About; Help and diagnostics. The list is built by the presenter from the build's capabilities, so a hidden pane is absent, not disabled.

**Shared composables**, internal to `:features:settings:ui` and modelled on Campfire's: `SettingPaneLayout` (title bar, scrolling column, back button only when single-pane), `SettingPaneListItem` (a root row), `Header`, `SettingListItem`, `SwitchSetting`, `ActionSetting`, `DropdownSetting`, `ThemeModeSetting`, and two new ones: `SecretFieldSetting` and `InfoNotice`.

### 9. Platform differences

| | Android | iOS | Desktop |
|---|---|---|---|
| Preferences store | Default `SharedPreferences` | `NSUserDefaults` | `java.util.prefs` |
| Dynamic colour | Shown (always available at minSdk 31) | Hidden | Hidden |
| Interface language | English only, so no `locales_config` and no per-app language entry in system settings. Declared when a second translation exists. | English only | English only |
| Scrydex connection | Hidden (debug direct mode uses a Gradle property) | Never present | Shown |
| Links | Custom tab | In-app Safari view | Default browser |
| Export | Share sheet | Share sheet | Save dialog |
| Entry point | In-app | In-app | In-app and the application menu |

What a platform supports is passed to the presenter as a small `SettingsCapabilities` value bound per platform, not decided with `expect`/`actual` inside composables.

### 10. Accessibility

- **One focus stop per row.** A switch row is a single `toggleable` node with the switch role. Campfire's `SwitchSetting` makes the row and the switch separately clickable, which gives a screen reader two stops for one setting; this is a deliberate small departure.
- Section headers are marked as headings. A row's title and description are announced together.
- The key field is a password field with a labelled show and hide control. A rejected key is exposed as the field's error, and a change of key status is announced. A stored key is never put back into the field.
- Status is never colour alone: each state has an icon and words.
- Touch targets are at least 48 dp, and rows grow with large text.
- On desktop every control is reachable by Tab in reading order (list, then pane), Enter and Space activate, and Escape goes back.
- Destructive dialogs open with focus on Cancel.

### 11. Strings

All text comes from Compose resources in `features/settings/ui/src/commonMain/composeResources/values/ui_settings_strings.xml`, following Campfire's file naming. Counts use plurals; sizes, dates and numbers are formatted for the device locale. No string contains a price for Scrydex's plans.

### 12. Tests

Campfire's toolkit: kotlin-test, assertk, Turbine, Burst and circuit-test, with hand-written fakes. The full list is in [Appendix F](#appendix-f-test-list).

- **Fakes:** one per interface in `:features:settings:test`, backed by `MutableStateFlow`; `FakeSecretStore` in `:infra:secrets:test`; `FakeScrydexConnection` in `:data:network:test`.
- **Implementation tests** over multiplatform-settings' `MapSettings`: defaults, round trips, the same flow instance per call, isolation between two sessions, the 80-character key limit, the version-marker cleanup.
- **Presenter tests:** the language switch, the pane list per platform and data source, every key-check outcome, the confirmations.
- **UI tests** on the JVM, as Campfire has for its panes: a masked key is not readable from semantics, the notice and cost table render, a switch row is one node.
- **The three OS credential stores** are checked by hand per OS (Appendix C), because CI runners have no usable keyring.

## Alternatives considered

**A. One screen and presenter per pane.** The most literal use of the `XScreen`/`XPresenter` convention, with few dependencies per presenter. Not chosen: Campfire uses one screen with pages, and list-and-detail would need a second mechanism to host a child screen. Six panes and about fifteen settings are far below the size at which Campfire's single presenter becomes heavy.

**B. Keep every setting app-wide until accounts exist.** Less code now. Not chosen: when accounts arrive, released installs would need a key migration for their display and language settings.

**C. Store per-user settings in the user database.** They would travel with a later sync. Not chosen: settings must be readable synchronously at start, Campfire does not do this, and a grid density would need a schema migration.

**D. A third-party keyring library for desktop.** `java-keyring` covers all three systems, but its repository was last pushed in September 2023; Microsoft's `credential-secure-storage-for-java` is archived. Not chosen: a paid key should not rest on an unmaintained dependency when the project-owned code is three small classes.

**E. The desktop key in plain preferences, as Campfire's desktop keeps tokens.** Simplest. Not chosen: design 0002 already says the OS credential store, and this key is billed per request.

**F. A blocking first-run screen on desktop that demands a key.** Impossible to miss. Not chosen: user data works without a key, and a user whose Scrydex plan has lapsed should still reach their decks.

**G. One language per game instead of a set.** Simpler storage. Not chosen: design 0001 keeps English as the default and adds Japanese beside it; a single choice would hide English cards from someone who turns Japanese on.

**H. A disabled "Sign in (coming soon)" row.** Not chosen: it advertises something undesigned, which is what the mock is being removed for.

## Open questions

**For the maintainer**

1. **No credential store (mostly Linux without a keyring).** Recommended: keep the key for the current run only and say so. The alternative is an explicit, labelled option to save it unprotected in the preferences file. Which?
2. **Desktop with no key.** Recommended: the app opens, user data works, and catalog screens link to the Scrydex connection pane. Or should first launch require a key before anything else?
3. **Export without import.** Recommended: ship export (and delete) before public release as a one-way backup, and design import with sync in design 0003. Or leave both until then?
4. **Valuation condition.** Recommended: leave it to the pricing design (#462) and ship with near-mint only. Agreed?
5. **Legal links.** Where will the privacy policy and terms live (for example under `deckboxtcg.app`)? They are needed for the store listings as well as this screen.
6. **Application id.** Does the re-release reuse the legacy app's application id and bundle id? The cleanup guard is cheap either way; the answer only decides whether its test needs a legacy fixture.
7. **Attribution wording** (Appendix E): is this the text to ship, and should Scrydex be credited by name even though it does not ask for it?

**To verify before implementation**

1. That JNA calls into the macOS Security framework work from a packaged, signed and notarised Compose Desktop app, and survive the release build's shrinking rules.
2. That `Crypt32Util` is available in the JNA version the build resolves, and where Compose Desktop's app-data directory is on Windows.
3. Which Linux desktops ship `secret-tool`, and what it returns with no keyring running.
4. Whether the usage endpoint costs a credit, its field names (the docs show two spellings), and how Scrydex answers a wrong key or team id.
5. The shape of `/v1/config`'s language list, so the Games and languages pane can intersect it with `GameCapabilities.languages`.
6. The expanded-width breakpoint against whatever window-size API Phase 1 settles on after #402.

## Rollout

Nothing starts before this document is accepted. Implementation is split so that the switch-over depends on as little as possible.

| Stage | When | Contents | Needs |
|---|---|---|---|
| A. Foundation | Phase 1 | The four settings modules, `AppSettings`, theme and display settings moved from `:common:settings`, per-user store, version-marker cleanup; the settings shell with Appearance, About (links, licences) and Help and diagnostics (app and device rows); `:ui:attribution`. Deletes the mock and `:common:settings`. | Metro and `UserScope` (#407), Compose resources (#404), `api` renames (#393), the app module split (#410), Circuit conventions (#413) |
| **B. Switch-over minimum** | Phase 3, merged before or with #440 | See below | Stage A; `:games:api` (#433); direct mode (#431) |
| C. Before public release | Phase 3, after #440 | Data and storage pane (clear caches, sizes); backend status and "update required"; card attribution; legal links; requests-today counter | Catalog database (#434); the maintainer's answers 5 and 7 |
| D. Later | Phases 4 to 6 | Default game (second game); export and delete; valuation condition (pricing design); account, subscription and ads sections (design 0003) | Their own designs |

**The minimum subset for the switch-over (#440, hard date 2027-03-01).**

1. `CatalogSettings` with enabled languages per game, and the Games and languages pane with the Japanese switch for Pokémon.
2. `SecretStore` for the JVM, `ScrydexConnection`, and the Scrydex connection pane: team id and key entry, check on save, the paid-plan notice and the cost table.
3. The "Connect Scrydex" error state on desktop catalog screens, linking to the pane.
4. Whatever of Stage A has not landed: the modules, the per-user store and the settings shell. The mock cannot host items 1 to 3.

Without item 1, Japanese cards are in the data layer and unreachable. Without items 2 and 3, desktop has no data and #440's acceptance line "Desktop works with a user-supplied key" cannot pass. Everything else on this screen can follow.

**Issues**, filed after acceptance: Stage A's data layer; Stage A's UI; `:infra:secrets` with the per-OS checks; the Scrydex connection pane; Games and languages; Stage C.

**Backing out.** Stage A is a revert; the theme keys are unchanged, so a user's theme survives it. Stage B's panes can be removed without touching stored data, since unread keys are harmless and "Remove key" clears the credential-store item. If key storage proves unworkable on one OS, that OS uses the this-run-only store, which is already a supported path.

---

## Appendix A: Settings catalogue

Stage is where the setting first appears in the UI or is first read: A, **B (switch-over minimum)**, C or D.

| Setting | Interface | Scope | Type | Default | Key | Read by | Stage |
|---|---|---|---|---|---|---|---|
| Theme mode | `ThemeSettings` | App | `ThemeMode` | System | `pref_theme` | Root theme | A |
| Dynamic colour | `ThemeSettings` | App | `Boolean` | `false` | `pref_dynamic_colors` | Root theme (Android) | A |
| Settings version | internal | App | `Int` | absent | `settings_version` | Start-up cleanup | A |
| Browse grid density | `DisplaySettings` | User | `CardGridStyle` | Small | `pref_browse_grid_style` | Browse and search | A |
| Expansion grid density | `DisplaySettings` | User | `CardGridStyle` | Small | `pref_expansion_grid_style` | Expansion detail | A |
| Expansion card style | `DisplaySettings` | User | `ExpansionCardStyle` | Large | `pref_expansion_card_style` | Expansion list | A |
| Deck card layout | `DisplaySettings` | User | `DeckCardConfig` | today's default | `pref_deck_card_config` | Deck list | A |
| Deck sort order | `DisplaySettings` | User | `SortOption` | Updated | `pref_deck_sort_order` | Deck list (edited there) | A |
| Booster pack sort order | `DisplaySettings` | User | `SortOption` | Updated | `pref_booster_pack_sort_order` | Booster pack list (edited there) | A |
| Image export layout | `DisplaySettings` | User | `ImageExportConfig` | today's default | `pref_image_export_config` | Deck image export | A |
| **Card languages** | `CatalogSettings` | User | `Set<String>` per game | `{en}` | `pref_langs_<game slug>` | Expansion list, search | **B** |
| **Search language** | `CatalogSettings` | User | `String` per game | `en` | `pref_search_lang_<game slug>` | Search | **B** |
| **Scrydex team id and key** | `ScrydexConnection` | App, secret store | two strings | none | item `scrydex` | Direct-mode client | **B** (desktop) |
| Scrydex key hint, last check | `ScrydexConnection` | App | string, instant, enum | none | `scrydex_key_hint`, `scrydex_checked_at` | Scrydex connection pane | **B** (desktop) |
| Default game | `CatalogSettings` | User | `Game` | Pokémon | `pref_default_game` | App start, new deck | D |
| Valuation condition | `PriceSettings` | User | `String` | `NM` | `pref_valuation_condition` | Deck and collection value | D |

Actions and read-only rows, which store nothing:

| Row | Pane | Stage |
|---|---|---|
| App version, build commit, device | Help and diagnostics | A |
| Source, report an issue | About | A |
| Open-source licences | About, then `AttributionScreen` | A |
| **Paid-plan notice, cost table, key check and credit usage** | Scrydex connection | **B** (desktop) |
| Data source, backend status, update required | Help and diagnostics | C |
| Clear catalog cache, clear image cache, storage sizes | Data and storage | C |
| Card attribution, privacy policy, terms | About | C |
| Requests sent today | Scrydex connection | C |
| Export my data, delete my data | Data and storage | D |
| Account, subscription, ads | reserved slot | D (design 0003) |

Card languages are stored as a comma-joined list of lower-case language codes, which contain no commas. The effective set for a game is the stored set, restricted to the languages the game offers, plus `en`.

## Appendix B: Interface and state sketches

Sketches. Names are settled in implementation review.

```kotlin
// :features:settings:api
interface DisplaySettings {                    // UserScope
  var browseCardGridStyle: CardGridStyle
  fun observeBrowseCardGridStyle(): StateFlow<CardGridStyle>
  var expansionCardGridStyle: CardGridStyle
  fun observeExpansionCardGridStyle(): StateFlow<CardGridStyle>
  var expansionCardStyle: ExpansionCardStyle
  fun observeExpansionCardStyle(): StateFlow<ExpansionCardStyle>
  var deckCardConfig: DeckCardConfig
  fun observeDeckCardConfig(): StateFlow<DeckCardConfig>
  var deckSortOrder: SortOption
  fun observeDeckSortOrder(): StateFlow<SortOption>
  var boosterPackSortOrder: SortOption
  fun observeBoosterPackSortOrder(): StateFlow<SortOption>
  var imageExportConfig: ImageExportConfig
  fun observeImageExportConfig(): StateFlow<ImageExportConfig>
}

interface PriceSettings {                      // UserScope; reserved, not shown
  var valuationCondition: String               // "NM"
  fun observeValuationCondition(): StateFlow<String>
}

interface UserSettingsStore {                  // AppScope
  fun clear(sessionId: String)
}

interface DataControls {                       // UserScope
  fun observeStorage(): Flow<StorageInfo>      // catalog, image cache and user database sizes
  suspend fun clearCatalog()
  suspend fun clearImageCache()
  suspend fun exportUserData(): ExportResult
  suspend fun deleteUserData()
}

sealed interface DataSource {
  data class Backend(val host: String) : DataSource
  data object Direct : DataSource
}

data class SettingsCapabilities(
  val dynamicColor: Boolean,
  val dataSource: DataSource,                  // Backend(host) | Direct
  val keyEntry: Boolean,                       // true on desktop only
)
```

```kotlin
// :data:network:api
interface ScrydexConnection {
  fun observe(): StateFlow<ScrydexConnectionState>
  suspend fun save(teamId: String, apiKey: String): ScrydexConnectionState   // stores, then checks
  suspend fun check(): ScrydexConnectionState                                // re-checks the stored key
  suspend fun remove()
}

sealed interface ScrydexConnectionState {
  data object NoKey : ScrydexConnectionState
  data class Saved(val keyHint: String, val check: KeyCheck, val storage: SecretStorageKind) : ScrydexConnectionState
}
sealed interface KeyCheck {
  data object NotChecked : KeyCheck          // saved while offline
  data object Checking : KeyCheck
  data class Valid(val usage: CreditUsage?, val checkedAt: Instant) : KeyCheck
  data object Rejected : KeyCheck            // Scrydex refused the key or team id
  data object CreditCapReached : KeyCheck    // 403 CREDIT_CAP_HIT
  data class Failed(val message: String?) : KeyCheck   // network or server error; the key is kept
}
data class CreditUsage(val used: Int, val total: Int, val remaining: Int)
```

```kotlin
// :infra:secrets:api
enum class SecretStorageKind { MacKeychain, WindowsProtectedFile, LinuxSecretService, ThisRunOnly }

interface SecretStore {
  val kind: SecretStorageKind
  suspend fun get(name: String): String?
  suspend fun put(name: String, value: String)
  suspend fun remove(name: String)
}
```

```kotlin
// :features:settings:ui
@Stable
data class SettingsUiState(
  val panes: List<SettingsPane>,               // ordered; an account pane will be first
  val applicationInfo: ApplicationInfo,
  val games: GamesSettingsInfo,
  val appearance: AppearanceSettingsInfo,
  val scrydex: ScrydexSettingsInfo?,           // null outside direct mode
  val data: DataSettingsInfo,
  val diagnostics: DiagnosticsInfo,
  val eventSink: (SettingsUiEvent) -> Unit,
) : CircuitUiState

@Immutable data class GamesSettingsInfo(val games: List<GameLanguages>, val defaultGame: Game?)  // null hides the row
@Immutable data class GameLanguages(val game: Game, val languages: List<LanguageOption>)
@Immutable data class LanguageOption(val code: String, val enabled: Boolean, val locked: Boolean)

@Immutable data class AppearanceSettingsInfo(
  val themeMode: ThemeMode,
  val dynamicColor: Boolean?,                  // null hides the row
  val browseGridStyle: CardGridStyle,
  val expansionGridStyle: CardGridStyle,
  val expansionCardStyle: ExpansionCardStyle,
  val deckCardConfig: DeckCardConfig,
)

@Immutable data class ScrydexSettingsInfo(
  val connection: ScrydexConnectionState,
  val requestsToday: Int?,
  val saving: Boolean,
)

@Immutable data class DataSettingsInfo(
  val storage: LoadState<out StorageInfo>,
  val working: DataAction?,
  val directMode: Boolean,                     // adds the credits warning to the clear dialog
)

@Immutable data class DiagnosticsInfo(
  val dataSource: DataSource,
  val backend: LoadState<out BackendStatus>?,  // null in direct mode
  val updateRequired: Boolean,
  val catalogContentVersion: Int,
)

sealed interface SettingsUiEvent : CircuitUiEvent {
  data object Back : SettingsUiEvent
  data class PaneClick(val pane: SettingsPane) : SettingsUiEvent

  sealed interface GamesEvent : SettingsUiEvent {
    data class LanguageEnabled(val game: Game, val language: String, val enabled: Boolean) : GamesEvent
    data class DefaultGame(val game: Game) : GamesEvent
  }
  sealed interface AppearanceEvent : SettingsUiEvent { /* one per row */ }
  sealed interface ScrydexEvent : SettingsUiEvent {
    data class Save(val teamId: String, val apiKey: String) : ScrydexEvent
    data object CheckAgain : ScrydexEvent
    data object RemoveKey : ScrydexEvent
    data object OpenPricing : ScrydexEvent
  }
  sealed interface DataEvent : SettingsUiEvent {
    data object ClearCatalog : DataEvent
    data object ClearImageCache : DataEvent
    data object Export : DataEvent
    data object DeleteUserData : DataEvent
  }
  sealed interface AboutEvent : SettingsUiEvent { /* one per link, plus Licences */ }
  sealed interface DiagnosticsEvent : SettingsUiEvent { data object Copy : DiagnosticsEvent }
}
```

The text being typed into the key fields is held in plain `remember` state in the pane, not `rememberSaveable`, so it is never written to saved instance state. It reaches the presenter only inside `ScrydexEvent.Save`.

**DI.** `ScrydexConnection` has a no-key implementation contributed by `:data:network:impl`, replaced by the real one where `:data:network:direct` is linked. The presenter therefore always has one and decides visibility from `SettingsCapabilities`, not from nullability.

## Appendix C: Desktop key storage

All of this is *unverified* until the checks in Open questions are run on real machines.

| OS | Write | Read | Failure handling |
|---|---|---|---|
| macOS | Add or update a generic password item (service: the app's bundle id; account: `scrydex`) through the Security framework via JNA | Copy the item's data at app start | The user denying Keychain access, or any error status, switches this run to the in-memory store and the pane says so |
| Windows | Encrypt the value with DPAPI (current-user scope) and write it to `scrydex.bin` in the app-data directory | Read and decrypt at app start | A decrypt failure (for example a profile moved to another machine) is treated as "no key" and the file is deleted |
| Linux | `secret-tool store` with attributes naming the app, the secret written to its standard input | `secret-tool lookup` | `secret-tool` missing, a non-zero exit or a timeout switches this run to the in-memory store |

- **Why JNA on macOS and not the `security` command.** An item written by the `security` tool is readable by that tool without a prompt, and so by any process that can run it. An item written by the app is tied to the app's signature.
- **Why a DPAPI file on Windows and not Credential Manager.** JNA's platform library already wraps DPAPI; Credential Manager would need hand-written bindings. Both tie the secret to the Windows user.
- **The secret never appears in a command line** on any OS, where other processes could read it.
- **JNA is a new desktop-only dependency.** It needs keep rules in the desktop release build.
- **No environment-variable or config-file override** is offered for the key in release builds. Developers use the Gradle properties design 0002 describes.

Manual check per OS, recorded on the implementation PR: save a key, quit, relaunch and confirm it is found; remove it and confirm the item is gone from the OS store; deny access (macOS) or stop the keyring (Linux) and confirm the this-run-only path and its message.

## Appendix D: Campfire reference and departures

Read on GitHub `main`, 2026-12-29.

| Campfire | Used here as |
|---|---|
| `features/settings/api/.../ThemeSettings.kt` and siblings | The interface shape |
| `features/settings/impl/.../AppSettings.kt` | Copied: property helpers with `observe(): StateFlow` |
| `features/settings/impl/.../UserPrefixedSettings.kt`, `DefaultUserSettingsStore.kt` | Copied: per-user keys under `user:<id>:` |
| `features/settings/impl/.../PreferencesPlatformComponent.kt` (per platform) | Copied: one `ObservableSettings` per platform |
| `features/settings/test/.../Fake*Settings.kt` | The fake shape: `MutableStateFlow` per setting |
| `features/settings/ui/.../SettingsUi.kt`, `SettingsUiState.kt`, `panes/SettingPaneLayout.kt` | The screen structure: pages, one state, one- and two-pane layouts |
| `features/settings/ui/.../composables/*` | The row composables |
| `ui/attribution/*`, `core/.../LicenseAttributionLoader.kt` | The licences screen |
| `core/.../app/ApplicationInfo.kt`, `ApplicationUrls.kt` | Version, build and link values |

Departures, each with its reason:

| Departure | Reason |
|---|---|
| `SettingsScreen` lives in `:features:settings:api`, not `:common:screens` | DeckBox's convention (`CLAUDE.md`, #413): screen keys live in the feature's `api` module |
| The anonymous session's settings are prefixed too. Campfire uses unprefixed keys when signed out. | DeckBox always has a session id, and the user database is already named by it |
| `CatalogSettings` uses functions keyed by game instead of `var` properties | A property cannot take a game |
| Switch rows are one `toggleable` node | One screen-reader stop per setting |
| A `SecretStore` with real desktop storage | Campfire's desktop keeps secrets in plain preferences; design 0002 requires the OS credential store |
| No account, connection, playback, sleep, updates or developer panes | Not DeckBox features, or not designed yet |

## Appendix E: Wording

Draft English strings for the parts whose wording is a requirement.

**Scrydex connection, notice**

> **The desktop app needs your own paid Scrydex plan.** DeckBox does not include or sell one. Every request this app sends is billed to your Scrydex account in credits. Decks, collections and favorites keep working without a key. *See Scrydex plans*

**Scrydex connection, cost table** (from design 0002's direct-mode table)

| Action | Cost |
|---|---|
| Open an expansion | 1 credit per 100 cards; prices refresh at most once a day |
| Search | 1 credit per page of 100 results |
| Open a card that is not loaded yet | 1 credit |
| Refresh the expansion list | 1 credit per page, at most once a day |
| Price a deck or the collection | 1 credit per 100 cards, at most once a day |
| Open, edit or validate a deck | Free |
| Check this key | 1 credit |

> Estimates from Scrydex's published rates. Scrydex decides the actual charge.

The figures are replaced with measured ones after the verification spike (#425). If the spike changes design 0002's table, this table changes with it.

**Key status**

| State | Text |
|---|---|
| No key | Enter your Scrydex team ID and API key to browse cards and prices. |
| Checking | Checking your key... |
| Valid | Key works. Checked {time}. Credits used this billing cycle: {used} of {total}. Scrydex updates this figure every 20 to 30 minutes. |
| Rejected | Scrydex did not accept this team ID and key. Check both and try again. |
| Credit cap reached | Your Scrydex credit cap has been reached. Scrydex will not answer requests until your billing cycle resets or you raise the cap. |
| Failed | Could not reach Scrydex. Your key is saved and has not been checked. |
| This run only | This computer has no credential store DeckBox can use. Your key is kept until you quit and will be asked for again. |

**Clear catalog cache, confirmation**

> Clear downloaded card data? Your decks, collection and favorites are not affected. Prices will be unavailable until they are downloaded again.

In direct mode, added: *Downloading again uses your Scrydex credits.*

**Card attribution, Pokémon** (draft; needs the maintainer's review)

> Pokémon and Pokémon character names are trademarks of Nintendo, Creatures Inc. and GAME FREAK inc. Card images and text are © their respective owners. DeckBox is not produced, endorsed, supported by or affiliated with Nintendo, Creatures Inc., GAME FREAK inc. or The Pokémon Company.
>
> Card data and prices from Scrydex.

Each later game adds its own notice with the game.

## Appendix F: Test list

**`:features:settings:impl`**

- Every helper in `AppSettings`: default when absent, round trip, `observe()` emits the current value then each change, `observe()` returns the same instance.
- `UserPrefixedSettings`: two sessions do not see each other's keys; `clear` removes only its own; `keys` and `size` are scoped.
- Every per-user key, with the longest game slug and a UUID session id, is 80 characters or fewer (JVM test).
- Version marker: absent marker removes all but the theme keys and writes the marker; present marker changes nothing.
- `CatalogSettings`: `en` is always in the set; disabling `en` is ignored; unknown stored codes are dropped at read; disabling the current search language resets it to `en`; languages are independent per game.
- `DataControls.clearCatalog` empties the catalog tables and leaves the user database untouched (uses the in-memory database helpers).

**`:infra:secrets`**

- Contract test (fake and in-memory fallback): absent returns null, put then get, overwrite, remove, remove when absent.
- Windows protected file: a corrupt file reads as absent and is deleted (JVM test with the encryption step faked).

**`:data:network:direct`** (`ScrydexConnection`)

- Save stores, then checks; each response maps to its `KeyCheck`.
- A failed check keeps the stored key. Remove clears the store, the hint and the last-check values.
- The key hint is the last four characters and nothing else is written outside the secret store.

**`:features:settings:ui`, presenter**

- Initial state reflects the fakes.
- Pane list for mobile with backend, desktop with direct mode, and Android debug with direct mode (Burst).
- Each `GamesEvent`, `AppearanceEvent`, `ScrydexEvent`, `DataEvent` reaches its fake.
- Blank team id or key: no call to `save`, field error set.
- `PaneClick` navigates to `SettingsScreen(page)`; `Back` pops.
- Clear catalog: confirmation required; direct mode sets the credits warning.
- Diagnostics text contains version and data source and never the key or team id.

**`:features:settings:ui`, UI (JVM)**

- The masked key field exposes no key text in semantics, and a saved key shows only its hint.
- The Scrydex connection pane shows the notice and all cost rows.
- A switch row is one node with the switch role and toggles on click and on Space.
- Two-pane layout shows the pane for `screen.page`; single-pane root shows the list.
