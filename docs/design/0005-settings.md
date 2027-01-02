# Design 0005: Settings rebuild

## Status

**Accepted (2026-12-29).** Revision 2. Tracking issue: #463 (parent #388). PR: #467.

- **Revised together with** design 0004 (pricing UI, PR #468) and design 0006 (multi-game UX, PR #466). The one list of what the switch-over (#440) needs across all three is [`switch-over-scope.md`](switch-over-scope.md), which arrives with PR #466.
- Campfire facts were read from its code on GitHub `main` on 2026-12-29.
- **Nothing here has been prototyped.** The desktop key storage in particular rests on operating-system behaviour that has to be checked on real machines; every such point is marked *(unverified)* and listed in [Appendix J](#appendix-j-to-verify-before-implementation).

## Amendment 1 (2026-12-29): the Japanese cards tip

**Accepted by the maintainer on 2026-12-29** (PR #510). Design 0006, section 2 asks for a one-time tip on Browse, but no design gave its wording or a setting that remembers it was dismissed (#489).

| # | Where | Change |
|---|---|---|
| A1 | Section 3, Appendix A | One per-user boolean, `japaneseTipDone`, on `GameSettings`. |
| A2 | Appendix E | The tip's wording. |

## Amendment 2 (2026-12-30): export and delete

**Accepted by the maintainer on 2026-12-30** (PR #533, round 13). Design 0007 is the follow-up that Appendix H asked for. It specifies the export file and what "Delete my data" removes.

| # | Where | Change |
|---|---|---|
| A1 | Section 2, Appendix B | Every settings interface has a `reset()` that removes its stored keys and emits the defaults. The per-user store removes everything under its prefix. |
| A2 | Section 4 | `DirectModeUsage` has a `reset()`, and builds without direct mode bind `NoDirectModeUsage`. |
| A3 | Appendix B | `SettingsCapabilities` gains `shareExport`. |
| A4 | Appendix H | Export and delete point to design 0007. Clearing the catalog closes and reopens its driver. |

## Amendment 3 (2026-12-31): a stored key that cannot be read

**Accepted by the maintainer on 2026-12-31** (PR #601, round 17). Appendix E has a status for a stored key that cannot be read, and #501 must show it, but neither `ScrydexKeyState` nor `SecretStore` can report it. Appendix C also sends a denied Keychain read to the this-run-only store, whose message ("Your key is kept until you quit") is wrong when there is no key in hand. The text below is corrected in place and marked "amendment 3".

| # | Where | Change |
|---|---|---|
| A1 | Section 5, Appendix B | A third state, `ScrydexKeyState.Unreadable(storage, canRetry)`, and `retryRead()` to leave it. [The rules](#stored-key-unreadable) are in section 5. |
| A2 | Appendix B | `SecretStore` calls throw `SecretStoreException` when they fail. Null from `get` only means that there is no such secret. |
| A3 | Section 5, Appendices C and F | A store no longer falls back by itself. A failed read gives `Unreadable`; after a failed save the credential store keeps the key for this run. |
| A4 | Section 2, Appendices A and C | What is saved in the preferences about a key, and [in what order](#key-records), so that a key is never left behind without a record. This also settles what `remove()` does. |
| A5 | Appendix E | Texts for a read that can be tried again and for a failed removal. The this-run-only text no longer says that the computer has no credential store, since the store may only have refused. |
| A6 | Section 5 | Catalog and price surfaces treat the state as no key. Design 0004 gets a pointer. |

**Maintainer decisions** (2026-12-31, round 17)

| # | Point | Decision |
|---|---|---|
| D1 | Where the state belongs | Its own `ScrydexKeyState` case, rather than a `KeyCheck` case under `Saved`. `KeyCheck` is what Scrydex said about a key; here nothing was asked, and there is no key to send. |
| D2 | Where a new key goes after a failed read | To the system's store, and to memory only if that fails. One refused prompt then does not cost the user a key entry on every launch. On macOS the old item is deleted first, because overwriting it may keep what made it unreadable. |
| D3 | The pane's texts | The three texts marked "amendment 3" in Appendix E. When reading again could work, the text offers *Try again* first, because the key may be fine. |
| D4 | What prices and catalog screens show | The same as with no key (`RefreshOffer.NoKey`, "Connect Scrydex"). *Open settings* leads to the pane, which explains. |

**Follow-up.** #496 builds A1 to A4 and the tests, and #501 builds A5, *Try again* and the failed removal. #497 and #499 drop the fallback inside the store, #497 also replaces `SecItemUpdate` with delete and add, #499 takes the `secret-tool` rules, and #498 takes the new manual checks. #493 follows the pointer in design 0004.

## Amendment 4 (2027-01-01): what the switch-over built

**Accepted by the maintainer on 2027-01-01** (PR #628). The switch-over (#440) was built on `phase3/switch-over` before these points went through design review. This amendment lists where the merged code added wording or behaviour that this document did not specify, or departed from it. Quoted texts are the strings in the code. The text below is corrected in place and marked "amendment 4".

Status:

- **Accepted as built:** this document was silent, and the built behaviour is now the design. Where the text below says nothing on a point, the table is the specification.
- **Departure, accepted as built:** the code contradicted this document, whose text is corrected below.
- **Changed:** the built behaviour was not accepted. The text below states the decided behaviour, and the code does not conform until the row names the pull request that built it.
- **Follow-up accepted:** accepted 2027-01-01, and not built until the row names the pull request that did. The row describes what was built at the time, and the note what was decided.

| # | Where | This document | Built | Why | Status |
|---|---|---|---|---|---|
| A1 | Section 4, "With no key" and "The daily limit"; Appendix E | The notices have a button, or a link, to the Scrydex page | Where Settings does not list that page, the notices have no *Open settings*, and the limit notice says only "Cards already downloaded are still shown." (`CatalogNotice`, PRs #623 and #627) | The button would open a page that is hidden | **Departure, accepted as built** ([note](#amendment-4-a1)) |
| A2 | Design 0006, section 2, "The tip" | The Japanese cards tip stays until it is dismissed or Japanese is switched on | Hidden while the catalog cannot be asked: no catalog in the build, no key, or the limit reached. It returns afterwards (`BrowsePresenter`, PR #625) | It would advertise cards that cannot be browsed | **Departure, accepted as built** ([note](#amendment-4-a2)) |
| A3 | Section 8, "The three catalog states" | Three states | A fourth, for a build without a catalog: "The card catalog is not available in this build." / "Your decks and collection work without it." It has no button (`CatalogNotice.NotInBuild`, PR #623) | Release builds have no catalog until the real clients exist | Accepted as built |
| A4 | Section 5, the `ScrydexCredentialStore` interface; Appendix I | Settings lists the Scrydex page on desktop | The interface has one more property, `val acceptsKeys: Boolean`. The page is listed only if it is true, and it is false in every build until #496 (PR #604) | The page would take a key that nothing keeps | **Departure, accepted as built** (round 18) ([note](#amendment-4-a4)) |
| A5 | Section 5, "Remove" | Silent on a confirmation | "Remove your Scrydex key from this computer?" with *Remove* and *Cancel*. Focus starts on *Cancel* (`ScrydexKeySection`, PR #604) | Once removed, the key has to be typed in again | Accepted as built (round 18) |
| A6 | Section 5, "Try again" | Silent on a second failure | "Still could not read your key." until the state changes or the user tries again (`ScrydexKeyStatus`, PR #604) | The status would look as if nothing had happened | Accepted as built (round 18) |
| A7 | Appendix E, "Key status" and "Daily limit"; figures 2 and 3 | Silent, or the figure does not fit every case | The nine defaults of PR #604. **Texts:** "Your key is saved and has not been checked."; the same after "Today's credit limit is reached." when the limit stopped the check; "Enter your Scrydex team ID." and "Enter your Scrydex API key."; on Windows "Stored in the file {path}." without "not in DeckBox's files". **Controls:** an empty limit field means "No limit"; *Cancel* leaves *Replace key*; *Check again* shows for every saved key except while it is checked or was not accepted; the list has no status line under the page's title; at the limit a refresh offer stays, disabled, with the reason | Gaps found while building the page | Accepted as built (round 18) |
| A8 | Appendix E, "Key removed, item not deleted" | Silent on how long the text stays | In the phone layout it is lost when the user leaves the page (PR #604) | It is kept with the page and nowhere else | Accepted as built (round 18) |
| A9 | Section 8; figure 3, panel F | The offer is shown above a stored expansion, search or expansion list | **Browse and picker:** above the cards, below the tip. **Expansions:** below the Favorites row; 1 credit per 100 expansions. **Expansion:** above the progress bar; 1 credit per 100 cards, which is right for all its pages together, although they are fetched as the user scrolls (`refreshOffer` in `CatalogStatus.kt`, `ExpansionsContent`, PR #623). A search is A15 | The figure gives no exact place | Accepted as built |
| A10 | Appendix E, "Stored data past its window" | Silent on a refresh that is running | "Refreshing…" with a spinner, in place of the button (`CatalogNotice`, PR #623) | Nothing would show that the tap did anything | Accepted as built |
| A11 | Section 8; design 0002, "Direct mode" | Silent on what happens to a screen when a block ends. Design 0002: a credit is spent when the user opens something that is not stored, or asks for a refresh and has seen its cost | The screen tries again by itself (`OnCatalogUnblocked`, PR #623; `CardPricesPresenter`). On Browse, in the picker and on an expansion that repeats **any** load that failed, also a refresh of cards that are stored. Card detail fetches prices that are not stored. A block also ends when the day's count starts again at midnight, so a blocked screen that was left open could spend a credit with nobody there | The reason for the failure is gone, for example because a key was saved. The cost was not thought through | **Changed**, built in [#637](https://github.com/r0adkll/DeckBox/pull/637) ([note](#amendment-4-a11)) |
| A12 | Section 8 | The states are for Browse, Expansions, expansion detail and prices | Also on card detail for a card that is not stored, and in the deck text importer, above the text (PR #624) | They cannot ask the catalog either | Accepted as built |
| A13 | Design 0006, section 2, "The tip" | "Browse shows a one-time tip" | Not in the card picker. On Browse it scrolls away with the cards, and is not drawn while the first page loads (`BrowsePresenter`, `BrowseUi`, PR #619) | Its button would lead out of building a deck | Accepted as built |
| A14 | Appendix E, "Catalog states" | "Connect Scrydex to browse cards." and "Cards already downloaded are still shown." | The same texts where the notice stands in for a price card or a deck's value. The limit notice and A3's "The card catalog is not available in this build." stand in for a value too (`CatalogNotice`, PRs #624 and #625) | This document gives no others, but they speak of browsing cards, and there the user looks at a price | **Follow-up accepted**, built in [#639](https://github.com/r0adkll/DeckBox/pull/639) ([note](#amendment-4-a14)) |
| A15 | Section 4, "The daily limit"; section 8 | "Everything already downloaded stays usable." Silent on what a refresh of several pages discards | Fetching the first page of a list deletes its other stored pages (`CardListingFetcher.fetch`). **Search, and an expansion with a filter on:** "Refresh · 1 credit" on a result of 3 pages drops pages 2 and 3, and scrolling to them costs 1 credit each, which nothing says. **Expansion:** the stated total is right, but if the limit or a failure comes midway, the later cards are no longer listed | Pages of two different fetches may not fit together | **Changed**, built in [#638](https://github.com/r0adkll/DeckBox/pull/638) ([note](#amendment-4-a15)) |
| A16 | Section 8, "The three catalog states" | Silent on a refresh that fails. Design 0004 makes that silent for prices only | When a refresh of stored cards or expansions fails, the offer comes back and nothing says why. Only where the list of cards is cut short does an error follow the last card (`laterPageError` in `CatalogStatus.kt`, `ExpansionsPresenter`, PR #623) | The stored data stays, with its date. But the user asked, and a failed request may have cost a credit | **Follow-up accepted**, built in [#638](https://github.com/r0adkll/DeckBox/pull/638) ([note](#amendment-4-a16)) |

A4 to A8 were decided in round 18 (PR #604).

A11, A15 and A16 come from [#629](https://github.com/r0adkll/DeckBox/issues/629), and A14 from [#636](https://github.com/r0adkll/DeckBox/issues/636). All four are built ([#637](https://github.com/r0adkll/DeckBox/pull/637), [#638](https://github.com/r0adkll/DeckBox/pull/638), [#639](https://github.com/r0adkll/DeckBox/pull/639)). As first built, the items of #629 could spend Scrydex credits in a way the designs do not allow or do not say, or hide that a request failed. None of them could happen, because no build links a direct client yet. #629 blocks the one that will (#431). The table describes them as built, and the notes say what was decided.

<a id="amendment-4-a1"></a>**A1. Notices without a button.** This applied until #496 let Settings list the page on desktop.

<a id="amendment-4-a2"></a>**A2. The tip while the catalog is blocked.** Design 0006, section 2 says so now.

<a id="amendment-4-a4"></a>**A4. The Scrydex page on desktop.** Hidden until #496, which binds a store that keeps a key on desktop.

<a id="amendment-4-a11"></a>**A11. Trying again when a block ends.** Decided: in backend mode, as built. In direct mode a screen tries again by itself only after the user has saved a key or raised the limit, never when the day's count starts again, and it never repeats a refresh. Otherwise it waits for a tap. No usage counter exists yet, so the midnight case follows from the interface and has not been observed.

<a id="amendment-4-a14"></a>**A14. The notices in place of a price or a value.** Decided: build it now. The texts are in Appendix E, and need a parameter on `CatalogNotice`.

<a id="amendment-4-a15"></a>**A15. What a refresh discards.** Decided: a refresh must do one of these two things. The implementation chooses.

| Option | Cost to the user | Effect |
|---|---|---|
| **1. Keep the old pages until each is replaced (preferred)** | As stated on the button | Cards can appear twice or be missing where the two fetches meet |
| 2. Keep dropping them, and state the full cost | 1 credit per stored page, for example "Refresh · 3 credits" | A limit or a failure midway still shortens the list |

**Decided by the implementation, not yet seen by the maintainer** ([#638](https://github.com/r0adkll/DeckBox/pull/638)). Option 1 is built, with two things that the option does not say:

- **A refresh of a search fetches every stored page that is out of date, and its button counts all stored pages**, for example "Refresh · 3 credits". With only the first page fetched, the others would stay out of date and the offer would never go away.
- **The button of an expansion can say more than is spent.** It keeps the number of A9, 1 credit per 100 cards of the whole expansion, but only stored pages are fetched. Any refresh that is continued after a failure also spends less than its button says, because the pages that were already replaced are not fetched again.

<a id="amendment-4-a16"></a>**A16. A refresh that failed.** Decided: one line with the offer, such as "Could not refresh. Try again later.", for cards and expansions.

<a id="amendment-5"></a>
## Amendment 5 (2027-01-01): measured costs

**Accepted by the maintainer on 2027-01-02** (PR #648). From the first measurement with a live key (#425), made on 2027-01-02 UTC. The findings are in `docs/research/scrydex-live-verification.md`, merged with PR #646. It goes with [amendment 7 of design 0002](0002-scrydex-access-and-proxy.md#amendment-7).

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 4, "The daily limit" | Checking a key is not counted and not refused at the limit. `FailureReason.DailyLimit` goes, and with it the text for a check that the limit stopped (amendment 4, A7). | The usage endpoint costs 0 credits. |
| A2 | Section 4, "The daily limit" | The count follows the cost that Scrydex states in each answer. **Failed requests count.** | A `400`, a `404` and a `500` cost 1 credit each. |
| A3 | Appendix E, cost table | "Check this key: Free", a row for requests that fail, and a footer without "published rates". The *Check again* button names no cost. | Measured. The other figures were right. |
| A4 | Section 5, "Checking a key"; Appendix E, "Not accepted" | "Scrydex did not accept this key and team ID." Neither is named as the wrong one. | A wrong key and a wrong team id both give a `401`. |
| A5 | Section 5; Appendix E, "Valid" | The sentence about a delay of 20 to 30 minutes goes. | The figure agreed with the response headers in all four comparisons. That is a small sample, so the pane promises nothing either way. |
| A6 | Section 5; Appendix B | `used` is `total_credits_consumed` and `total` is `allocated_credits`. | The field names are known. |
| A7 | Appendix J, item 6 | Says what is answered. | |
| A8 | Section 4; Appendix E, "Retry" | In direct mode **every Retry that sends a request names its cost**. Changes accepted design 0006, amendment 4, A28 (Q5). | A failed request costs as much as one that works. |
| A9 | Section 4; Appendix E, "Requests that are not sent" | A failure that was charged is shown again, not sent again, until the user presses Retry. After a `400` there is no Retry. A query that the app knows it cannot ask is refused for free (Q5). | Design 0002, amendment 7, A3. |

**Maintainer decisions** (2027-01-02)

| Row | Point | Decision |
|---|---|---|
| A8 | Retry in direct mode | Names its cost, as proposed |
| A9 | Failures that were charged | Not repeated without a tap, as proposed |

<a id="amendment-5-q5"></a>**Q5. Failures that cost credits,** as it was put. Chosen: the first option. The rule is that nothing spends the user's credits without an action that has shown its cost. Now that failures are charged, two accepted behaviours get around it: most Retry buttons name no cost (design 0006, amendment 4, A28), and opening a screen again sends the failed request again.

| Option | Effect | To build |
|---|---|---|
| **Recommended: A8 and A9** | Every Retry that can cost something says so, and a failure that was paid for is sent again only by Retry | Small to medium: `CatalogError` already takes the text; the memory of failures is new, in the direct client |
| Name the cost only | A screen that keeps failing still costs 1 credit for each visit | Small |
| Leave both | The expansion list's plain "Retry" costs 3 credits | Nothing |

<a id="amendment-6"></a>
## Amendment 6 (2027-01-02): a short key has no hint

**Accepted by the maintainer on 2027-01-02** (PR #PRNUM, round 21). An erratum from building the key store (#496, PR #656). It goes with [amendment 8 of design 0002](0002-scrydex-access-and-proxy.md#amendment-8) and amendment 7 of design 0006.

| # | Where | This document | Built | Why | Status |
|---|---|---|---|---|---|
| A1 | Section 5, "Handling the key"; Appendices C, E and F | The last four characters of the key are always shown | A key of fewer than 12 characters shows no hint (`ScrydexCredentials.keyHint`, PR #656). If it is valid, the pane says "Your key works." | A short mistyped value would be displayed whole, and with a system's store written to the preferences | **Departure, accepted as built** (round 21) |

Design 0002, amendment 8, A3 also changes section 4, "Failures", and section 8, "When a block ends": saving a key clears the remembered failures.

## Changes in this revision

This revision answers the independent review on PR #467 and applies the maintainer's round 6, round 7 and round 8 decisions.

**Maintainer decisions applied**

| Decision | Effect here |
|---|---|
| Secure storage of the desktop Scrydex key **is a gate for the switch-over** | It stays in the switch-over stage, against the reviewer's suggestion to move it later. The section is corrected so it can be built as written (section 5, [Appendix C](#appendix-c-desktop-key-storage)). The risk to the target date is stated in [`switch-over-scope.md`](switch-over-scope.md). |
| No credential store: keep the key for the current run only | Section 5. There is no option to save it unprotected. |
| Desktop is packaged with Compose Multiplatform's own packaging and signing, not Conveyor | Section 5 says what that means for macOS signing, notarisation and the Keychain. |
| This document owns game and language settings; design 0006 consumes them | One interface, `GameSettings`, in `:features:settings:api`. It gains card text mode and, with the second game, the current game and My games (section 3). Design 0006 drops its own copy. |
| Direct mode never spends a credit automatically on stale data; a local daily credit limit exists | Section 4. The cost table matches design 0004 and design 0002. |
| Privacy policy and terms are static pages on `deckboxtcg.app`, needed before public release | Section 6, Appendix H and Rollout stage C. |
| Japanese cards show English text where available, printed name always visible | The card text setting's default (section 3). |

**Round 8 decisions (2026-12-29).** The maintainer answered the test machine and Apple signing questions and delegated the others to the coordinator, who decided them. They replace the seven questions this document had open.

| Decision | Decided by | Effect here |
|---|---|---|
| **The gate** is satisfied by the macOS Keychain store working in a signed, notarised build and checked by hand. The Windows and Linux stores are enabled one by one after a manual check on each system, and are not a gate | Coordinator, delegated | Section 5, Rollout stages B and C |
| **Test machines** for Windows and Linux are available | Maintainer | The checks on those systems can be planned (section 5, Rollout stage C) |
| **Apple signing.** A Developer ID certificate and notarisation credentials are available. The maintainer needs a guided setup | Maintainer | A step-by-step setup wizard is prepared before the signing work ([Appendix C](#appendix-c-desktop-key-storage), Rollout stage B) |
| **Desktop with no key** opens normally; there is no blocking first-run gate | Coordinator, delegated | Section 4, as already proposed |
| **Device backups** include the app preferences and the user database, and exclude the catalog database and the image cache | Coordinator, delegated | Section 2, "Device backups" |
| **Export and delete** ship before the first public release. Import is left to design 0003 | Coordinator, delegated | Moved from stage D to stage C ([Appendix H](#appendix-h-panes-that-arrive-after-the-switch-over)) |
| **Attribution** credits Scrydex by name as the source of card data and prices, beside the card copyright holders | Coordinator, delegated | Appendices E and H. The wording itself still needs the maintainer's approval before public release |
| **2027-03-01 is a target,** not a hard deadline | Coordinator, delegated | Context and Rollout |

**Review items, by number in the review**

| # | Review item | Resolution |
|---|---|---|
| 1 | The minimum subset is a desktop release gate, and hides the foundation work | The maintainer kept secure storage in the gate. The rest of the point is taken: the paid-plan notice and cost table stay with the pane because they are text, the foundation the switch-over needs is named piece by piece, and what happens if it is late is stated (Rollout). |
| 2 | Overlap with #431's `ScrydexCredentialStore` | One name and one owner: `ScrydexCredentialStore` in `:data:network:api`. `ScrydexConnection` is gone. The operating-system piece is a separate small `SecretStore` (section 5). #431's text needs the matching edit. |
| 3 | Overlap with draft 0006's `GameSettings` | Settled by the maintainer: owned here. |
| 4 | Key handling between the text field and the wire | Specified: a credentials type whose `toString()` is redacted, a per-request read, sanitised logging, no raw exception text, a first read off the main thread, and a test (section 5). |
| 5 | macOS claims | Corrected: the `SecItem` API, what signing it needs, behaviour under `./gradlew run`, and Campfire's JNA experience ([Appendix C](#appendix-c-desktop-key-storage)). |

Responses to the "should consider" items are in [Appendix G](#appendix-g-responses-to-should-consider-items).

## Context

**What exists.**

- `:ui:settings` is a mock: a hard-coded placeholder account, ten rows whose click handlers are empty, hard-coded English text and the version "0.1". Its presenter only handles Back.
- `:common:settings` is real and in use. `DeckBoxSettings` holds nine preferences over multiplatform-settings: theme, dynamic colour, two sort orders, two card grid styles, the expansion card style, the deck card layout and the image export layout. Browse, expansions, decks (`impl` and `ui`), booster packs and the root theme read them. The settings screen changes none of them.
- Every preference is bound in `AppScope`, and each `observeX()` call returns a new cold `Flow`.

**Why it has to change.**

- The roadmap says Settings is rebuilt on Campfire's settings pattern, and that the rebuild needs a design because it is user-facing UI.
- Design 0001 makes English the default card language and says Japanese "is switched on per game in settings". No such setting exists.
- Design 0002 makes desktop a direct-mode client that uses a Scrydex key the user enters, stored "in the operating system's credential store where one exists", with a settings screen that "says plainly that desktop needs the user's own paid Scrydex plan and shows the cost of each kind of action".
- The switch-over (#440) needs both. Its target is to merge before 2027-03-01; that is not a hard deadline.

**What Campfire does** (file map in [Appendix D](#appendix-d-campfire-reference-and-departures)).

- **Data.** One small interface per concern in `features/settings/api`; each setting is a `var` plus an `observeX(): StateFlow`. Implementations extend an `AppSettings` base class whose property helpers return the same shared `StateFlow` on every call.
- **Scope.** App-wide settings use the app's `ObservableSettings`. Per-account settings use the same store through `UserPrefixedSettings`, which prefixes every key with `user:<id>:` and is provided in `UserScope`.
- **Screen.** One `SettingsScreen(page)`, one presenter, and one state carrying an info class per pane. Panes are composables, not screens. Wide windows show the list and the selected pane side by side. Licences are a separate `AttributionScreen`.
- **Campfire has no secure storage on desktop.** Its JVM target writes tokens to plain `java.util.prefs`. Desktop key storage is new design, not parity work. Campfire does ship JNA in a signed, notarised desktop app, which is the relevant precedent ([Appendix C](#appendix-c-desktop-key-storage)).

## Goals and non-goals

**Goals**

1. A settings data layer that matches Campfire's, with app-wide and per-user settings separated before any user exists.
2. The settings the first release needs, each with a type, a default and a named reader, including the game and language settings design 0006 reads.
3. Desktop key entry, validation, storage and spend control that meet design 0002's requirements and the maintainer's decisions.
4. A screen structure that works on a phone, a tablet and desktop, with a place for an account section that shows nothing until design 0003.
5. No hard-coded text, and a screen that is usable with a screen reader and a keyboard.

**Non-goals**

- Accounts, sign-in, tiers, subscriptions, ad preferences and consent: design 0003.
- A setting for the condition used for valuation. Design 0001 values at near mint and design 0004 keeps that; nothing is reserved here.
- Where the game switcher sits and how My games looks: design 0006. This document stores the values.
- Importing user data, and syncing settings between devices.
- Crash-reporting and analytics toggles. Firebase is in the mobile apps solely for App Check.
- A what's-new screen, in-app update checks and a developer pane, all of which Campfire has.
- Translating the interface. It ships in English. **Card language is a different thing from interface language** and is the only language setting here.

## Proposal

### Summary

1. **Copy Campfire's settings data layer as it is**: interfaces in `:features:settings:api`, `AppSettings` property helpers in `:impl`, fakes in `:test`.
2. **Two stores from the start**: app-wide settings in `AppScope`, per-user settings in `UserScope` under keys prefixed with the session id.
3. **One `GameSettings` interface** holds everything about games and card languages, for this screen and for design 0006's screens.
4. **One `SettingsScreen` with pages and one presenter**, as in Campfire: a list on phones, list and detail panes at expanded width.
5. **The desktop key lives behind one interface, `ScrydexCredentialStore`,** stored through a small project-owned `SecretStore` per operating system, with a this-run-only fallback. A store is switched on for an operating system only after it has been checked by hand on that system.
6. **Desktop spends the user's credits only on request or for data it does not have,** under a local daily limit.

### Wireframes

Low fidelity: structure and wording, not visual design.

![Settings on a phone: the root list with a reserved account slot, and the Games and languages pane](assets/0005/settings-phone.svg)

![Settings on desktop: the Scrydex connection pane with a saved key](assets/0005/settings-desktop-scrydex.svg)

![Scrydex key states, and the three catalog states on desktop](assets/0005/scrydex-states.svg)

### 1. Modules

| Module | Contents |
|---|---|
| `:features:settings:api` | Settings interfaces and their value types, `SettingsScreen`. Depends on `:core` only. |
| `:features:settings:impl` | `AppSettings`, the `*SettingsImpl` classes, `UserPrefixedSettings`, the per-platform `ObservableSettings` providers. |
| `:features:settings:ui` | `SettingsPresenter`, `SettingsUi`, `SettingsUiState`, pane composables, shared row composables, strings. |
| `:features:settings:test` | Fakes for every interface in `api`. |
| `:ui:attribution` | The open-source licence list, as in Campfire. Card attribution is a section of the About pane, not this screen (Appendix H). |
| `:infra:secrets:{api,impl,test}` | `SecretStore` and its per-OS implementations. JVM only. |
| `:data:network:api` (design 0002's module) | Gains `ScrydexCredentialStore`, `ScrydexCredentials` and `DirectModeUsage`. Implemented in `:data:network:direct`. This is an amendment to design 0002, listed below. |

`:common:settings` and `:ui:settings` are deleted. New modules are added to `app/common/build.gradle.kts`, except `:infra:secrets:impl`, which only the desktop app links.

### 2. The data layer

**Shape.** Each concern is an interface in `api`. Each setting is a `var` and an `observeX(): StateFlow<T>`. Implementations extend `AppSettings`, copied from Campfire with its `SettingsProperty.observe()` contract: the same flow instance on every call, shared eagerly in the scope the settings object lives in. That matters because presenters call `observeX()` during composition, where a fresh flow per call restarts collection on recomposition.

**Scoping.**

| Store | DI scope | Keys | Holds |
|---|---|---|---|
| App-wide | `AppScope` | as written, for example `pref_theme` | Theme mode, dynamic colour, the direct-mode daily limit and today's count, the hint and last check of a key in the system's store, and the [leftover mark](#key-records) *(amendment 3, A4)* |
| Per-user | `UserScope` | `user:<sessionId>:<key>` | Game and language settings, display options, sort orders |
| Secrets | `AppScope` | one item in the OS credential store | The desktop Scrydex team id and key |

- **Rule for choosing.** A setting is per-user if it describes how one person's decks, collection or catalog are shown or scoped. It is app-wide if it must be readable before a session exists (theme) or belongs to the device or the machine's Scrydex key.
- **Why prefix now, with one anonymous session.** Phase 1 adds `UserScope` with a single anonymous session (#407), and design 0001 names the user database `user-<sessionId>.db`. Using the same id for settings keys keeps a session's data and settings together.
- **What prefixing costs, honestly.** When accounts arrive, design 0003 still has to decide whether the anonymous session's settings are adopted, copied or left: adopt-or-copy is a migration either way. Campfire leaves signed-out keys unprefixed and seeds an account's keys on first open. Prefixing is chosen here because DeckBox always has a session id; it does not remove that decision.
- **The session id** is stored by #474 (PR #568) in the app-wide store. This document's code never clears the app-wide store.
- **Device backups** (Android and iOS; decided in round 8).
  - *Included:* the app preferences, meaning the one settings store that holds both the app-wide and the per-user keys, and the user database.
  - *Excluded:* the catalog database and the image cache. Both are downloaded again when needed.
  - *The session id is backed up with the preferences* and is never excluded on its own. The user database's file name and the per-user keys both contain it, so a restored app that finds the id opens the restored `user-<sessionId>.db` with its settings. A new id is created only when none is stored, so a restore never replaces it.
  - *Two devices restored from one backup share an id.* That is harmless in the first release: the id only names local storage and is not sent to the backend. Design 0003 must not assume it is unique to a device.
  - The platform rules that do this are settled in implementation. A backup and restore is checked by hand on each platform before public release: decks, collection and per-user settings are present, and the catalog loads again.
- **Reset** *(amendment 2, A1)*. "Delete my data" (design 0007, section 8) resets both stores. The per-user store removes every key under `user:<sessionId>:`, including keys this build does not know. App-wide settings remove their own keys by name, so the session id stays. Observers then receive the defaults.
- **Key length.** Desktop's `java.util.prefs` rejects keys over 80 characters. The prefix with a UUID is 42, so per-user keys stay at 38 or fewer, enforced by a test as in Campfire.

**No migration code and no clean-up step.** The app is a fresh re-release and `modern` is unreleased. `pref_theme` and `pref_dynamic_colors` keep their keys and values. The other seven existing preferences move under the per-user prefix with the same types and defaults; their old unprefixed values are simply never read again. The first draft's version-marker clean-up is dropped: it could have deleted the session id, and nothing released needs it.

`PokemonGridStyle` is renamed `CardGridStyle`, keeping its storage values.

### 3. Game and language settings

One interface serves this screen and design 0006's screens.

```kotlin
// :features:settings:api, bound in UserScope
interface GameSettings {
  // Phase 3
  fun enabledLanguages(game: Game): Set<String>                 // always contains "en"
  fun observeEnabledLanguages(game: Game): StateFlow<Set<String>>
  fun setLanguageEnabled(game: Game, language: String, enabled: Boolean)

  fun searchLanguage(game: Game): String                        // last scope used on Browse and Expansions
  fun observeSearchLanguage(game: Game): StateFlow<String>
  fun setSearchLanguage(game: Game, language: String)

  var cardTextMode: CardTextMode                                // English (default) | Printed
  fun observeCardTextMode(): StateFlow<CardTextMode>

  var japaneseTipDone: Boolean                                  // amendment 1, A1
  fun observeJapaneseTipDone(): StateFlow<Boolean>

  // Phase 4, with the second game (design 0006)
  var myGames: Set<Game>
  fun observeMyGames(): StateFlow<Set<Game>>
  var currentGame: Game
  fun observeCurrentGame(): StateFlow<Game>
}
```

| Setting | Type and default | Decision |
|---|---|---|
| Card languages per game | `Set<String>`, default `{en}` | English cannot be switched off and is drawn as a plain row. The pane lists the languages `GameCapabilities.languages` offers for each game, so Pokémon shows a "Japanese cards" switch and other games show none until their languages are verified. |
| Search language per game | `String`, default `en` | Not shown in settings. It remembers the language scope switch on Browse and Expansions, which share it. It resets to `en` when that language is switched off, or when `/v1/config` stops listing it. |
| Text on Japanese cards | English where available (default), or as printed | Shown once a second language is on. The printed name is always visible; this chooses attack, ability and rules text. Card detail has the same switch and writes the same setting (design 0006). |
| Japanese tip done *(amendment 1, A1)* | `Boolean`, default `false` | Not shown in settings. Becomes `true` when the user dismisses the tip, and when `setLanguageEnabled` switches Japanese on for any game. Nothing sets it back, so switching Japanese off does not bring the tip back. |
| My games, current game | `{Pokémon}`, Pokémon | Stored from Phase 4. Edited on design 0006's My games screen and switcher, which Settings links to. Nothing is shown while one game ships. |
| Currency | No setting | Prices are shown in the currency Scrydex gives them in and never converted. The pane says so beside the Japanese switch. |

**Turning Japanese off deletes nothing.** Decks and collections may mix languages (design 0001), so Japanese cards already in them stay and still display, validate and price. What follows the *setting*: the language scope switch on Browse, Expansions and the deck builder's card picker, and the Japanese expansion list. What follows the *data*: the language badge, the Printed/English switch on a Japanese card, and the link from a Japanese card to its expansion, which still opens. Design 0006 specifies those surfaces.

**What reads the language setting.** Presenters on Browse and Expansions read `observeEnabledLanguages(game)` to decide whether to offer the scope switch, and pass the chosen language to the repository, which puts it in the route (design 0002) and in the cached request's key (design 0001). Nothing below the presenters reads settings.

The other interfaces (`ThemeSettings`, `DisplaySettings`) carry today's preferences unchanged and are in [Appendix B](#appendix-b-interface-and-state-sketches); the full catalogue is [Appendix A](#appendix-a-settings-catalogue).

### 4. Desktop: what direct mode costs, and the limit

Shown only in direct mode. Release mobile builds never show it; iOS never links the Scrydex client (design 0002).

**The rule (maintainer decision).** In direct mode the app sends a request on its own only for data it does not have. Anything already downloaded is shown as it is, however old, with its date and a refresh action that states the cost. This covers stored expansions, search results, the expansion list, single cards and prices alike.

**The daily limit.** The direct-mode client counts the credits it spends each day and stops at a limit the user sets. A request is allowed by its cost in design 0002's table, and counted by the cost that Scrydex states in its answer, also when it fails *(amendment 5, A2)*.

```kotlin
// :data:network:api, implemented in :data:network:direct
interface DirectModeUsage {
  var dailyCreditLimit: Int?                       // default 150; null means no limit
  fun observe(): StateFlow<DirectUsage>            // spentToday, limit
  fun reset()                                      // amendment 2, A2: limit back to the default; keeps today's count
}
```

- The default is 150 a day, which is roughly Scrydex's smallest plan spread over a month. The user can change it or remove it.
- Builds that do not link `:data:network:direct` bind a `NoDirectModeUsage` object that does nothing, declared beside the interface *(amendment 2, A2)*.
- The count is kept locally, per calendar day in the device's time zone. It is an estimate of Scrydex's own figure, and the pane says so.
- When the limit is reached, a call fails with a specific error. Catalog screens show "Today's credit limit is reached" with a link to this pane if Settings lists it *(amendment 4, A1)*, and refresh buttons are disabled. Everything already downloaded stays usable. So a refresh of a list keeps its old pages until each is replaced, or its button states the cost of all of them *(amendment 4, A15)*. Built in [#638](https://github.com/r0adkll/DeckBox/pull/638).
- Checking a key is free, so it is not counted and still works at the limit *(amendment 5, A1)*.
- A call that needs more credits than are left fails as at the limit, with the same notice, although the count is still below it. An example is the expansion list with 2 credits left *(amendment 5, A2)*.
- **Failures** *(amendment 5, A8 and A9)*. Retry names its cost. A failed request that was charged is not sent again by opening its screen: the screen shows the failure and Retry. Saving a key clears these failures *(design 0002, amendment 8, A3)*. Which failures are remembered and for how long, and what counts while a request is running, is in design 0002, "Direct mode".

**What the pane says.** Design 0002 requires two things in plain words.

- **A notice at the top:** the desktop app needs the user's own paid Scrydex plan, DeckBox does not include or sell one, every request is billed to the user's Scrydex account, **Scrydex keeps charging past the plan's credits unless the user sets a cap in their Scrydex dashboard**, and they should set one. It links to Scrydex's pricing page and states no price.
- **A table of what each kind of action costs** ([Appendix E](#appendix-e-wording)), labelled as an estimate. Design 0004's refresh buttons use the same figures from the same constants.

**With no key.** The app opens normally: decks, collections and favorites work from the user database (design 0001, section 5.2). Catalog screens show one state, "Connect Scrydex to browse cards", with a button that opens `SettingsScreen(Page.Scrydex)` if Settings lists that page *(amendment 4, A1)*. There is no blocking first-run gate (decided in round 8).

**Android debug builds** in direct mode take a developer key from Gradle properties (design 0002) and show no key entry. The limit still applies.

### 5. Desktop: the key

**One interface, one owner.**

```kotlin
// :data:network:api, bound in AppScope
interface ScrydexCredentialStore {
  val acceptsKeys: Boolean                                     // amendment 4, A4: Settings lists the page only if true
  fun observe(): StateFlow<ScrydexKeyState>                    // NoKey | Saved(keyHint, check, storage) | Unreadable(storage, canRetry)
  suspend fun credentials(): ScrydexCredentials?               // read by DirectCatalogApi for each request; null for NoKey and Unreadable
  suspend fun save(credentials: ScrydexCredentials): ScrydexKeyState   // stores, then checks
  suspend fun check(): ScrydexKeyState                         // re-checks the stored key
  suspend fun retryRead(): ScrydexKeyState                     // amendment 3: reads an unreadable key once more; asks Scrydex nothing
  suspend fun remove()                                         // throws ScrydexKeyNotDeletedException (amendment 3)
}

class ScrydexCredentials(val teamId: String, val apiKey: String) {
  override fun toString() = "ScrydexCredentials(redacted)"     // not a data class, on purpose
}
```

This is the `ScrydexCredentialStore` that issue #431 already names. Its implementations live in `:data:network:direct`: the desktop one over `SecretStore`, and the debug one that reads developer Gradle properties. Builds that do not link `:data:network:direct` bind a `NoScrydexCredentials` object declared beside the interface, in each app graph, so no module depends on an `impl` module to get it.

**Handling the key.** The key is entered in a password field, travels in a type whose text form is redacted, and is write-only once saved: the pane then shows only "Key ending in 4f2a", and not even that for a key of fewer than 12 characters *(amendment 6, A1)*. `DirectCatalogApi` reads it per request, off the main thread and never before the first frame; logging sanitises its headers; errors are a closed set of reasons with no raw text. A test asserts the key appears in no event, state or log line. The rules are listed in [Appendix C](#appendix-c-desktop-key-storage).

**Checking a key.** One request to Scrydex's usage endpoint. A success shows the credits used and remaining. It is free *(amendment 5, A1)*. Checks happen on save and on request, never in the background. A failed check never discards the key.

*(Amendment 5, A4 to A6.)* A wrong key, a wrong team id and a request with neither are all answered with a `401`, so the result "not accepted" cannot say which one is wrong. That the first two have the same body was inferred from its length, and #496 confirms it with one free request. The credits shown are `total_credits_consumed` of `allocated_credits`. The results are valid, not accepted, credit cap reached and could not reach Scrydex, as planned; the credit cap's answer has not been seen.

**Storage.** `SecretStore` is a three-function interface (`get`, `put`, `remove`) in `:infra:secrets:api`. The team id and key are stored together as one item.

| OS | Store | How |
|---|---|---|
| macOS | The login Keychain, one generic-password item | The Security framework's `SecItem` functions through JNA |
| Windows | A file under `%LOCALAPPDATA%\DeckBox`, encrypted with DPAPI for the current Windows user | `Crypt32Util` in JNA's platform library |
| Linux | The Secret Service, where one is running | `secret-tool`, with the secret passed on standard input |
| Any, when the store is missing, refuses to save, or is not yet enabled for that OS | Memory, for this run only | The pane says the key will be asked for again next time |

- **What this protects against:** the key sitting in a preferences file that is backed up, synced or readable by another user of the machine. **What it does not:** software running as the same user. The pane therefore says "stored in the macOS Keychain", not "secure".
- **Never unprotected.** There is no option to save the key in plain preferences (maintainer decision).
- **Enabled per operating system, after a manual check.** Each implementation is switched on by a build setting only once the checks in Appendix C have been run on that system and recorded on the implementation PR. Until then that system uses the this-run-only store. macOS is specified in full; Windows and Linux are specified so they can be verified on the maintainer's test machines.
- **What satisfies the switch-over gate** (decided in round 8): the macOS Keychain store works in a signed, notarised build and has been checked by hand. The Windows and Linux stores are not part of the gate.

<a id="stored-key-unreadable"></a>**A stored key that cannot be read** *(amendment 3)*. The state is `Unreadable(storage, canRetry)`, where `storage` is the system store that failed, never `ThisRunOnly`.

- **When.** The system's store is enabled, a hint is saved, and reading the key fails: macOS refuses access or returns an error, the Windows file cannot be decrypted, `secret-tool` is missing, fails or times out, or the stored value cannot be parsed. It is known only after the first read; until then the pane shows `Saved` from the hint. `canRetry` is false for a value that cannot be decrypted or parsed, and true otherwise.
- **When not.** If the system's store answers that it holds no key, the state is `NoKey` and the hint and last check are removed. If no hint is saved, the state is `NoKey` and the store is not read.
- **How long.** Until the user tries again, saves or removes a key, or restarts the app. Nothing else reads the store again, so macOS does not prompt for each request. Nothing stored is deleted.
- **Requests.** `credentials()` returns null; it never throws because a store failed. Nothing is sent, no credit is counted, and the call fails exactly as it does with no key. `check()` also sends nothing and returns the same state.
- **The pane** shows the text in [Appendix E](#appendix-e-wording), *Try again* if `canRetry`, *Replace key* and *Remove key*. It shows no usage figures and no hint.
- **Try again** calls `retryRead()`, which reads the store once and sends nothing to Scrydex, so it costs no credit. The result is `Saved` with the last check that was saved, `NoKey`, or `Unreadable` again.
- **Save** works as from any state: it writes to the system's store, then checks. If the write fails, the key is kept for this run only.
- **Remove** deletes the item without reading it, and the state is `NoKey` even if the system refuses. In that case `remove()` throws `ScrydexKeyNotDeletedException(storage)`, the pane says that the key is no longer used but is still stored, and "Delete my data" lists it (design 0007, section 8). So a missing `secret-tool` cannot trap the user in this state.
- **Everywhere else** it counts as no key. Where this document or design 0004 says "no key", this state is included: `RefreshOffer.NoKey`, stored prices shown without a refresh button, and "Connect Scrydex" where nothing is stored.

What is recorded about a key, and in what order, is in [Appendix C](#key-records).

**Packaging and signing** (maintainer decision: Compose Multiplatform's own packaging, not Conveyor). A Keychain item belongs to the program that created it, so the macOS store needs a build signed with a stable Developer ID identity and notarised; the Compose Gradle plugin can do both, and the project has neither configured today. The certificate and credentials are available, and a setup wizard is prepared for the maintainer before that work ([Appendix C](#appendix-c-desktop-key-storage)). Unsigned and `./gradlew run` builds never use the Keychain. JNA under the hardened runtime is expected to work and is *unverified*.

Key-handling rules, signing, mechanics per system, failure handling and the manual checks are in [Appendix C](#appendix-c-desktop-key-storage).

### 6. Panes that arrive later

None of these is needed for the switch-over. **Appearance**, **About** (links, open-source licences) and **Help and diagnostics** (read-only app and data-source facts) can land any time after the shell. **Data and storage** (clear downloaded card data, clear the image cache, export and delete user data), card attribution, backend status and the privacy policy and terms links (static pages on `deckboxtcg.app`, by maintainer decision) arrive before public release. They are specified in [Appendix H](#appendix-h-panes-that-arrive-after-the-switch-over).

### 7. The account slot

Nothing about accounts, tiers, subscriptions or ads is shown, stored or stubbed until design 0003 is accepted. The mock's placeholder account is deleted, not replaced.

- **The root list is data.** The presenter gives the UI an ordered `List<SettingsPane>`. An account pane is a new first element: an additive change with nothing to move.
- **The first position is reserved.** In two-pane layouts the first pane in the list is selected by default, so an account pane becomes the default when it exists, as in Campfire.
- **The Scrydex connection pane stays separate from the account pane.** How desktop's own key fits with tiers is design 0003's question.

### 8. Screen structure and navigation

```kotlin
// :features:settings:api
@Parcelize
data class SettingsScreen(val page: Page = Page.Root) : BaseScreen(name = "Settings.$page") {
  enum class Page { Root, Games, Appearance, Scrydex, Data, About, Diagnostics }
}
```

`SettingsPresenter`, `SettingsUi` and `SettingsUiState` follow the naming convention, with `@CircuitInject(SettingsScreen::class, UserScope::class)` on both.

| Width | Layout | Navigation |
|---|---|---|
| Compact and medium | Root list. Tapping a pane pushes `SettingsScreen(page)`, which shows that pane alone with a back button. | Circuit back stack, so system back and predictive back work |
| Expanded (840 dp and wider) | Root list on the left, selected pane on the right. Selecting a pane changes local state, not the back stack. | Back leaves settings |

- **Resizing.** When an expanded window is narrowed to compact, the pane selected in local state is dropped and the root list shows, unless the screen was opened with a page, in which case that pane shows alone.
- **A link to a page,** such as "Open settings" on the Connect Scrydex state, works in every layout: `page` selects the pane.
- **Panes** are built by the presenter from the build's capabilities, so a hidden pane is absent, not disabled.
- **State is loaded per pane.** Cheap values (the settings themselves) are always in the state. Anything that costs I/O, such as storage sizes or the key's usage figures, is collected only while its pane is the one shown.
- On desktop the screen is also opened from the application menu (Preferences, with the platform's shortcut).

**The three catalog states** on desktop (figure 3, panels D to F) are one shared composable in `:common:compose`, used by Browse, Expansions and expansion detail: no key, daily limit reached, and the refresh offer above stored data. Design 0004's price card and value summary carry their own refresh buttons, and use the no-key state where no prices are stored.

**When a block ends** *(amendment 4, A11)*, in backend mode the screen tries again by itself. In direct mode it does so only after the user has saved a key or raised the limit, never when the day's count starts again, and it never repeats a refresh. Built in [#637](https://github.com/r0adkll/DeckBox/pull/637). Saving a key also clears the remembered failures *(design 0002, amendment 8, A3)*, but a load that failed and was charged is still not repeated by itself (PR #663).

**Platform differences** (dynamic colour on Android only, the Scrydex pane on desktop only, how links open) are passed to the presenter as a small `SettingsCapabilities` value; the table is in [Appendix I](#appendix-i-platform-differences-strings-and-tests).

### 9. Accessibility

- **One focus stop per row.** A switch row is a single `toggleable` node with the switch role. Campfire's `SwitchSetting` makes the row and the switch separately clickable; this is a deliberate small departure.
- **A setting that cannot change is a plain row,** not a disabled switch ("English cards: always on").
- Section headers are marked as headings. A row's title and description are announced together.
- The key field is a password field with a labelled show and hide control. A key that was not accepted is exposed as the field's error, and a change of key status is announced. A stored key is never put back into the field. That a masked field exposes no key text through semantics is checked against the Compose version in use before the UI test relies on it.
- Status is never colour alone: each state has an icon and words.
- Touch targets are at least 48 dp, and rows grow with large text.
- On desktop every control is reachable by Tab in reading order (list, then pane), Enter and Space activate, and Escape goes back.
- Destructive dialogs open with focus on Cancel.

### Amendments required to accepted designs

Made in the separate amendment PR (#471), accepted by the maintainer on 2026-12-29.

| Design | Amendment |
|---|---|
| 0002 "Client side" | `:data:network:api` gains `ScrydexCredentialStore`, `ScrydexCredentials` and `DirectModeUsage`; `:data:network:direct` implements them; a new `:infra:secrets` holds the per-OS `SecretStore`. |
| 0002 "Direct mode" | Nothing stored is refetched automatically; a local daily credit limit applies; the key is read per request and its headers are sanitised in logs; with no usable credential store the key is kept for the run only. The sentence about the settings screen points here. |
| 0002 freshness table | In direct mode the windows decide when a refresh is offered, not when one is sent. |

## Alternatives considered

**A. One screen and presenter per pane.** The most literal use of the `XScreen`/`XPresenter` convention. Not chosen: Campfire uses one screen with pages, and list-and-detail would need a second mechanism to host a child screen.

**B. Keep every setting app-wide until accounts exist.** Less code now. Not chosen: released installs would then need their display and language settings moved when accounts arrive, on top of the adopt-or-copy decision.

**C. Store per-user settings in the user database.** They would travel with a later sync. Not chosen: settings must be readable synchronously at start, Campfire does not do this, and a grid density would need a schema migration.

**D. A third-party keyring library for desktop.** `java-keyring` covers all three systems, but its repository was last pushed in September 2023; Microsoft's `credential-secure-storage-for-java` is archived. `swiesend/secret-service` is a maintained pure-Java Secret Service client and would remove the `secret-tool` binary on Linux, at the cost of a D-Bus dependency chain for one platform. Not chosen for the first version: the project-owned code is one modest class per system (the macOS one is the largest, a few hundred lines of bindings), and a paid key should not rest on an unmaintained dependency. The Linux library is the first thing to revisit if `secret-tool` proves unreliable.

**E. The desktop key in plain preferences, as Campfire's desktop keeps tokens.** Simplest. Not chosen: design 0002 says the OS credential store, this key is billed per request, and the maintainer has ruled out unprotected storage.

**F. The `security` command-line tool on macOS** instead of JNA. No bindings to write. Not chosen: an item written by that tool is readable by that tool without a prompt, and so by any process that can run it.

**G. A blocking first-run screen on desktop that demands a key.** Not chosen: user data works without a key, and a user whose Scrydex plan has lapsed should still reach their decks.

**H. One language per game instead of a set.** Not chosen: a single choice would hide English cards from someone who turns Japanese on.

**I. A disabled "Sign in (coming soon)" row.** Not chosen: it advertises something undesigned.

## Open questions

**For the maintainer:** none. Round 8 settled the seven questions this document had; see [Changes in this revision](#changes-in-this-revision).

**Needed from the maintainer before public release,** and not blocking this document: reading and approving the attribution wording in [Appendix E](#appendix-e-wording).

**Settled by testing:** everything in [Appendix J](#appendix-j-to-verify-before-implementation).

## Rollout

Nothing starts before this document is accepted. The switch-over's items, with sizes and dependencies across all three UI designs, are in [`switch-over-scope.md`](switch-over-scope.md). This document's stages:

| Stage | When | Contents | Needs |
|---|---|---|---|
| A1. Foundation the switch-over needs | Phase 1, as early as #407 allows | The four settings modules, `AppSettings`, the per-user store, the settings shell with its pane list, theme and display settings moved from `:common:settings` (which is deleted, with its seven readers updated) | Metro and `UserScope` (#407), Compose resources (#404), the app module split (#410), Circuit conventions (#413) |
| A2. Rest of the foundation | Any time after A1 | Appearance pane, About (links, licences), Help and diagnostics (app and device rows), `:ui:attribution` | A1 |
| **B. Switch-over** | Phase 3, merged before or with #440 | `GameSettings` and the Games and languages pane; `:infra:secrets` with the macOS store checked by hand in a signed, notarised build and enabled; `ScrydexCredentialStore` and `DirectModeUsage`; the Scrydex connection pane with the notice, cost table and limit; the three catalog states; the signing setup wizard, then signing and notarisation for the macOS desktop build | A1; `:games:api` (#433); direct mode (#431) |
| C. Before public release | Phase 3, after #440 | Data and storage pane, with export and delete of user data; device backup rules; backend status and "update required"; card attribution; legal links; Windows and Linux stores enabled as each is checked (this can also happen earlier) | Catalog database (#434); the export format; the maintainer's approval of the attribution wording |
| D. Later | Phases 4 to 6 | My games and current game; import of user data (design 0003); account, subscription and ads sections | Their own designs |

- **If A1 is late,** stage B cannot land: the mock cannot host a pane and there is no per-user store. A1 is therefore on the switch-over's critical path and is listed there as its own item. A2 is not: the switch-over can ship with only the Games and languages pane and, on desktop, the Scrydex connection pane.
- **Issues,** filed after acceptance: A1's data layer; A1's shell; A2; `:infra:secrets` with the macOS check; the Windows and Linux stores; `ScrydexCredentialStore`, `DirectModeUsage` and the pane; the catalog states; Games and languages; the signing setup wizard; stage C.

**Backing out.** Stage A is a revert; the theme keys are unchanged, so a user's theme survives it. Stage B's panes can be removed without touching stored data, and "Remove key" clears the credential-store item. If key storage proves unworkable on a system, that system stays on the this-run-only store, which is already a supported path.

---

## Appendix A: Settings catalogue

Stage is where the setting first appears in the UI or is first read.

| Setting | Interface | Scope | Type | Default | Key | Read by | Stage |
|---|---|---|---|---|---|---|---|
| Theme mode | `ThemeSettings` | App | `ThemeMode` | System | `pref_theme` | Root theme | A1 |
| Dynamic colour | `ThemeSettings` | App | `Boolean` | `false` | `pref_dynamic_colors` | Root theme (Android) | A1 |
| Browse grid density | `DisplaySettings` | User | `CardGridStyle` | Small | `pref_browse_grid_style` | Browse and search | A1 |
| Expansion grid density | `DisplaySettings` | User | `CardGridStyle` | Small | `pref_expansion_grid_style` | Expansion detail | A1 |
| Expansion card style | `DisplaySettings` | User | `ExpansionCardStyle` | Large | `pref_expansion_card_style` | Expansion list | A1 |
| Deck card layout | `DisplaySettings` | User | `DeckCardConfig` | today's default | `pref_deck_card_config` | Deck list | A1 |
| Deck sort order | `DisplaySettings` | User | `SortOption` | Updated | `pref_deck_sort_order` | Deck list (edited there) | A1 |
| Booster pack sort order | `DisplaySettings` | User | `SortOption` | Updated | `pref_booster_pack_sort_order` | Booster pack list (edited there) | A1 |
| Image export layout | `DisplaySettings` | User | `ImageExportConfig` | today's default | `pref_image_export_config` | Deck image export | A1 |
| **Card languages** | `GameSettings` | User | `Set<String>` per game | `{en}` | `pref_langs_<game slug>` | Expansions, Browse | **B** |
| **Search language** | `GameSettings` | User | `String` per game | `en` | `pref_search_lang_<game slug>` | Expansions, Browse | **B** |
| **Text on Japanese cards** | `GameSettings` | User | `CardTextMode` | English | `pref_card_text_mode` | Card detail | **B** |
| **Japanese tip done** *(amendment 1)* | `GameSettings` | User | `Boolean` | `false` | `pref_japanese_tip_done` | Browse | **B** |
| **Scrydex team id and key** | `ScrydexCredentialStore` | App, secret store | two strings | none | item `scrydex` | Direct-mode client | **B** (desktop) |
| **Key hint, last check** | `ScrydexCredentialStore` | App | string, instant, enum | none | `scrydex_key_hint`, `scrydex_checked_at`, `scrydex_check_result`; only for a key in the system's store *(amendment 3, A4)* | Scrydex connection pane | **B** (desktop) |
| **Leftover mark** *(amendment 3, A4)* | `ScrydexCredentialStore` | App | `Boolean` | `false` | `scrydex_leftover` | `ScrydexCredentialStore` only | **B** (desktop) |
| **Daily credit limit, today's count** | `DirectModeUsage` | App | `Int?`, date and `Int` | 150 | `direct_daily_limit`, `direct_spent_day`, `direct_spent_count` | Direct-mode client, the pane | **B** (desktop) |
| My games, current game | `GameSettings` | User | `Set<Game>`, `Game` | Pokémon | `pref_my_games`, `pref_current_game` | Root, design 0006 | D |

Actions and read-only rows, which store nothing:

| Row | Pane | Stage |
|---|---|---|
| App version, build commit, device, data source | Help and diagnostics | A2 |
| Source, report an issue, open-source licences | About | A2 |
| **Paid-plan notice, cost table, key check and credit usage** | Scrydex connection | **B** (desktop) |
| Backend status, update required | Help and diagnostics | C |
| Clear downloaded card data, clear image cache | Data and storage | C |
| Card attribution, privacy policy, terms | About | C |
| Export my data, delete my data | Data and storage | C |
| Account, subscription, ads | reserved slot | D (design 0003) |

Card languages are stored as a comma-joined list of lower-case language codes. The effective set for a game is the stored set, restricted to the languages the game offers, plus `en`.

## Appendix B: Interface and state sketches

Sketches. Names are settled in implementation review. `GameSettings`, `DirectModeUsage` and `ScrydexCredentialStore` are in the main text.

```kotlin
// :features:settings:api. Each interface, GameSettings included, also has fun reset() (amendment 2, A1)
interface ThemeSettings {                      // AppScope
  var themeMode: ThemeMode                     // System | Light | Dark
  fun observeThemeMode(): StateFlow<ThemeMode>
  var useDynamicColors: Boolean
  fun observeUseDynamicColors(): StateFlow<Boolean>
}

interface DisplaySettings {                    // UserScope: a var and an observeX() for each of
  // browseCardGridStyle, expansionCardGridStyle, expansionCardStyle, deckCardConfig,
  // deckSortOrder, boosterPackSortOrder, imageExportConfig
}

// CardTextMode { English, Printed } is declared in :core, so a game's ui module can take it (design 0006)

sealed interface DataSource {
  data class Backend(val host: String) : DataSource
  data object Direct : DataSource
}

data class SettingsCapabilities(
  val dynamicColor: Boolean,
  val dataSource: DataSource,
  val keyEntry: Boolean,                       // true on desktop only
  val shareExport: Boolean,                    // amendment 2, A3: true on Android and iOS
)
```

```kotlin
// :data:network:api
sealed interface ScrydexKeyState {
  data object NoKey : ScrydexKeyState
  data class Saved(val keyHint: String, val check: KeyCheck, val storage: SecretStorageKind) : ScrydexKeyState
  data class Unreadable(val storage: SecretStorageKind, val canRetry: Boolean) : ScrydexKeyState   // amendment 3, A1
}
class ScrydexKeyNotDeletedException(val storage: SecretStorageKind) : Exception("The stored key could not be deleted")   // amendment 3
sealed interface KeyCheck {                    // the cases are confirmed after the spike (#425)
  data object NotChecked : KeyCheck            // saved while offline
  data object Checking : KeyCheck
  data class Valid(val usage: CreditUsage?, val checkedAt: Instant) : KeyCheck
  data object NotAccepted : KeyCheck
  data object CreditCapReached : KeyCheck      // 403 CREDIT_CAP_HIT
  data class Failed(val reason: FailureReason) : KeyCheck   // Network, Server; never raw text (DailyLimit: removed by amendment 5)
}
data class CreditUsage(val used: Int, val total: Int)        // used may exceed total: overage
data class DirectUsage(val spentToday: Int, val limit: Int?)
enum class SecretStorageKind { MacKeychain, WindowsProtectedFile, LinuxSecretService, ThisRunOnly }
```

```kotlin
// :infra:secrets:api. Every function can throw SecretStoreException (amendment 3, A2)
interface SecretStore {
  val kind: SecretStorageKind                  // fixed: what this store is. A store never falls back to another
  suspend fun get(name: String): String?       // null only when there is no such secret
  suspend fun put(name: String, value: String) // replaces the item; on return, this build can read it back
  suspend fun remove(name: String)             // returns normally when there is no such secret
}
class SecretStoreException(val kind: SecretStorageKind, val reason: Reason) : Exception("$kind: $reason") {   // no cause, no raw text
  enum class Reason {
    Unavailable,                               // the store could not be called, so nothing was written
    Failed,                                    // refused, an error or a timeout; a write may have happened
    Damaged,                                   // the value is there and cannot be decrypted
  }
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
  val diagnostics: DiagnosticsInfo,
  val eventSink: (SettingsUiEvent) -> Unit,
) : CircuitUiState

@Immutable data class GamesSettingsInfo(val games: List<GameLanguages>, val cardTextMode: CardTextMode?)   // null hides the row
@Immutable data class GameLanguages(val game: Game, val languages: List<LanguageOption>)
@Immutable data class LanguageOption(val code: String, val enabled: Boolean, val locked: Boolean)

@Immutable data class ScrydexSettingsInfo(
  val key: ScrydexKeyState,
  val usage: DirectUsage,
  val saving: Boolean,
)

sealed interface SettingsUiEvent : CircuitUiEvent {
  data object Back : SettingsUiEvent
  data class PaneClick(val pane: SettingsPane) : SettingsUiEvent
  sealed interface GamesEvent : SettingsUiEvent {
    data class LanguageEnabled(val game: Game, val language: String, val enabled: Boolean) : GamesEvent
    data class CardText(val mode: CardTextMode) : GamesEvent
  }
  sealed interface AppearanceEvent : SettingsUiEvent { /* one per row */ }
  sealed interface ScrydexEvent : SettingsUiEvent {
    class Save(val credentials: ScrydexCredentials) : ScrydexEvent    // not a data class; text form is redacted
    data object CheckAgain : ScrydexEvent
    data object TryAgain : ScrydexEvent                               // amendment 3: retryRead()
    data object RemoveKey : ScrydexEvent
    data class DailyLimit(val credits: Int?) : ScrydexEvent
    data object OpenPricing : ScrydexEvent
  }
  sealed interface AboutEvent : SettingsUiEvent { /* one per link, plus Licences */ }
  sealed interface DiagnosticsEvent : SettingsUiEvent { data object Copy : DiagnosticsEvent }
}
```

## Appendix C: Desktop key storage

All of this is *unverified* until the checks below are run on real machines.

**Handling the key**

- **In the UI** the fields are a team id and a password field with a labelled show and hide control. Their text lives in plain `remember` state, not `rememberSaveable`, so it is never written to saved instance state. It reaches the presenter inside `ScrydexEvent.Save(credentials: ScrydexCredentials)`, whose text form is redacted, so event logging cannot print it.
- **After saving, the key is write-only.** The fields empty. The pane shows "Key ending in 4f2a" with Replace key and Remove key. A key of fewer than 12 characters has no hint: the pane leaves that line out, and the hint is saved as an empty text, which still means that a key is there *(amendment 6, A1)*. Only those last four characters and the time and result of the last check are kept outside the secret store, and only for a key in the system's store; for a key kept for this run they stay in memory *(amendment 3, A4)*. The team id is not shown again either.
- **On the wire.** `DirectCatalogApi` asks `credentials()` for every request and sets `X-Api-Key` and `X-Team-ID` on that request only, so saving and removing take effect without a restart. The client's `Logging` plugin is configured to sanitise both headers.
- **First read.** The secret is read on first use, on the IO dispatcher, and then held in memory for the run. Nothing touches the credential store before the first frame; the pane can draw "Key ending in 4f2a" from the stored hint alone.
- **Errors** are a closed set of reasons. No exception message or response body is carried into UI state or logs.
- **A test** drives the save, check and request paths with a recognisable fake key and asserts that it appears in no event's text form, no log line and no state object's text form.

<a id="key-records"></a>**What is recorded, and in what order** *(amendment 3, A2 to A4)*

Two things in the preferences describe the system's store. **The hint** is saved only after a successful write, so it means "a key is there: read it". **The leftover mark** means "an item may be there: do not read it, but delete it when asked". If a crash leaves both, the hint counts.

- **Save.** (1) Set the mark, remove the hint and last check, and flush the preferences. (2) `put`. (3) Save the hint, then clear the mark. A crash at any point leaves the hint or the mark, so no key is left without a record.
- **If `put` fails,** the credential store keeps the key in memory, reports `ThisRunOnly`, and calls the store's `remove` once. The mark is cleared if that succeeds, or if the store was `Unavailable` and neither a hint nor a mark was there before. Otherwise it stays, and the next start asks for a key instead of using one the user has replaced.
- **Remove.** (1) Forget the key held in memory, set the mark, remove the hint and last check, and flush. (2) Call the store's `remove`. (3) Clear the mark. If step 2 fails the mark stays, so a later Remove, save or "Delete my data" tries again.
- **With neither a hint nor a mark,** `remove()` does not touch the system's store and succeeds. "Delete my data" therefore cannot fail for someone who never stored a key. If the preferences themselves are lost, the app no longer knows about the item; the user can delete it in the system's own tool, and the next save replaces it.
- **A build whose system store is not enabled** ignores the saved hint and mark and never changes them: it starts at `NoKey`, and save and remove touch only its own memory. `./gradlew run` shares the preferences node `app.deckbox` with the release, so otherwise a development run would erase the record of the release's key. For the same reason "Delete my data" in such a build leaves the release's key. A change that switches a store off after it has shipped must say what happens to the keys in it.
- **Who falls back.** Only the credential store, as above. A `SecretStore` reports its own failures and has one fixed `kind`. Where no system store is enabled, the in-memory one is bound.
- **Failures.** A store turns everything it catches except cancellation into `SecretStoreException`, including an `Error` such as `UnsatisfiedLinkError` when JNA does not load (`Unavailable`). The credential store discards the exception of a value that does not parse, since its message may quote the secret: it is never logged or wrapped.
- **Cancellation.** Store calls run one at a time in the app's scope, and callers wait for the result. If the user leaves the screen during a system prompt, the call goes on and its result counts. Cancelling a caller is never a failed read and never causes a second prompt.

**Packaging and signing**

- The desktop app is built with the Compose Gradle plugin's native distributions (`jpackage` underneath). `app/desktop/build.gradle.kts` configures no signing today.
- **A Keychain item is tied to the program that created it.** For a build signed with a stable Developer ID identity, updates of the app keep access without a prompt. An unsigned or ad-hoc-signed build is identified by its code hash, so every new build makes macOS ask again *(unverified on this app)*.
- **So the macOS store needs a signed build.** The Compose plugin can sign and notarise (`nativeDistributions.macOS.signing` and `notarization`), given a Developer ID Application certificate and an Apple developer account. The maintainer has both available (round 8). Setting them up is a maintainer action, item D6 on the switch-over scope list.
- **A setup wizard comes first.** An interactive script, prepared for the maintainer, walks through creating and exporting the certificate, storing the notarisation credentials, the Gradle signing configuration and the CI secrets. It is a deliverable that precedes D6, and it writes no secret into the repository.
- **Under `./gradlew run`** the calling program is the JDK's `java` binary, so an item written there would belong to the JDK and be readable by any Java program. Development runs therefore never use the Keychain: they use the developer Gradle properties if set, and the this-run-only store otherwise. The Keychain store is enabled only by the release distribution's build setting.
- **JNA under the hardened runtime.** JNA loads a native library of its own. Campfire ships JNA in a notarised app and had to stop it being extracted unsigned at run time. Compose's packager signs native libraries inside jars and its default entitlements disable library validation, so it is expected to work *(unverified)*; it is the first thing the macOS check covers.

**macOS**

- **API.** `SecItemAdd`, `SecItemCopyMatching` and `SecItemDelete`. `SecItemUpdate` is not used *(amendment 3; see Writes)*. The older `SecKeychainAddGenericPassword` family is deprecated by Apple and is not used.
- **Item.** Class generic password; service: the app's bundle identifier; account: `scrydex`; data: the team id and key as UTF-8 JSON; a label the user will recognise in Keychain Access ("DeckBox Scrydex key").
- **Bindings.** JNA's platform library has CoreFoundation bindings but none for the Security framework. The three functions and the `kSec…` constants are declared by hand, and queries are built as `CFDictionary` values. This is the bulk of the work: a few hundred lines with careful release of CoreFoundation objects, sized M to L.
- **Dependencies.** Core JNA, which Campfire's catalog already has as `jna-jpms`, plus `jna-platform` as a second artifact, with keep rules in the desktop release build.
- **When it is used.** Only when the release distribution's build setting enables it. Unsigned and development runs use the developer Gradle properties or the this-run-only store.
- **Reads** happen on first use, off the main thread. macOS may show a permission prompt; if the user denies it, or any error status other than "item not found" comes back, the key is [unreadable](#stored-key-unreadable) *(amendment 3, A3)*.
- **Writes** delete the item and then add it, and fail if either step fails *(amendment 3, A3)*. An update might keep the old item's access list: if that list no longer trusts the app, the new key would work in this run and be unreadable at every later start. That macOS behaves this way, and that it allows the delete, comes from general knowledge and has not been tested; manual check 6 covers it.
- **Campfire's experience.** Its Conveyor configuration documents that JNA's `libjnidispatch.jnilib` was skipped by in-jar signing and refused by notarisation until it was extracted and signed at build time. Compose's packager signs native libraries inside jars; whether that covers JNA's is the first check.

**Windows**

- Encrypt the value with DPAPI in current-user scope (`Crypt32Util.cryptProtectData`) and write it to `scrydex.bin` under `%LOCALAPPDATA%\DeckBox` (the local, not the roaming, directory).
- Read and decrypt on first use.
- A decrypt failure (for example a profile moved to another machine) is reported as "the stored key could not be read", which is the [unreadable](#stored-key-unreadable) state *(amendment 3, A1)*. The file is kept; the user replaces or removes the key. Nothing is deleted on a failure.

**Linux**

- `secret-tool store` with attributes naming the app, the secret written to its standard input; `secret-tool lookup` to read; `secret-tool clear` to remove.
- `secret-tool` is a separate package on Debian and Ubuntu (`libsecret-tools`). The `.deb` declares it if the packager allows.
- It needs a running Secret Service: GNOME Keyring, or KWallet on Plasma releases that provide that interface. Inside Flatpak or Snap neither the binary nor bus access is available; those formats are not targeted.
- A missing binary is `Unavailable`. A five-second timeout (for example a locked keyring waiting on a prompt) or an exit with a message on standard error is `Failed`. Standard error may be tested for being empty and is never logged *(amendment 3)*.
- **Exit code 1 with no message is ambiguous** *(amendment 3)*. In libsecret's source, `lookup` and `clear` end that way when there is no such item, but also when it is locked: `lookup` when the user dismisses the unlock prompt, and `clear` without prompting. The store then runs `secret-tool search` with the same attributes and without `--unlock`. If it exits with 0 and prints nothing, there is no such item: `get` returns null and `remove` succeeds. Anything else is `Failed`. The output can contain the secret, so it is only tested for being empty. All of this is to be verified on a real system (Appendix J, item 5).

**All systems**

- The secret never appears in a command line, where other processes could read it.
- No environment-variable or config-file override for the key exists in release builds. Developers use the Gradle properties design 0002 describes.

**Manual check per OS,** recorded on the implementation PR before that OS's store is enabled:

1. Save a key, quit, relaunch, and confirm requests succeed without re-entering it.
2. Install an update of the app (a second signed build) and confirm the key is still read, and whether a prompt appears.
3. Remove the key and confirm the item is gone from the OS store.
4. With a key saved, deny access (macOS) or stop the keyring (Linux), and confirm the unreadable status. Allow access and confirm that *Try again* restores the key. Then save a key while the store still refuses, and confirm the this-run-only path and its message *(amendment 3)*.
5. Confirm the key appears in no log file the app writes.
6. Make the saved key unreadable (macOS: remove DeckBox from the item's access list in Keychain Access), start the app, replace the key, quit, relaunch, and confirm that the new key is read without a prompt *(amendment 3)*.
7. Linux: confirm the exit codes and output of `lookup`, `clear` and `search` with no item, with a locked keyring and with a dismissed prompt *(amendment 3)*.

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
| `jna-jpms` in the catalog, `app/desktop/desktop-proguard-rules.pro`, `conveyor.conf` | Evidence that JNA works in a notarised desktop app, and the native-library trap |

Departures, each with its reason:

| Departure | Reason |
|---|---|
| `SettingsScreen` lives in `:features:settings:api`, not `:common:screens` | DeckBox's convention (`CLAUDE.md`, #413) |
| The anonymous session's settings are prefixed too | DeckBox always has a session id, and the user database is named by it |
| `GameSettings` uses functions keyed by game where a setting is per game | A property cannot take a game |
| Switch rows are one `toggleable` node | One screen-reader stop per setting |
| A `SecretStore` with real desktop storage | Campfire's desktop keeps secrets in plain preferences; design 0002 and the maintainer require the OS credential store |
| Desktop packaging by the Compose plugin, not Conveyor | Maintainer decision |
| Pane state loaded per pane | The single presenter would otherwise do I/O for panes that are not shown |
| No account, connection, playback, sleep, updates or developer panes | Not DeckBox features, or not designed yet |

## Appendix E: Wording

Draft English strings for the parts whose wording is a requirement.

**Scrydex connection, notice**

> **The desktop app needs your own paid Scrydex plan.** DeckBox does not include or sell one. Every request this app sends is billed to your Scrydex account in credits. Scrydex keeps charging past your plan's credits unless you set a cap in your Scrydex dashboard. Set one. Decks, collections and favorites keep working without a key. *See Scrydex plans*

**Scrydex connection, cost table** (from design 0002's direct-mode table; the same figures appear on design 0004's refresh buttons)

| Action | Cost |
|---|---|
| Open an expansion for the first time | 1 credit per 100 cards, prices included |
| Search | 1 credit per page of 100 results |
| Open a card that is not loaded yet | 1 credit |
| Refresh a card's prices, when you ask | 1 credit |
| Refresh an expansion or a deck's prices, when you ask | about 1 credit per 100 cards |
| Load or refresh the expansion list | 1 credit per page |
| Show cards and prices already downloaded | Free. Never refreshed unless you ask |
| Open, edit or validate a deck | Free |
| Check this key | Free *(amendment 5, A3)* |
| A request that fails *(amendment 5, A3)* | Usually 1 credit |

> Estimates. Scrydex decides the actual charge.

Measured on 2027-01-02 *(amendment 5)*. The expansion list is 3 pages for each Pokémon language today, and the table keeps "1 credit per page" because the number grows.

**Daily limit**

> **Daily limit in this app:** {limit} credits a day · {spent} used today · resets at midnight. When the limit is reached this app stops sending requests until tomorrow or until you raise it. This is DeckBox's own count, not Scrydex's.

**Key status**

| State | Text |
|---|---|
| No key | Enter your Scrydex team ID and API key to browse cards and prices. |
| Checking | Checking your key... |
| Valid | Key ending in {hint} works. Checked {time}. Credits used this billing cycle: {used} of {total}. *(Amendment 5, A5.)* |
| Valid, a key without a hint *(amendment 6, A1)* | The same, but the first sentence is: Your key works. |
| Valid, over the plan | The same, then: You are past your plan's credits. Scrydex bills the extra. |
| Not accepted *(amendment 5, A4)* | Scrydex did not accept this key and team ID. Check both and try again. The key you saved is still stored. |
| Credit cap reached | Your Scrydex credit cap has been reached. Scrydex will not answer requests until your billing cycle resets or you raise the cap. |
| Failed | Could not reach Scrydex. Your key is saved and has not been checked. |
| This run only *(amendment 3, A5)* | DeckBox cannot keep your key in this computer's credential store. Your key is kept until you quit and will be asked for again. |
| Stored key unreadable, trying again cannot help | The stored key could not be read on this computer. Replace it or remove it. |
| Stored key unreadable, trying again may help *(amendment 3, A5)* | DeckBox could not read your key from {store}. Try again and allow access if your computer asks. You can also replace or remove the key. *Try again* |
| Key removed, item not deleted *(amendment 3, A5)* | DeckBox no longer uses your key, but could not delete it from {store}. You can delete it there yourself. |

{store} is "the macOS Keychain", "your keyring", or on Windows "the file {path}" *(amendment 3)*. Figure 3 still shows the earlier this-run-only text in panel B, and the delay of 20 to 30 minutes that amendment 5, A5 removes.

**Catalog states (desktop)**

| State | Text |
|---|---|
| No key | **Connect Scrydex to browse cards.** The desktop app uses your own Scrydex key. Your decks and collection work without one. *Open settings* |
| Daily limit reached | **Today's credit limit is reached.** Cards already downloaded are still shown. Raise the limit in Settings, or wait until tomorrow. *Open settings* |
| Stored data past its window | Downloaded {date}. *Refresh · {n} credits* |
| A refresh of it is running *(amendment 4, A10)* | Downloaded {date}. Refreshing… |
| A refresh of it failed *(amendment 4, A16; built in [#638](https://github.com/r0adkll/DeckBox/pull/638))* | Could not refresh. Try again later. For stored cards, *Refresh* is not offered after a failure that cannot succeed (design 0006, amendment 7, A3). |
| No catalog in this build *(amendment 4, A3)* | **The card catalog is not available in this build.** Your decks and collection work without it. |

*Open settings*, and the sentence about Settings, are left out where Settings does not list the Scrydex page *(amendment 4, A1)*.

**Retry, in direct mode** *(amendment 5, A8)*. In backend mode, and where nothing is sent, such as for the user's own decks, it stays "Retry".

| What failed | Text |
|---|---|
| A page of an expansion or a search, the first or a later one | Retry · 1 credit |
| The expansion list, or an expansion that needs it | Retry · about {n} credits; without a stored list, Retry · at least 1 credit |
| Prices, a deck's value, an import | As before |

{n} is the cost of the whole list, 3 for each Pokémon language today. It can be less, because pages that arrived are kept.

**Requests that are not sent** *(amendment 5, A9)*. Free, and without Retry. They take the place of the results.

| When | Text |
|---|---|
| The text has a character that cannot be searched for | DeckBox cannot search for the characters " * \ here. Leave them out. |
| Scrydex rejected this search (`400`), or direct mode cannot ask it | DeckBox cannot make this search. Change the text or the filters. |

**The same states in place of a price card or a deck's value** *(amendment 4, A14; built in [#639](https://github.com/r0adkll/DeckBox/pull/639))*

| State | Text |
|---|---|
| No key | **Connect Scrydex to see prices.** The desktop app uses your own Scrydex key. Your decks and collection work without one. *Open settings* |
| Daily limit reached | **Today's credit limit is reached.** Prices already downloaded are still shown. Raise the limit in Settings, or wait until tomorrow. *Open settings* |
| No catalog in this build | **Prices are not available in this build.** Your decks and collection work without it. |

**Japanese cards tip, on Browse** *(amendment 1, A2)*

> **DeckBox has Japanese cards too.** Switch them on in Settings to browse Japanese expansions and search Japanese cards. *Open settings* · *Dismiss*

*Open settings* opens `SettingsScreen(Page.Games)` and does not dismiss the tip.

**Clear downloaded card data, confirmation**

> Clear downloaded card data? Your decks, collection and favorites are not affected. Prices will be unavailable until they are downloaded again.

In direct mode, added: *Downloading again uses your Scrydex credits.*

**Card attribution, Pokémon**

**DRAFT WORDING, NOT APPROVED.** This is a statement made in the maintainer's name. The maintainer must read and approve it before public release. That it credits Scrydex by name is decided; the words are not.

> Pokémon and Pokémon character names are trademarks of Nintendo, Creatures Inc. and GAME FREAK inc. Card images and text are © their respective owners. DeckBox is not produced, endorsed, supported by or affiliated with Nintendo, Creatures Inc., GAME FREAK inc. or The Pokémon Company.
>
> Card data and prices from Scrydex.

Each later game adds its own notice with the game.

## Appendix F: Test list

**`:features:settings:impl`**

- Every helper in `AppSettings`: default when absent, round trip, `observe()` emits the current value then each change, `observe()` returns the same instance.
- `UserPrefixedSettings`: two sessions do not see each other's keys; clearing one leaves the other and the app-wide keys, including the session id.
- Every per-user key, with the longest game slug and a UUID session id, is 80 characters or fewer (JVM test).
- `GameSettings`: `en` is always in the set; disabling `en` is ignored; unknown stored codes are dropped at read; disabling the current search language resets it to `en`; languages are independent per game; card text mode round trip; `japaneseTipDone` becomes `true` when Japanese is switched on and stays so when it is switched off.

**`:infra:secrets`**

- Contract test (fake and in-memory store): absent returns null, put then get, overwrite, remove, remove when absent.
- Windows protected file: a corrupt file reads as "unreadable" and is not deleted (JVM test with the encryption step faked).
- Linux (process runner faked) *(amendment 3)*: a missing binary is `Unavailable`; a timeout and a message on standard error are `Failed`; exit code 1 with no message is "absent" only if the search finds nothing, for `get` and for `remove`.
- macOS (native calls faked) *(amendment 3)*: `put` deletes, then adds, and fails if either does. An `UnsatisfiedLinkError` is `Unavailable`.

**`:data:network:direct`**

- Save stores, then checks; each response maps to its `KeyCheck`. A failed check keeps the stored key. Remove clears the store, the hint and the last-check values.
- *(Amendment 3.)* With a hint saved and a read that throws or does not parse: `Unreadable`, `credentials()` is null, neither a catalog call nor `check()` sends a request, and the store is read once. `retryRead()` reads once more, sends no request and counts no credit.
- *(Amendment 3.)* A system store's null removes the hint; with the in-memory store the saved hint and mark are ignored and unchanged, also after a save and a remove. Without a hint the system's store is not read.
- *(Amendment 3.)* Stopping after each step of save and of remove leaves a hint or a mark while the item exists. A failed `put` gives `ThisRunOnly`. A failed removal gives `NoKey`, throws, and is tried again by the next `remove()`. With neither hint nor mark, `remove()` does not call the store.
- *(Amendment 3.)* A caller cancelled during a read does not cause a second read, and the state follows the first one's result.
- The key hint is the last four characters, and empty for a key of fewer than 12 *(amendment 6, A1)*. Nothing else is written outside the secret store but the last check and the leftover mark.
- `DirectCatalogApi` reads credentials per request: a request after `remove()` carries no key; a request after `save()` carries the new one.
- **The key never leaks:** with a recognisable fake key, no event's text form, no state object's text form and no captured log line contains it, across save, check, a catalog request and a failed request.
- `DirectModeUsage`: allows by design 0002's table and counts by the answer's `x-credits-cost`, also for a failed request; a `401` and a key check count nothing, and a request without an answer counts by the table *(amendment 5)*; refuses at the limit; resets on a new day; `null` removes the limit.

**`:features:settings:ui`, presenter**

- Initial state reflects the fakes.
- Pane list for mobile with backend, desktop with direct mode, and Android debug with direct mode (Burst).
- Each event reaches its fake. Blank team id or key: no call to `save`, field error set.
- `PaneClick` navigates to `SettingsScreen(page)`; `Back` pops.
- Diagnostics text contains version and data source and never the key, its hint or the team id.
- Only the shown pane's expensive state is collected.

**`:features:settings:ui`, UI (JVM)**

- A saved key shows only its hint, and the key fields are empty.
- The Scrydex connection pane shows the notice, the limit and all cost rows.
- A switch row is one node with the switch role and toggles on click and on Space. "English cards" is not a switch.
- Two-pane layout shows the pane for `screen.page`; single-pane root shows the list.

## Appendix G: Responses to "should consider" items

| Item | Response |
|---|---|
| Overage and a local guard | Changed. The notice names overage and the dashboard cap; a local daily limit exists (section 4). The usage row has a text for "past the plan". |
| Validation unknowns | Changed. The check results are fixed after the spike; the unknowns are on the verify list. |
| Linux details | Changed. Package name, Secret Service availability, Flatpak and Snap, the timeout; the pure-Java client is under Alternatives. |
| Windows details | Changed. No deletion on failure; the directory is named. |
| Version-marker clean-up | Dropped. |
| Prefixing | Changed. The cost is stated; the session id's home is named; backups are specified in section 2. |
| DI of the no-key binding | Changed. A declared object bound per app graph. |
| One presenter loads everything | Changed. State is loaded per pane; resizing is specified. |
| Clear catalog does not shrink the file | Changed. The file is deleted and recreated. |
| Language off | Changed. Surfaces are named here and specified in design 0006. |
| Disabled switch for English | Changed. A plain row. |
| Reserved items | Changed. `PriceSettings` and `defaultGame` are gone; data operations belong to the data modules. |
| Wireframes | Changed. The saved-key state shows only the hint; no-key, this-run-only, not-accepted and the catalog states are drawn. |

## Appendix H: Panes that arrive after the switch-over

**Data and storage**

Arrives before public release (stage C).

| Action | Effect | Confirmation |
|---|---|---|
| Clear downloaded card data | Deletes and recreates the catalog database file, the way design 0001 already replaces it on a version change, so the space is really freed. Decks, collections and favorites are untouched, because the user database holds card snapshots. The catalog module closes its driver before it deletes the file and opens a new one after; Windows refuses to delete an open file *(amendment 2, A4)*. | Yes. **In direct mode the dialog adds that downloading again spends the user's Scrydex credits.** |
| Clear image cache | Empties the image loader's disk cache. | No |
| Export my data, delete my data | Export writes a one-way file; delete removes everything the user has stored. Both ship before the first public release (stage C). The export format, saving and sharing the file, what delete removes and all wording are specified in [design 0007](0007-export-file-format.md) *(amendment 2, A4)*. Import is left to design 0003. | Delete is two steps; the default button is Cancel. |

The operations belong to the modules that own the data: the catalog database module exposes the clear, the image loader its own. The settings feature calls them and owns no database code. Export and delete span several modules, so it calls them through `:features:userdata:api` (design 0007, section 10) *(amendment 2, A4)*.

**About, and Help and diagnostics**

**About.**

- Links: source on GitHub, report an issue. Privacy policy and terms are static pages on `deckboxtcg.app` (maintainer decision) and are linked from here before public release. URLs come from an `ApplicationUrls` value in `:core`, as in Campfire.
- Open-source licences: opens `AttributionScreen`, generated by AboutLibraries.
- Card attribution: one notice per game in the build, taken from that game's identity in design 0006, plus a credit to Scrydex by name as the source of card data and prices (decided in round 8). Scrydex's docs recommend attribution to copyright holders and ask for none to Scrydex; the credit is given anyway. The wording in Appendix E is a draft that the maintainer must read and approve before public release.

**Help and diagnostics** is read-only: the data source (the DeckBox backend and its host, or "Scrydex, with your key"), the app version, version code and build commit, the OS, and the catalog's content version. Backend reachability and "update required" arrive in stage C. "Copy diagnostics" copies those rows as text and never includes the Scrydex key, its hint or the team id.

## Appendix I: Platform differences, strings and tests

| | Android | iOS | Desktop |
|---|---|---|---|
| Preferences store | Default `SharedPreferences` | `NSUserDefaults` | `java.util.prefs` |
| Dynamic colour | Shown (always available at minSdk 31) | Hidden | Hidden |
| Interface language | English only; no per-app language entry until a second translation exists | English only | English only |
| Scrydex connection | Hidden (debug direct mode uses a Gradle property) | Never present | Shown once the build can keep a key (#496), hidden until then *(amendment 4, A4)* |
| Links | Custom tab | In-app Safari view | Default browser |
| Export my data *(amendment 2, A3)* | Save or share | Save or share | Save |
| Entry point | In-app | In-app | In-app and the application menu |

What a platform supports is passed to the presenter as a small `SettingsCapabilities` value bound per platform, not decided with `expect`/`actual` inside composables.

**Shared composables.** Internal to `:features:settings:ui` and modelled on Campfire's: `SettingPaneLayout`, `SettingPaneListItem`, `Header`, `SettingListItem`, `SwitchSetting`, `ActionSetting`, `DropdownSetting`, `ThemeModeSetting`, and two new ones: `SecretFieldSetting` and `InfoNotice`.

**Strings and tests.** All text comes from Compose resources in the settings `ui` module, following Campfire's file naming. No string contains a price for Scrydex's plans.

Tests use Campfire's toolkit (kotlin-test, assertk, Turbine, Burst, circuit-test) with hand-written fakes: one per interface in `:features:settings:test`, `FakeSecretStore` in `:infra:secrets:test`, `FakeScrydexCredentialStore` and `FakeDirectModeUsage` in `:data:network:test`. The three OS credential stores are checked by hand per OS, because CI runners have no usable keyring. The test list is in [Appendix F](#appendix-f-test-list).

## Appendix J: To verify before implementation

1. That JNA loads and can call the Security framework from a packaged, signed and notarised Compose Desktop app, and survives the release build's shrinking rules.
2. *(Amendment 3.)* Whether macOS lets the app delete and add again an item whose access list no longer trusts it. That a Keychain item written by the signed app is read back without a prompt after an app update, and what an unsigned build does.
3. Which CoreFoundation bindings JNA's platform library provides, and which have to be declared by hand.
4. That `Crypt32Util` is in the JNA platform artifact the build resolves.
5. Which Linux desktops ship `secret-tool`, what `lookup`, `clear` and `search` return with no such item, no keyring running, a locked one or a dismissed prompt, and whether the Compose packager can declare a package dependency for the `.deb`.
6. Whether the usage endpoint costs a credit, its field names (the docs show two spellings), and how Scrydex answers a wrong key, a wrong team id, and a valid key whose plan lacks a game. *(Amendment 5, A7.)* Answered on 2027-01-02: free; the names are in section 5; `401` for both. Still open: a plan that lacks a game, because Starter can read all six.
7. The shape of `/v1/config`'s language list.
8. The expanded-width breakpoint against whatever window-size API Phase 1 settles on after #402.
