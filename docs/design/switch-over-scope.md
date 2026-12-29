# Switch-over scope: UI and settings

**Draft (2026-12-29).** Arrives with design 0006 (PR #466) and is approved with it.

This is the one list of user-interface and settings work that must exist when the Phase 3 switch-over (#440) merges. It draws on designs 0004 (pricing UI), 0005 (settings) and 0006 (multi-game UX), and on the accepted designs 0001 and 0002. Each of those documents points here and does not keep a list of its own.

- **The date.** The target is to merge #440 before **2027-03-01**, when pokemontcg.io stops serving. That is about nine weeks from this draft.
  - **It is a target, not a hard deadline.** The app is unreleased, so the only consequence of missing it is that development builds on `modern` show no card data until the switch-over lands.
  - **Scope is not cut and review is not skipped to meet it.** The cut order below is kept as the plan if the maintainer later decides to protect the date.
- **What #440 must achieve:** desktop works with a key the user supplies; Android and iOS work against the self-hosted test backend; Pokémon in English and Japanese; no other game, no game switcher, no price history.
- **This list covers UI and settings only.** The data layer, backend and Phase 1 work are tracked in #422, #423 and #417 and appear here only as dependencies.
- **Nothing here has been built or prototyped,** and none of the three designs is approved yet. Sizes are estimates made from reading the code.

**Sizes.** S: up to two days. M: up to a week. L: one to three weeks. Each includes tests and review.

## Changes in this revision

Decisions of 2026-12-29 (round 8). They replace the four questions this document had for the maintainer, who answered the second and third and delegated the others to the coordinator.

| Decision | Decided by | Effect here |
|---|---|---|
| The secure-storage gate is satisfied by the macOS Keychain store working in a signed, notarised build and checked by hand. The Windows and Linux stores are enabled one by one after a manual check on each system; until then that system keeps the key for the current run only. They are not a gate | Coordinator, delegated | D2, D3 |
| Windows and Linux test machines are available | Maintainer | D3 is no longer blocked on hardware |
| An Apple Developer ID certificate and notarisation credentials are available, and the maintainer needs a guided setup | Maintainer | D6 is reworded; the setup wizard is a new item, D7, that precedes it |
| On the two decision dates (2027-02-01 and 2027-02-08) the coordinator reports status and asks the maintainer. The fallbacks do not apply automatically | Coordinator, delegated | N2 and D2 under "Items added against advice" |
| 2027-03-01 is a target, not a hard deadline | Coordinator, delegated | "The date", "If the maintainer decides to protect the date", "Top risks" |
| Export and delete of user data ship before the first public release | Coordinator, delegated | "Not required at the switch-over" |

## Required at the switch-over

"Ahead" means the item can merge before #440 as unused code. "In #440" means it changes screens that only compile against the new model.

### Foundation

| # | Item | Design | Module | Depends on | Size | Merges |
|---|---|---|---|---|---|---|
| F1 | Settings data layer: `AppSettings`, the per-user store, theme and display settings moved, `:common:settings` deleted | 0005 | `:features:settings:{api,impl,test}` | #407, #410 | M | Ahead |
| F2 | Settings shell: `SettingsScreen` with pages, the pane list, one- and two-pane layout; the mock deleted | 0005 | `:features:settings:ui` | F1, #404, #413 | M | Ahead |
| F3 | `:games:api` presentation data and structured `ValidationIssue`; Pokémon's sections, counters, groups, related queries, pickers and filter presentation | 0006 | `:games:api`, `:games:pokemon:impl` | #433, #426, the amendment PR (#471) | M | Ahead |
| F4 | `GameUi` contract and Pokémon's implementation: symbols, attributes block, labels | 0006 | `:games:public-ui`, `:games:pokemon:ui` | F3, #404 | M | Ahead |

### Navigation and catalog screens

| # | Item | Design | Module | Depends on | Size | Merges |
|---|---|---|---|---|---|---|
| N1 | Screen keys carry `Game`, `CardKey`, `ExpansionKey`; the root factory replaces the three hand-built first stacks | 0006 | screens, app modules | #432 | M | In #440 |
| N2 | **Generic filter sheet** from the search schema | 0006 | `:ui:filter` | #426, F3, F4 | **L** | Ahead, swapped in at #440 |
| N3 | Card picker by id, `DeckTip`, the locked picker chip | 0006 | `:ui:browse`, builders | F3, N1 | S | In #440 |
| N4 | `FavoritesScreen(game)`; the pager's sealed source | 0006 | `:features:cards` | N1 | S | In #440 |
| N5 | Builder widgets redrawn from sections; card tile, grid and list renamed | 0006 | `:common:compose` | F3, F4 | M | In #440 |
| N6 | Deck check: shared messages, the "could not be checked" group, deck tags from the computed check | 0006 | decks `ui`, `:common:compose` | F3, #438 | M | In #440 |
| N7 | Deck text and image export rewritten against sections | 0006 | decks `impl` | F3 | S | In #440 |

### Languages

| # | Item | Design | Module | Depends on | Size | Merges |
|---|---|---|---|---|---|---|
| G1 | `GameSettings` (languages, search language, card text) and the Games and languages pane | 0005 | settings | F1, F2, #433 | S | Ahead |
| G2 | Language scope switch on Browse, Expansions and the picker; Japanese expansion list | 0006 | browse, expansions | G1, N1, #437 | M | In #440 |
| G3 | Printed and English names, the per-field text switch, language badge, language tagging of Japanese text | 0006 | cards `ui`, `:common:compose`, F4 | G1, #432 | M | In #440 |
| G4 | "Japanese cards exist" tip | 0006 | browse | G1 | S | In #440 |

### Prices

| # | Item | Design | Module | Depends on | Size | Merges |
|---|---|---|---|---|---|---|
| P1 | Pricing rules: `Money`, minor-unit conversion, cheapest price, `Valuation` | 0004 | `:core` | #432 | S | Ahead |
| P2 | `formatMoney` on three platforms; `PriceCard` and `ValueSummary` with every state | 0004 | `:ui:pricing` | P1, #404 | M | Ahead |
| P3 | `observeValue` and `refreshPrices` on the deck and booster pack repositories | 0004 | decks and booster packs `impl` | #437; part of #438 | M | Ahead |
| P4 | Wire card detail, both builders and the collection card; delete the marketplace cards, buy buttons and `CurrencyFormatter` | 0004 | cards, decks, booster packs, collection `ui` | P1 to P3, N1 | M | In #440 |

### Desktop direct mode

| # | Item | Design | Module | Depends on | Size | Merges |
|---|---|---|---|---|---|---|
| D1 | `ScrydexCredentialStore`, per-request credentials, sanitised logging, the no-leak test; the this-run-only store | 0005 | `:data:network:{api,direct}` | #431 | M | Ahead |
| D2 | **macOS Keychain `SecretStore`**, checked by hand in a signed, notarised build. This is the secure-storage gate | 0005 | `:infra:secrets` | D1, D6 | **L** | Ahead |
| D3 | Windows and Linux `SecretStore`s, each enabled once checked by hand on that system (test machines are available). Not a gate | 0005 | `:infra:secrets` | D1 | M | Ahead, or after the switch-over |
| D4 | `DirectModeUsage`: the daily credit limit and "nothing stored is refetched automatically" in the direct-mode client | 0005, 0004 | `:data:network:direct`, repositories | #431, #437 | M | Ahead |
| D5 | Scrydex connection pane (key entry, check, notice, cost table, limit) and the three catalog states (no key, limit reached, refresh offer) | 0005 | settings `ui`, `:common:compose` | F2, D1, D4 | M | Ahead; states wired in #440 |
| D6 | **Maintainer action,** with the step-by-step setup wizard (D7) prepared for them: the Developer ID certificate and notarisation credentials, which are available, set up for the desktop distribution | 0005 | `desktopApp` | D7 | S | Ahead |
| D7 | **Signing setup wizard,** a deliverable that precedes D6: an interactive script that walks the maintainer through creating and exporting the certificate, storing the notarisation credentials, the Gradle signing configuration and the CI secrets | 0005 | a script in the repository | none | S | Ahead |

**Total:** 26 items. Three are L or carry L risk (N2, D2, and #440's own screen rewrite, which N1, N5, N6, G2, G3 and P4 are part of). About half can merge ahead of #440, which is what makes the target reachable: #440 itself should be left with wiring, not new design.

## Not required at the switch-over

| Not required | Where it is |
|---|---|
| My games, the game switcher, first run, glyphs and accents, board frames, capability flags | 0006, Phase 4 |
| Prices on tiles and rows, sort by price, collection value, graded prices, trends, the refine sheet, two-pane card detail | 0004 "Deferred", Phase 5 pricing design |
| Removing Pokémon character art and the Poké Ball loaders; the neutral card back; card attribution | 0006 section 5; before the first public release |
| Appearance, About, and Help and diagnostics panes | 0005 stage A2; any time |
| Data and storage pane; backend status; privacy policy and terms links (static pages on `deckboxtcg.app`) | 0005 stage C; before the first public release |
| Export and delete of user data | 0005 stage C; before the first public release |
| Windows and Linux credential stores **enabled** (they use this-run-only until checked) | 0005; not a gate, see D3 |
| Accounts, tiers, ads | Design 0003 |
| Deep links | Not designed |

## Items added against advice

Two items are in the list because the maintainer chose them over a reviewer's recommendation to defer. Both decisions stand; this section states what they cost.

### N2. The generic filter sheet

- **What was advised:** keep today's five Pokémon filter specs, re-point them at the new query, and build the schema-driven sheet in Phase 4.
- **What it costs now:** a rewrite of `:ui:filter` (six control kinds, new state, a clause builder, tests against the query fixtures). It is the largest single UI item, and it is designed from one game's schema.
- **Risks to the target date:**
  - It depends on the search schema's final shape (#426) and on Pokémon's filter presentation (#433). If either slips, it slips.
  - Whether Scrydex accepts every clause the sheet can produce is *unverified* until the spike (#425).
  - Browse is unusable without filters, so a late or broken sheet blocks #440 outright.
- **What limits the risk:** it can be built, tested and reviewed as an unused module before #440, and swapped in at one point.
- **Decision date: 2027-02-01,** four weeks before the target. The sheet should be merged, unused, by then. On that date the coordinator reports status and asks the maintainer what to do. The fallback does not apply automatically.
- **Fallback the maintainer can choose:** re-point today's five specs at `CardQuery` (S to M), ship the generic sheet in Phase 4. Nothing else in this list depends on which sheet ships.

### D2. Secure storage of the desktop key

- **What was advised:** ship the switch-over with a simpler store and add operating-system storage before public release.
- **What it costs now:** hand-written bindings to the macOS Security framework through JNA, a signed and notarised desktop build (which the project does not have today), and a manual check on real hardware.
- **Risks to the target date:**
  - **Signing is a prerequisite the project has not set up.** The maintainer has the certificate and credentials available; the setup itself (D6) waits for the wizard (D7). Until a signed build exists, the Keychain store cannot be checked at all.
  - JNA under the hardened runtime in a Compose-packaged app is *unverified*. Campfire hit a notarisation failure on JNA's native library with a different packager.
  - No continuous-integration runner can exercise a keyring, so every check is manual.
- **What limits the risk:** the this-run-only store is part of D1 and always works. The design enables each system's store by a build setting only after its manual check, so an unchecked store never ships.
- **What satisfies the gate:** the macOS Keychain store working in a signed, notarised build and checked by hand. Windows and Linux stay on this-run-only until each is checked, and do not hold up #440. Test machines for both are available, so those checks can be planned.
- **Decision date: 2027-02-08.** A signed build should read its own Keychain item back by then. On that date the coordinator reports status and asks the maintainer what to do. The fallback does not apply automatically.
- **Fallback the maintainer can choose:** switch over with every desktop system on this-run-only, where the user re-enters the key on each launch. That keeps the rule that the key is never saved unprotected, but it relaxes the gate. The alternative is to let the target slip until macOS is checked.

## If the maintainer decides to protect the date

By default nothing here is cut: if the work is late, the target moves. This is the plan if the maintainer later decides that the date matters more than an item. Cut in this order, and only on that decision. Each cut is independent of the others.

| Order | Cut | Saves | Effect |
|---|---|---|---|
| 1 | G4, the Japanese tip | S | Users find Japanese in Settings only |
| 2 | D3, Windows and Linux stores | M | Those systems ask for the key on each launch |
| 3 | N2, the generic filter sheet → re-pointed specs | L minus S to M | No visible change for Pokémon; Phase 4 starts with the sheet |
| 4 | F4's extraction: Pokémon's composables stay in place and read `CardAttributes.Pokemon` directly | About half of F4 and N5 | Extraction becomes the first task of Phase 4. F3's structured validation stays, because N6 needs it |
| 5 | D2, the macOS store → this-run-only | L | Needs the maintainer's decision |
| 6 | D5's credit usage display (the check stays) | S | The pane shows the local count only |

**Not cuttable,** even to protect the date, without breaking #440's own acceptance. If one of these is late, the target moves: N1, N3, N5 in some form, N6, G1 to G3 (Japanese is in the first release by decision), P1 to P4 (the old price types are deleted), F1 and F2 (there is nowhere to switch Japanese on or enter a key without them), D1, D4 and D5's key entry.

## Top risks to the target date

Missing the target costs development builds their card data until #440 lands, and nothing else.

1. **Nothing is approved yet.** Three designs and an amendment PR await the maintainer, and no implementation may start before approval. Review takes the time it needs; if it runs long, the target moves.
2. **Phase 1 prerequisites are not done.** F1 and F2 need Metro and `UserScope` (#407), Compose resources (#404) and the app split (#410). They gate the settings pane that both Japanese and the desktop key depend on.
3. **The filter sheet (N2),** for the reasons above.
4. **Desktop signing and the Keychain (D2, D6),** for the reasons above.
5. **No live Scrydex key.** The spike (#425) is the first contact with the real API. Variant order, flagged price rows, translation coverage, the usage endpoint and how a wrong key is answered are all *unverified* and can change strings, states and one enum, though not structure.
6. **#440 is one large change.** It rewrites every screen that touches a card. The mitigation is the "Ahead" column: everything that can be merged unused should be, so #440 is left with wiring.

## Questions for the maintainer

None open. Round 8 settled the four that were here; see [Changes in this revision](#changes-in-this-revision). The coordinator will ask again on the two decision dates, 2027-02-01 and 2027-02-08.
