# Design 0001: Multi-game card model and schema

- **Status:** Accepted (2026-12-29). Revision 3, aligned with design 0002 revision 3.
- **Tracking issue:** #388
- **Related:** 0002 Scrydex access and backend (PR #390)

## Amendment 1 (2026-12-29): for the UI designs

**Accepted by the maintainer on 2026-12-29** (PR #471). Proposed in a separate PR after this design was accepted, as `docs/design/README.md` requires. It follows from the revisions of designs 0004 (pricing UI), 0005 (settings) and 0006 (multi-game UX) and from the maintainer's round 6 and round 7 decisions. **No database schema and no wire type changes.**

**Amendments**

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 3, "When a translation is missing", items 3 and 4 | A card with no `nameEn` is marked `canonicalIncomplete` and reported "could not be checked". The duplicate rule no longer falls back to the native name. | The fallback let four English and four Japanese copies of one card validate. Maintainer decision: such cards are reported, not passed. |
| A2 | Section 6, "Deck and collection value" | Deck and booster pack value use each card's cheapest near-mint raw market price across its variants. `headline_price` is unchanged. | Maintainer decision: totals keep today's meaning (design 0004). |
| A3 | Section 7, "Game modules add presentation only" | `FilterPresentation` carries a label key, group, order and control hint. Icons resolve in the game's `ui` module. The filter sheet is rebuilt from the search schema at the switch-over. | `:games:api` has no Compose; maintainer decision on the filter sheet (design 0006). |
| A4 | Section 9 | `Validation` carries structured issues. `GameDefinition` gains presentation data (deck sections, counters, expansion groups, related-card queries, pickers). `DeckBoard` has an id, a kind, limits and a picker id. | Shared UI words shared messages; features need no per-game branches (design 0006). |
| A5 | Section 10, and "one module per game" wherever it appears | A game is a module group, `:games:<game>:impl` and `:games:<game>:ui`. `:games:public-ui` holds the Compose contract. `:games:api` depends on `:core` and `:backend:contract`. | Maintainer decision, round 6, recorded in the roadmap under "Game modules". |

**Errata** (corrections of text that contradicted the rest of the document; no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Section 9, `GameDefinition` code block | A stray closing brace is removed. |
| E2 | "Changes in the previous revision", items 1 and 5 | They still described a stored validation summary on decks and filter values observed while ingesting. Revision 3 removed both; the rows now say so. |
| E3 | Appendix D, "Price row volume" | It said list requests carry prices only on expansion pages. Design 0002 says every list route carries raw prices. |
| E4 | Appendix D, "Query model gaps" | It cited items in section 7 that moved to design 0002 with the query model. |

## Amendment 2 (2026-12-29): gaps found in implementation

**Accepted by the maintainer on 2026-12-29** (PR #510). The first implementation task (#432, PR #508) built the domain types and found places where this design is silent, contradicts itself, or cannot be implemented as sketched. This amendment answers them. The text and sketches below are corrected in place and marked "amendment 2". **No database column changes.** The wire types gain the shapes that design 0002's amendment 2 lists.

Scrydex facts were re-read from its public docs on 2026-12-29. There is still no live key, so shapes that depend on real responses are chosen to be safe either way and are added to the verification list.

**Amendments** (new decisions)

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 4, section 6 | `CardVariant` holds `rawPrices` and `gradedPrices` separately, each null until fetched, instead of one `prices` list. | One list cannot tell "never fetched" from "fetched, and none" for each kind, which section 6 stores and design 0004 shows. |
| A2 | Section 3, Appendix A | `PokemonTranslation` has a shape: lists that line up by position with the printed ones, with a null where a text has no translation. A list that cannot be lined up is dropped. | The type was named and never defined. Wrong English under a Japanese attack is worse than none. |
| A3 | Section 3, Appendix A | Rarity, "evolves from" and attack costs are canonical too, with their printed values in `native`. An unknown rarity or "evolves from" does not mark the card incomplete. | Filters and evolution grouping read them, and section 3's table omitted them. No deck rule reads those two. |
| A4 | Section 3, Appendix A | An unknown value inside a canonical list is a null element at its position. | "Left null" had no meaning for a `List<String>`. Dropping the entry would lose its position and the count of a cost. |
| A5 | Section 8 | `ExpansionSummary` has a nullable `code`. When it or `nameEn` is missing it is filled from the stored expansion. | Section 8 said a card's expansion has no code; design 0002 gives it one. Scrydex's documented card has none, and deck text export needs it offline. |
| A6 | Section 8, Appendix B | `expansions.attributes` is stored as received. The domain `Expansion` has no property for it until a game reads one. | Pokémon has no extras, so any type now would be a guess. |
| A7 | Section 5.3 | A `BoosterPack` domain type. No `Favorite` type. | Neither was mentioned. |
| A8 | Section 2.1 | `Card.game`, `Card.language` and the same two on `Expansion` are read from the key, not stored beside it. | They cannot then disagree with the key. |

**Errata** (the design already says this somewhere; a sketch or sentence omitted or contradicted it)

| # | Where | Correction |
|---|---|---|
| E1 | Section 4, `CardVariant` | Section 6 says "each variant carries `pricesFetchedAt`"; the sketch lacked it. |
| E2 | Appendix A, `PokemonNativeText` | Its comment listed supertype, subtypes and types. Section 3's table also puts weakness and resistance types and retreat cost there. |
| E3 | Section 9, `Legality` | It had no definition. Design 0002 sends `Map<String, String>` and section 2.1 says "enumerations become open", so it wraps the upstream string. |
| E4 | Section 2.1, `Card` | `sortOrder` was missing. The wire type and both databases have it. |
| E5 | Sections 2.1 and 5.2 | `Card` is `@Serializable`: section 2.3 says the stored format is the serialisable domain class, and section 5.2 stores the card as JSON. How prices are left out is now stated. |
| E6 | Section 2.3, rule 2 | The heading says new properties need defaults; the text also allowed "nullable". A nullable property without a default is required when decoding, unless a setting is changed. The rule now says "must have a default". |
| E7 | Section 6, `PriceTrends` | It had no definition. `CONTEXT.md` lists its windows and Scrydex documents its fields. |
| E8 | Section 10 | `Validation` moves from the `:core` row to `:games:api`. It carries `ValidationIssue`, which amendment 1 placed there, and `:core` cannot depend on that. |

## Amendment 3 (2026-12-29): unreadable cards and the next price refresh

**Accepted by the maintainer on 2026-12-29** (PR #513). Amendment 2 (PR #510) left three gaps open, and implementing it (PR #512) found three smaller ones. The text and sketches below are corrected in place and marked "amendment 3". **One database column is added,** in the catalog, which is not built yet. The user database does not change.

**Amendments** (new decisions)

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Sections 2.1, 2.3, 5.2 and 9 | `CardAttributes.Unreadable` marks a card whose game-specific part this build cannot read. An undecodable snapshot becomes such a card, built from its plain columns. The stored row stays as it is until a readable copy replaces it. | Section 5.2 promised that such a card still renders, but `Card` could not represent it. A follow-up implementation task adds the type to `:core`, before #435 and #436. |
| A2 | Section 6, Appendix B | `card_variants` gains `prices_refresh_not_before`, written with the raw prices. Design 0002 moves the wire field from the expansion to the variant. | The app must honour the time across restarts, and it had no column. |

**Errata** (no change of design)

| # | Where | Correction |
|---|---|---|
| E1 | Appendix A, `canonicalIncomplete` | The wire type had it twice. `CardDto`'s is the only one on the wire (design 0002, amendment 3, E1). The domain keeps it on `CardAttributes.Pokemon`, where the app's mapper copies it. |
| E2 | Section 2.3, rule 2 | "A property added" means added after the first release that stores cards. The sketches here are the first version, so `Card.sortOrder` needs no default. |
| E3 | Appendix A, `PokemonNativeText` | It promised aligned lists while each list defaults to empty. The mapper guarantees the alignment, and a reader ignores a list that does not line up. |
| E4 | Section 4, `CardVariant` | `gradedPrices` is never set while `rawPrices` is null. Section 6 already says every response with prices includes raw rows. The merged `CardVariant` (PR #512) still allows the combination; a later implementation task adds the check. |

## Amendment 4 (2026-12-30): sort direction and range bounds

**Accepted by the maintainer on 2026-12-30** (PR #525). It follows from design 0002's amendment 4, which answers gaps found while building the contract module (#426, PR #519). No database column changes.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 7 | A `CardQuery` has a sort direction, and the search schema holds the bounds of range fields. | Design 0002 amendment 4, A1 and A3. |
| A2 | Section 8, "Result pages" | The canonical form of a search holds the resolved sort direction. | Without it, two directions of one sort would share a stored page. |

## Amendment 5 (2026-12-30): deleting the user's data

**Accepted by the maintainer on 2026-12-30** (PR #533, round 13). Design 0007 specifies "Delete my data", which this design did not foresee. **One table is added to the user database,** which is not built yet (#435), so no migration is needed. The text below is corrected in place and marked "amendment 5".

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 5, "Wipe" | The user database is emptied when the user asks to delete their data, and at no other time. | The table said "never". |
| A2 | Section 5.4, Appendix B | A `pending_erase` table. | It marks a delete whose rows are gone and whose later steps are not finished. It has to be in the same transaction as the rows. |
| A3 | Section 5.4 | One writer for the user database, `secure_delete` on every connection, and a truncating checkpoint at app start. | A write must not land during a delete, and deleted text must not stay in the files. |
| A4 | Sections 5.2 and 5.5 | The start-up purge and the snapshot clean-up run after a pending erase is handled. | Both run at app start. |
| A5 | Section 5.5 | Design 0003 must define account-wide delete before sync ships. | With sync, hard deletes wait for acknowledgement, and other devices hold copies. |

## Amendment 6 (2027-01-01): the old database file

**Accepted by the maintainer on 2027-01-01** (PR #628). It goes with amendment 4 of designs 0004, 0005 and 0006, which list what the switch-over built.

**Erratum** (a departure of the code from accepted text, accepted as built)

| # | Where | Correction |
|---|---|---|
| E1 | Rollout, step 4 | It said that the old `deckbox.db` file is deleted on first launch, and so does #440. PR #626 does not delete it. Nothing opens the file, and it stays on the device until the user removes it, or on a phone until the app is removed. The reason in that PR: there is no continuity to protect, and the app should not delete files from a user's disk. The sentence is replaced. |

<a id="amendment-7"></a>
## Amendment 7 (2027-01-01): what the live API returns

**Accepted by the maintainer on 2027-01-02** (PR #648). The first measurement with a live key (#425), made on 2027-01-02 UTC. The findings and their evidence are in `docs/research/scrydex-live-verification.md`, merged with PR #646. It goes with amendment 7 of design 0002, amendment 5 of designs 0004 and 0005, and amendment 6 of design 0006.

"In the sample" below means 2,338 of about 48,600 Pokémon cards, 739 of them with every field, and about 100 cards of each other game (One Piece: 211). "None" means none in the sample.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 3, "Currency"; section 6 | A variant's raw rows are keyed by condition **and currency**. A card counts in the currency of its own market (Q1). | All 300 priced Japanese variants in the sample have a near-mint row in JPY, and 248 have another in USD. Their other conditions are in USD only. English cards have USD only. |
| A2 | Section 3, "Search scope" | English names and filter values match Japanese cards in direct mode too. | Measured for name, type, subtype, rarity and evolves from. |
| A3 | Section 8; section 3, "Expansions" | The mapper fills `code` and `nameEn` of a card's expansion from the card. A code is never used as a key. | Scrydex sends both. Codes are not unique: in English 45 of 229 expansions have none and 9 codes are shared; in Japanese 57 of 239 and 14. |
| A4 | Section 9, "Basic" | A Pokémon with the subtype `Basic` **or `Baby`** counts as a Basic. | All 20 English babies have `Baby` alone, so a deck whose only Basics are babies would fail. |
| A5 | Section 9; section 3, "When a translation is missing" | **Missing subtypes.** The mapper gives `Basic` to an Energy without subtypes that is named "Basic …" or 基本…, `ACE SPEC` to Japanese ACE SPEC cards and `Radiant` to Japanese Radiant Pokémon. Any other Pokémon or Energy without subtypes is marked `canonicalIncomplete`. | The deck rules read these subtypes. 28 Japanese basic Energies and 2 English ones (`clv-33`, `clv-34`) have none. 32 of 32 Japanese ACE SPEC cards and 2 of 2 Radiant ones lack theirs, so **a deck with two of them would pass without a word**. |
| A6 | Section 9, "Legality" | The shape is known, and the mapper builds the map from it. #565 builds the format rule on Scrydex's statuses, with caveats (Q2). | See the table in section 9. |
| A7 | Appendix A; section 8 | How the mapper reads `number`, `evolves_from`, `converted_retreat_cost` and stats. A card is never looked up by its number. | Types and nulls differ from the docs, and `number` is not unique in old Japanese expansions. |
| A8 | Section 3, "How a partial translation lines up" | Rules for null lists, a blank damage, HTML entities, and English values with two spellings. | Each occurs. |
| A9 | Section 4, One Piece | The expansion-cards request returns reprints. Nothing has to be overridden. | `PRB01` gives the same 111 cards as a printings query. One expansion was measured. |
| A10 | Section 6, last paragraph | Corrects a fact: Scrydex does send marketplaces, with a purchase link. The decision to drop buy links stands. | `marketplaces` on a variant. `mid`, `high` and `source_currency` on a raw row are not read either. |
| A11 | "To verify with a live Scrydex key" | Says which items are answered. | |
| A12 | Goals | Pokémon TCG Pocket cards are part of Scrydex's Pokémon data. They are hidden everywhere (Q3). | About 4,450 English cards in 26 expansions, marked `is_online_only`. |
| A13 | Section 3, "Canonical and native values" | Names are trimmed and compared ignoring case. A known limit: two prints of one card can have different English names. | `translation.en.name` is sometimes a literal translation. ニュートラルセンター is "Neutral Center" on one card and "Neutralization Zone" on another. |

**Maintainer decisions** (2027-01-02)

| Question | Decision |
|---|---|
| Q1. Currency of a Japanese card | Its own market: JPY. Totals in two currencies are never added together |
| Q2. Format legality | **Scrydex's data with caveats.** This is not what the document recommended. #565 stays open, and the deck list keeps its sort "Legality" |
| Q3. Pokémon TCG Pocket cards | Hidden everywhere |

The questions are kept below as they were put, with the chosen option first in Q1 and Q3 and second in Q2.

<a id="amendment-7-q1"></a>**Q1. Which currency a Japanese card counts in.**

| Option | Effect | To build |
|---|---|---|
| **Recommended: the card's own market.** JPY for a Japanese card, USD for an English one; if it has no near-mint price there, the other | One subtotal for all Japanese cards and one for all English ones: every priced Japanese variant in the sample has a JPY price. A Japanese search sorted by price stays in one currency. But 126 of the 300 JPY prices are exactly ¥50, for cards whose USD price is $0.06 to $0.76 (half of them $0.18 or less), so cheap decks look dearer than in USD | Small: one function and its callers (design 0004, Appendix A), and rows by currency on the price card |
| USD for every card, else JPY | 52 of the 300 have no USD price, so a deck of Japanese cards alone splits into two partial subtotals, and a price sort would compare ¥50 with $0.50 | The same |

In both, the currency is chosen for the card first and then the cheapest variant in it, so one card never counts twice. Deck and booster pack value, the headline price and the backend's price sort use it, and later collection value. Subtotals in two currencies are never added together, and card detail shows both prices.

<a id="amendment-7-q2"></a>**Q2. Format legality (#565).** Chosen: the second option.

| Option | Effect | To build |
|---|---|---|
| **Recommended: no legality rule for now.** `hasLegalityData` stays false | As today: no format tag, and the check sheet says "Construction rules only. Not a legality check." #565 is closed: it asks for cards to be listed as not checked until there is a rule, and this note replaces that. The deck list stops offering the sort "Legality", which sorts nothing without tags | Small: the sort. The mapper still stores the map, and nothing reads it |
| Use Scrydex's statuses, with basic Energy always legal and a note that bans may be missing | Format tags return, and some are wrong: see the table in section 9 | Medium: the rule, the note, and a decision on Japanese prints |
| Bundle the legal regulation marks and a ban list | Right as long as it is kept up to date | Medium, and an app release for every rotation and ban |

What follows from the choice is in section 9, "The format rule". It leaves two points open, which #565 needs answered:

- **Japanese prints.** Design 0006, section 2 says that a Japanese print is checked exactly as its English print is. Scrydex's statuses differ between the two, and nothing in its data links a Japanese card to its English print. So that sentence cannot be built on this data as it stands.
- **Where the user reads the note about bans, and its words.** No screen sets a deck's format, so the check sheet says "Construction rules only. Not a legality check." for every deck. The deck list would then show a tag such as "Standard" with no caveat beside it.

<a id="amendment-7-q3"></a>**Q3. Pokémon TCG Pocket cards.** They exist only in a phone game and cannot be in a real deck.

| Option | Effect | To build |
|---|---|---|
| **Recommended: hide them everywhere** | No Pocket expansions, search results or filter options | Small: the server does not store them and answers `404` for their ids, and direct mode drops the expansions from its list and adds `-expansion.is_online_only:true` to each search. That clause works and costs nothing extra: it left exactly the 21,580 of 26,027 English cards that are not Pocket. Hiding also ends the clash of the code `B2`. As far as is known no released build has this catalog, so no user's deck has such a card |
| Show them, but not in deck building | Collectors can browse them | Medium: the flag has to reach cards, snapshots and the picker |
| Change nothing | They form an expansion group of their own, "Pokémon TCG Pocket", and can be added to decks | Nothing |

## Changes in this revision

This revision aligns the document with design 0002 revision 3 and applies the maintainer's review comment on this PR.

**Reconfirmed on 2026-12-29.** The maintainer's PR comment of that day reads "one database" and "first release English-only". Those lines answered an outdated question list. The maintainer was asked again and confirmed the earlier decisions: **two databases** (a disposable catalog and a protected user database with card snapshots), and **Japanese Pokémon cards are in the first release**, with English as the default language and Japanese switched on per game.

Maintainer decisions applied:

- **Legality and validation are computed on demand.** The stored `decks.validation` summary is removed (section 5.2).
- **Filter options are bundled per game.** The observed-values table is removed (section 7).
- **Hard cut-over, confirmed.** The app is planned as a re-release; no old formats or data are preserved (Rollout).
- **Buy links are an accepted loss.**
- **"Evolves into" is dropped entirely,** including the on-demand lookup on card detail (section 9).
- **Default language is English; Japanese is switched on per game** (section 3).
- **Desktop ships only when bring-your-own-key is ready; mobile is distributed through the two app stores only.** Both are 0002's subjects and are noted where they touch this document.

Aligned with design 0002, row by row from the round-2 review's cross-document table:

| Topic | Now |
|---|---|
| DTOs and endpoint | The app receives 0002's wire types through `CatalogApi`, from the backend or from desktop direct mode. Scrydex DTOs and `CatalogEndpoint` are gone from this document (section 10). |
| Where search runs | Online in both modes: on the backend, or on Scrydex in direct mode. The app only builds a `CardQuery` (section 7). |
| Where `CardQuery` lives | `:backend:contract`, owned by 0002. |
| Freshness numbers | Stated once, in 0002. This document refers to them (section 8). |
| Price age and stale label | `pricesFetchedAt` per variant from the response body; the label threshold is 0002's (section 6). |
| Graded rows | Raw and graded prices are stored separately; a response that omits one never clears it (section 6). |
| Bulk loading | One `refresh(keys)` call over `CatalogApi`'s batch routes in both modes (section 8). |
| Keys and language | Unchanged here: the key is game, language and id. 0002's routes now carry the language. |
| Filter options | Bundled in the search schema in `:backend:contract`; game modules add presentation (section 7). |
| "Evolves into" | Dropped. |
| Page size and paging fields | 100; `result_pages` stores the contract's `totalCount` and `nextPage`. |
| One Piece expansion contents | The app calls the expansion-cards route; which Scrydex request lies behind it is decided in 0002's game spec (section 4). |
| Japanese canonicalisation | Done by 0002's shared Scrydex mapper; the translation table is no longer in `:games:pokemon` (section 3). |

Also added: the rule for re-adding a soft-deleted row (section 5.5).

## Changes in the previous revision

The independent review on this PR asked for seven fixes. Maintainer decisions taken since the first draft are also applied:

- Two databases stay. One module per game. Boards in the schema now. Online search only.
- Magic ships with construction rules only and a note in the UI.
- **Japanese Pokémon cards are in the first release.**
- Desktop uses a user-supplied Scrydex key; mobile goes through the backend.
- The backend is a Kotlin Ktor server that may later hold accounts and synced decks.
- Collection entries are per variant, with **optional** condition and grade.
- The new data layer is built as unused, tested modules, then **all features switch in one change**.
- Marketplace buy links are dropped.
- A `UserScope` exists in DI from Phase 1 (one anonymous session for now).

| Review item | Resolution |
|---|---|
| 1. Two databases: cost understated | Two databases stay, by maintainer decision. Stubs are replaced by full **card snapshots** in the user database, so decks validate, group, filter and show legality with the catalog absent. Snapshot lifecycle, a versioned disposable catalog file and file-backed desktop drivers are specified (section 5). (That revision also stored a validation summary on decks; revision 3 removed it.). What still needs the catalog is stated plainly: prices. |
| 2. Foreign keys per platform | Foreign keys are enabled on Android, iOS and desktop for both databases, with a test per driver (section 5.4). |
| 3. Variants cannot hold variant data | `card_variants` gains an `attributes` JSON column. Expansion browsing reads the expansion's result list, not `cards.expansion_key`, which makes One Piece reprint sets correct. The remaining One Piece limit is named (section 4). |
| 4. Japanese Pokémon | Designed in full: language in the key and in cache keys, canonical English fields for rules, filters and icons, native text for display, expansion translations, one language per search, per-currency prices, and defined behaviour when a translation is missing (section 3). |
| 5. Filter options have no upstream | Filter options are bundled per game. (That revision also merged in values observed while ingesting cards; revision 3 removed that.) The `evolvesTo` filter is dropped and listed as a loss (section 7). |
| 6. JSON compatibility undefined | A catalog content version in the file name, decode failure treated as a cache miss, a staleness rule for card rows, and an explicit discriminator (section 2.3). |
| 7. Dependency inversion | `GameDefinition`, `Rule` and `FilterField` move to a new `:games:api` module (section 10). |

Responses to the "should consider" items are in Appendix D.

## Context

DeckBox today models exactly one game. Pokémon is assumed at every layer:

- **Domain.** `Card` (`core/.../model/Card.kt`) has `hp`, `types`, `evolvesFrom`, `attacks`, `weaknesses`, `retreatCost` and `nationalPokedexNumbers` as top-level properties, a fixed five-value `Variant` enum, and price types shaped like TCGPlayer and Cardmarket responses. `Legalities` has three fixed fields.
- **Schema.** `cards` has one column per Pokémon attribute. `collection` and `tcgPlayerPrices` have one column per variant. Nothing records which game a row belongs to.
- **Lists are comma-joined strings** with no escaping, so a rule text containing a comma is split when read back.
- **User data hangs off cached API data.** `collection.cardId` references `cards(id)` with `ON DELETE CASCADE`, and `Card.sq` writes with `INSERT OR REPLACE`. On Android, where foreign keys are enabled, re-fetching a card should delete its collection row.
- **Search is Pokémon-shaped.** `SearchFilter` has fixed fields, and `CardQuery` builds the query string by hand, with a bug in range filters.

The data source is moving to Scrydex, which serves six games through one API shape. Decisions recorded in #388 apply: a fresh app, the schema replaced rather than migrated, Campfire's three model layers with the database as Store's source of truth, Pokémon first, then Lorcana and Magic: The Gathering.

Facts about Scrydex come from its public docs, read on 2026-12-29 without a live key. Anything marked *(unverified)* is inferred from examples or inconsistent in the docs. [Amendment 7](#amendment-7) has what a live key showed.

## Goals and non-goals

**Goals**

1. One domain model and one schema that hold cards from all six Scrydex games, in more than one language.
2. Adding a game after Pokémon requires no schema migration.
3. Refreshing or wiping cached API data can never delete or corrupt decks, collections or favorites, and decks stay fully usable offline afterwards.
4. Variants and prices are data, not columns or enum values.
5. Game-specific behaviour plugs in per game without `when (game)` scattered through features.
6. User data is shaped so that a later sync with the backend needs no restructuring.

**Non-goals**

- How the app reaches Scrydex, key handling, the backend, credit budgeting: design 0002.
- Sync itself, accounts, conflict resolution.
- Pricing UI, price history charts, graded-price presentation.
- Multi-game UX: game switching, per-game theming, icons, card backs.
- Sealed products, sold listings, population reports, card scanning.
- Importing data from the current `modern` schema or the legacy app.
- Purchase buttons and marketplace links. They are dropped.
- Pokémon TCG Pocket cards, which Scrydex sends as Pokémon cards. They are hidden everywhere: no expansions, search results or filter options. How is in design 0002, "Search" and "Direct mode" *(amendment 7, A12 and [Q3](#amendment-7-q3))*.

## Proposal

### 1. Game and identity

```kotlin
enum class Game(val slug: String) {
  Pokemon("pokemon"), Lorcana("lorcana"), Magic("magicthegathering"),
  Gundam("gundam"), OnePiece("onepiece"), Riftbound("riftbound"),
}
```

Every catalog row and every user-data row carries a game. A deck, a booster pack and a search each belong to exactly one game.

Scrydex ids are only unique within a game. The app uses one key everywhere, qualified by game **and language**:

```kotlin
@JvmInline value class CardKey(val value: String)        // "pokemon:en:base1-4", "pokemon:ja:sv10_ja-1"
@JvmInline value class ExpansionKey(val value: String)   // "pokemon:en:base1",   "pokemon:ja:sv10_ja"
```

- **Why language is in the key.** Pokémon's Japanese ids already differ (`_ja` suffix), so for Pokémon the segment is redundant. For the other five games, `language` and `language_code` are documented on cards and expansions, but whether an id is reused across languages is not *(unverified)*. The key is stored in the user database, where a format change is a real migration, so the segment is included from the start.
- **Storage.** The key is a single `TEXT` column, with `game`, `language` and the raw Scrydex `id` stored beside it. A single-column key keeps join tables and foreign keys to one column; the mapper builds the key and is the only place that does.
- **Language value.** Lower-cased `language_code` (`en`, `ja`). A card without one is treated as `en`.

### 2. Card shape: common core plus typed per-game attributes

#### 2.1 Domain

```kotlin
@Serializable data class Card(
  val key: CardKey,
  val name: String,              // as printed, in the card's language
  val nameEn: String?,           // canonical English name; equals name for English cards
  val number: String,
  val printedNumber: String?,
  val sortOrder: Int?,
  val rarity: String?,           // canonical English (section 3)
  val rarityCode: String?,
  val artist: String?,
  val rules: List<String>,
  val images: List<CardImage>,   // type (front/back), small, medium, large
  val expansion: ExpansionSummary,
  val legalities: Map<String, Legality>,   // open keys; empty when the API gives none
  val variants: List<CardVariant>,
  val attributes: CardAttributes,
) {
  val game: Game get() = key.game
  val language: String get() = key.language
}

@Serializable sealed interface CardAttributes {
  @Serializable @SerialName("pokemon") data class Pokemon(/* Appendix A */) : CardAttributes
  @Serializable @SerialName("magicthegathering") data class Magic(/* ... */) : CardAttributes
  // Lorcana, Gundam, OnePiece, Riftbound
  @Serializable @SerialName("unreadable") data object Unreadable : CardAttributes   // amendment 3, A1
}
```

- **Stats are strings in Scrydex** (`hp`, `power`, `cost`), because values like `*` occur. The domain keeps both: `Stat(raw: String, value: Int?)`.
- **Enumerations become open.** Pokémon `types` and `supertype` are strings with known values recognised by the UI, so a new value from the API does not fail to decode.
- **Game and language come from the key** *(amendment 2, A8)*. `CardKey` and `ExpansionKey` expose the `game`, `language` and `id` they were built from, and `Card` and `Expansion` read the first two from there. The database columns of the same names stay, for queries. That `attributes` belongs to the card's game is still asserted by the mapper (section 2.3, rule 1).
- **`Card` is serialisable,** because a snapshot is a card as JSON (section 5.2). Prices are `@Transient` on `CardVariant`, so they cannot reach a snapshot *(amendment 2, E5)*.
- **`Unreadable`** *(amendment 3, A1)* means that this build cannot read the card's game-specific part. The rest of the card is whatever could be read. Sections 2.3 and 5.2 say when it occurs.

#### 2.2 Storage

The common core is columns on one `cards` table. The attributes object is one JSON `TEXT` column.

```sql
CREATE TABLE cards (
  key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  id TEXT NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,   -- debut expansion; not used for browsing (section 4)
  name TEXT NOT NULL,
  name_en TEXT,
  number TEXT NOT NULL,
  sort_order INTEGER,
  rarity TEXT,
  images TEXT AS List<CardImage> NOT NULL,       -- JSON
  rules TEXT AS List<String> NOT NULL,           -- JSON
  legalities TEXT AS Map<String, Legality> NOT NULL, -- JSON
  attributes TEXT AS CardAttributes NOT NULL,    -- JSON with a "game" discriminator
  headline_price REAL, headline_currency TEXT,   -- section 6
  fetched_at INTEGER NOT NULL
  -- remaining columns in Appendix B
);
```

Why this shape:

- **The catalog is a cache of API responses.** The app reads cards by key and by cached result page. Filtering by HP or mana value happens online (a maintainer decision): on the backend, or on Scrydex in desktop direct mode. Columns for game-specific fields would never be queried.
- **A new game is a new Kotlin class, not a migration.** That is goal 2.
- **All list columns become JSON**, which removes the comma-splitting bug.

What it costs:

- **No SQL filtering on game-specific fields.** Filtering the cards inside a deck or an expansion happens in Kotlin over decoded cards. Those lists are small.
- **Stored JSON must stay decodable.** Section 2.3 defines how.

#### 2.3 JSON compatibility

The stored format is the `@Serializable` domain class, so a change to a Kotlin class can make stored rows undecodable without any SQLDelight schema change. The rules:

1. **Discriminator.** `CardAttributes` is serialised polymorphically with class discriminator `"game"`. The column adapter is an ordinary `ColumnAdapter<CardAttributes, String>` over that polymorphic serializer, so it needs no other column. The mapper asserts that the decoded type matches the row's `game`, or is `Unreadable`.
2. **New properties need defaults.** A property added to any stored class (`Card`, an attributes class, or a type nested in one) must have a default; for a nullable property that is `= null`. Nullable alone is not enough: kotlinx.serialization treats a missing property without a default as an error unless `explicitNulls = false` is set, and the rule should not depend on a setting *(amendment 2, E6)*. A default that has shipped is not changed, because values equal to the default are not written. Decoding ignores unknown keys. The rule starts with the first release that stores cards: the sketches in this document are the first version, and their properties need no default *(amendment 3, E2)*.
3. **Catalog content version.** A constant `CATALOG_CONTENT_VERSION` is part of the catalog database's file name (section 5.1). It is bumped for any catalog schema change, any incompatible class change, and whenever the app starts using an upstream field that existing rows lack. A bump means a new empty file; everything refetches on demand.
4. **Decode failure is a cache miss.** If a row fails to decode anyway, the reader returns "absent", the row is refetched, and the failure is logged. This is Campfire's `BookInfoStore.decode` behaviour. Nothing crashes on a bad row. An `Unknown` attributes payload from the wire is not a failure: the mapper stores and returns the card with `Unreadable`, so it is not refetched in a loop. The build that adds the missing type bumps the content version (rule 3) *(amendment 3, A1)*.
5. **Card rows go stale.** A card row older than the metadata window in design 0002's freshness table is refreshed the next time its expansion page or a batch request (section 8) is fetched.

Snapshots in the user database use the same JSON and follow rules 1, 2 and 4, with their own fallback (section 5.2).

### 3. Languages (Japanese Pokémon in the first release)

Scrydex returns Japanese Pokémon cards with `name`, `supertype`, `subtypes` and `types` in Japanese, and English under `translation.en`. Translation coverage is described as work in progress. The unscoped endpoint returns mixed languages; `/pokemon/v1/en/...` and `/pokemon/v1/ja/...` scope by language.

**Canonical and native values.**

| Value | Canonical (English) | Native |
|---|---|---|
| Name | `Card.nameEn` | `Card.name` |
| Supertype, subtypes, types, weakness and resistance types, retreat cost, attack costs, evolves from | the fields on `CardAttributes.Pokemon` | `CardAttributes.Pokemon.native` |
| Rarity | `Card.rarity` | `CardAttributes.Pokemon.native` |
| Attack and ability names and text, rules, ancient trait, flavour text | `CardAttributes.Pokemon.translation`, where present | the main fields |

- **Rules, filters, icons and grouping read canonical values only.** The duplicate rule groups by `nameEn`, so an English and a Japanese print of the same card count together. Type icons, the Basic check and in-deck filters compare English values.
- **Display reads native values**, with the English shown alongside or on a toggle where a translation exists. That presentation is a UX decision outside this document; the model carries both.
- **For English cards** canonical and native are the same, and `native` and `translation` are null.
- **Rarity, attack costs and evolves from** were missing from this table *(amendment 2, A3)*. The rarity filter offers English values, and evolution grouping has to match an English and a Japanese print, so both need the canonical value.

**How a partial translation lines up** *(amendment 2, A2)*. Scrydex documents `translation.en` with the same field names as the card, so its `attacks` is a list beside the printed `attacks`. It does not say that the two match by position, or that they are the same length.

1. The mapper lines a translated list up with the printed list by position, and only if the two have the same length. Otherwise it drops that list, and those texts show as printed. Other lists are not affected.
2. Each list in `PokemonTranslation` is then either empty or exactly as long as the printed list, with null where an entry has no translation.
3. A blank translated string counts as missing if the printed one is not blank. A name can be translated while its text is not.
4. The canonical lists (types, costs and so on) follow the same rule. If the translated list has another length, each printed entry goes through the fallback table below instead.
5. If nothing is translated, `translation` is null. A screen can therefore offer the "Printed | English" switch exactly when it is not null (design 0006, section 2).

*(Amendment 7, A8.)* In the sample names, attacks and abilities always lined up, and `rules` had another length on 5 of 76 cards. Also:

- A translated list that is null where the printed one is empty counts as empty, not as a list of another length.
- A translated `damage` of `""` beside a printed null is no value.
- HTML entities in texts, such as `&amp;`, are decoded.
- **One printed value can have two English ones.** `Mega` becomes `MEGA` and `Secret Rare` becomes `Rare Secret`, so that a filter finds both. Direct mode searches Scrydex's own values, so its renderer asks for both spellings. `EX` and `ex` are different kinds of card: each keeps what its own translation says.
- The rarity `None` is no rarity.

**When a translation is missing.**

1. Design 0002's shared Scrydex mapper produces the canonical values before the app sees the card. It first uses `translation.en`.
2. For the closed vocabularies (supertype, energy types, the common subtypes), it falls back to a small Japanese-to-English table. The table lives with the mapper in `:backend:scrydex`, because the backend's search runs over canonical values and desktop direct mode uses the same mapper.
3. If a canonical value is still unknown, it is left null and the card is marked `canonicalIncomplete`. In a list, the unknown entry is a null element at its position, so a retreat cost of two with one unknown energy is still two long, and `native` holds the printed value at the same position *(amendment 2, A4)*. An unknown rarity or evolves from is also left null but does **not** mark the card, because no deck rule reads them: the card is missing from that filter or stands alone in grouping *(amendment 2, A3)*. Deck validation reports such a card as "could not be checked" instead of passing or failing it. It still displays, counts and prices normally.
4. A missing `nameEn` is such a value: the card is marked `canonicalIncomplete` and reported "could not be checked". The duplicate rule never groups by the native name, because that would count an English and a Japanese print of one card separately and let a deck over the copy limit pass *(amendment 1, A1)*.
5. *(Amendment 7, A5.)* **A subtype that a deck rule needs can be missing,** in the printed list as well as in the translation. The mapper adds it, before step 3:

   | Subtype | Added to | Seen |
   |---|---|---|
   | `Basic` | An Energy with no subtypes whose printed name starts with "Basic " or 基本 | 28 Japanese (`swshp_ja-83`) and 2 English cards (`clv-33`) |
   | `ACE SPEC` | A Japanese card with the rarity `ACE SPEC`, or with the English rule "You can't have more than 1 ACE SPEC card in your deck." | The rarity on 32 of 32 (`sv5a_ja-53`), the rule on 31. All are from Scarlet & Violet; older ones were not seen, so both signs count |
   | `Radiant` | A Japanese Pokémon whose printed name starts with かがやく | 2 of 2 (`swsh12a_ja-15`) |

   - No sample response is in the repository. The spike's recordings are kept outside it until Scrydex answers whether they may be published. #428 needs `sv5a_ja-53`, `swsh12a_ja-15`, `clv-33` and `swshp_ja-83` from them.
   - Any other Pokémon or Energy with no subtypes is marked, because a rule cannot tell what it is. That is 27 old promo Pokémon, and `clv-32`, `miscp_ja-244` among the Energies.
   - Trainers with no subtypes are not marked. Old ones have none in either language, and no rule needs them, except for an ACE SPEC Trainer with neither sign, which would pass.
   - **Gap:** no Japanese Prism Star card was seen. All 27 English ones have both the subtype and "◇" in the name, and `PrismStarRule` accepts either.
   - **Direct-mode search does not benefit.** Scrydex matches its own values, so a filter on `ACE SPEC` or `Radiant` finds no Japanese card there.
6. *(Amendment 7, A13.)* **Names.** The mapper trims a card's names and turns double spaces into one, and the duplicate rule compares `nameEn` ignoring case ("Ho-Oh" and "Ho-oh"). A translated name is sometimes not the official English one. Copies of one card under two names are then counted apart, and a deck over the limit can pass. This is a known limit: matching printed names as well would also join different cards, such as リザードンEX for both "Charizard-EX" and "M Charizard-EX". A follow-up issue collects such pairs.

**Search scope.** A search runs in one language. The query's language becomes the language segment of the backend route (or Scrydex's language-scoped path in direct mode), and it is part of the cached query's key. **The default is English.** Japanese is switched on per game in settings, after which the search screen can switch scope. Mixed-language result lists are not offered in the first release, because sort order differs by language. On the backend, filters run over canonical English values, so an English filter value matches Japanese cards. In direct mode it does too, and so does an English name *(amendment 7, A2)*.

**Expansions.** `expansions` has `language`, `name` and `name_en` (from `translation.en.name`). The expansion list is fetched and cached per language. A `code` can be missing and can stand for several expansions, so it is a text to show or to search for and never a key *(amendment 7, A3)*.

**Decks and collections may mix languages.** Nothing in the user schema restricts a deck to one language.

**Currency.** A Japanese card has near-mint prices in JPY and mostly in USD too, on the same variant, and its other conditions are in USD. A card counts in the currency of its own market: JPY for a Japanese card, USD for an English one, and the other if it has no near-mint price there *(amendment 7, A1 and [Q1](#amendment-7-q1))*. Currency is stored per price and never converted in the data layer. Any total is a map of currency to amount, so a mixed deck's value is two subtotals. How those are presented is a pricing-UI decision.

**Other games.** `GameCapabilities.languages` lists what a game offers; it is `[en]` for the five other games until their language scoping is verified.

### 4. Variants, printings and expansion browsing

Scrydex models finishes and printings as `variants[]` on a card, with names such as `holofoil`, `reverseHolofoil`, `coldFoil`, `mangaAltArt`. There is no published list, so the name is an open string and the `Card.Variant` enum is removed.

```kotlin
@Serializable data class CardVariant(
  val name: String,
  val images: List<CardImage>,
  val attributes: VariantAttributes,   // printings (One Piece), borderColor (Magic), future extras
  // Prices are never serialised with a card (section 5.2).
  @Transient val rawPrices: List<Price.Raw>? = null,         // null: never fetched; empty: fetched, and none
  @Transient val gradedPrices: List<Price.Graded>? = null,   // the same; always null while rawPrices is null
  @Transient val pricesFetchedAt: Instant? = null,           // null exactly when rawPrices is null
)
```

The three price properties match the wire type and the columns below one for one *(amendment 2, A1 and E1)*. The fourth price column, `prices_refresh_not_before`, is read only by the repositories and has no domain property *(amendment 3, A2)*. If a wire variant ever has graded rows but no raw rows, the mapper drops the graded rows, because they would have no fetch time *(amendment 3, E4)*.

`card_variants(card_key, name, position, images, attributes, raw_prices, graded_prices, prices_fetched_at, prices_refresh_not_before)`, primary key `(card_key, name)`. `attributes` is a JSON column decoded leniently into one class with optional fields, so a new per-variant field needs no migration.

**Expansion browsing never filters on `cards.expansion_key`.** The cards of an expansion are the stored result list of that expansion's request (section 8), in the order the API returned them. This matters for One Piece, where a card's `expansion` is its debut set and reprint sets are found with a printings query. The app always calls `CatalogApi`'s expansion-cards call; which Scrydex request lies behind it for a given game is decided in that game's spec in design 0002. One Piece needs no request of its own: for `PRB01`, `/expansions/{id}/cards` returned the reprints *(amendment 7, A9)*.

**Known limit, One Piece.** Collection progress per expansion is computed in the user database from each snapshot's debut expansion and its `printings` list. Whether a reprint-set count should include every reprinted card, and which variant belongs to which set, depends on data that needs a live key. This is deferred to One Piece's own review in Phase 4 and does not affect the schema: `printings` is already stored on the snapshot and on variants.

### 5. Two databases

| | `CatalogDatabase` | `UserDatabase` |
|---|---|---|
| Holds | expansions, cards, variants with prices, result pages, sync timestamps | decks, deck cards, collection entries, favorites, booster packs, card snapshots |
| Source | Scrydex; can always be refetched | the user; cannot be recreated |
| DI scope | `AppScope` | `UserScope` |
| On change | new file, old file deleted | numbered migrations, verified, guarded by Danger |
| Wipe | safe at any time | never, except when the user asks to delete their data (design 0007, section 8) *(amendment 5, A1)* |

No foreign key crosses the boundary, so nothing done to the catalog can reach user data.

`UserScope` exists in DI from Phase 1, with a single anonymous session for now. `UserDatabase`, its DAOs and the repositories over user data are bound in `UserScope`, and the file name includes the session id (`user-<sessionId>.db`). When accounts arrive, each account gets its own file with no change to the schema. The catalog is shared by all sessions.

#### 5.1 The catalog file is versioned and disposable

The catalog file is named `catalog-v<CATALOG_CONTENT_VERSION>.db`. On open, any other `catalog-v*.db` file is deleted. This is the pattern Campfire uses for its book-info cache. The catalog therefore has no migrations at all: a change is a version bump.

#### 5.2 Card snapshots replace stubs

SQLDelight cannot join across databases, and the review showed that a name-and-thumbnail stub is not enough: deck validation, evolution grouping, in-deck filtering and legality all need the full card. So the user database keeps a **snapshot of the whole card** for every card the user has touched.

```sql
CREATE TABLE user_cards (
  card_key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,
  expansion_name TEXT NOT NULL,
  name TEXT NOT NULL,
  name_en TEXT,
  number TEXT NOT NULL,
  sort_order INTEGER,
  image_small TEXT,
  image_large TEXT,
  snapshot TEXT NOT NULL,          -- JSON: the Card; its price properties are @Transient
  snapshot_version INTEGER NOT NULL,
  refreshed_at INTEGER NOT NULL
);
```

- **Written** when a card is first added to a deck, collection, pack or favorites, in the same transaction as that row.
- **A card read from a snapshot has no prices,** and says so as "never fetched" (`rawPrices` is null), not as "none".
- **Refreshed** whenever the repository stores a fresh copy of that card in the catalog. One statement updates the snapshot for keys that already exist in `user_cards`.
- **Decoded with a fallback** *(amendment 3, A1)*. A snapshot can fail to decode because a newer app version wrote it, because this build lacks its game's attributes type, or because the JSON is corrupt. All three are handled the same way:
  - **Returned:** a `Card` built from the plain columns, with `attributes = Unreadable`, no variants and every other field null or empty. Repositories never drop the card, return null or throw, and the failure is logged.
  - **Shown:** name, number, image, expansion and the user's counts. Collection entries appear as unrecognised variants (section 5.3). The game-specific block is left out, and deck checks report the card as "could not be checked" (section 9).
  - **Kept:** the row is not changed or deleted for failing to decode. Only a fresh copy that this build can read replaces it, whatever its `snapshot_version`. Decks, counts and favorites are in other tables and are not touched.
  - **Repaired:** from the catalog row if that is readable, and otherwise by a bulk refresh, tried at most once per app start. In direct mode that refresh is never automatic, because it spends credits: the next fetch the user causes that returns the card repairs it.
- **`Unreadable` is never written to a snapshot** *(amendment 3, A1)*. A refresh that returns it leaves the stored row alone. Adding such a card to user data fails with an error if it has no `user_cards` row yet. The app offers only games it has a module for, so this should not come up in normal use.
- **Garbage-collected, not cascaded.** User tables reference `user_cards` with `ON DELETE RESTRICT`. A maintenance query deletes snapshots that no deck card, collection entry, favorite or pack card references. It runs after rows are purged (section 5.5) and at most once per app start, and never before a pending erase is handled *(amendment 5, A4)*.
- **Size.** A snapshot is a few kilobytes. A user with 10,000 distinct cards stores tens of megabytes at the outside; typical use is far below that.

What each feature needs when the catalog is empty or wiped:

| Feature | Reads | Works with no catalog and no network |
|---|---|---|
| Deck list, thumbnails | `decks`, `deck_cards`, `user_cards` columns | Yes |
| Deck validation and legality tags | snapshots, computed on demand | Yes |
| Evolution grouping, in-deck filtering and sorting | snapshots | Yes |
| Collection counts and progress per expansion | `collection_entries`, `user_cards` | Yes. The expansion's total comes from the catalog and shows as unknown until refetched. |
| Card detail for an owned or decked card | snapshot | Yes, without prices |
| Deck and collection value | catalog prices | **No.** Shown as unavailable until prices are refetched (section 6). |
| Browsing and search | catalog, network | No, by decision (online search). |

Opening a deck therefore costs no network requests and no Scrydex credits. This also answers the 0002 review's point that loading a 60-card deck by key would cost 60 credits: decks never load card by card (section 8).

**Validation and legality are computed on demand, not stored.** The deck list shows legality per deck today through a SQL join. The maintainer does not need a stored value as long as it can be computed, and it can: a deck's snapshots are in the same database, so validating a deck is one query plus running the game's rules in memory. The deck list computes it for the decks on screen and keeps the result in memory, keyed by the deck's `updated_at` and the newest `refreshed_at` among its snapshots. There is no `validation` column to keep in step with rule changes.

#### 5.3 User tables

Full definitions are in Appendix B.

- `decks(id, game, name, description, tags, format, ...)`
- `deck_cards(id, deck_id, card_key, board, count, ...)`, unique on `(deck_id, card_key, board)`. `board` is `main` for Pokémon and allows sideboards, commanders and leaders without a migration.
- `collection_entries(id, card_key, variant, condition, grade_company, grade, count, ...)`
- `favorites(card_key, ...)`
- `booster_packs`, `booster_pack_cards`: same shape as decks, with a game.

**Domain types** *(amendment 2, A7)*. `BoosterPack(id, game, name, createdAt, updatedAt)` in `app.deckbox.core.decks`, beside `Deck`. Its cards are read separately, as a deck's are: a list of counted cards, with no boards. A favorite has no type of its own. It is a mark on a card, so repositories return cards, or whether a key is marked.

**Collection granularity (decided): per variant, with optional condition and grade.**

- A quick add creates or increments the entry for `(card, variant)` with no condition and no grade. That is the default and needs no extra input.
- An entry can be refined: some of its count can be moved to an entry with a raw condition (NM, LP, MP, HP, DM), or to a graded entry with a company and grade. A graded entry has no condition.
- The identity of an entry is `(card_key, variant, condition, grade_company, grade)`, with absent values treated as equal to each other. Counts per card and per variant are sums over its entries.
- Valuation uses the matching price where one exists (the condition's raw price, or the company and grade's graded price), and the near-mint raw price for unrefined entries.

A collection entry is keyed on the upstream variant name, which has no published list and could be renamed. An entry whose variant is no longer among the card's variants is kept and shown under the card as an unrecognised variant. Counts are never dropped because of an upstream change.

#### 5.4 Write rules and foreign keys

1. **Upsert, never `INSERT OR REPLACE`.** `REPLACE` deletes the row first, which is what fires cascades. All writes use `INSERT ... ON CONFLICT DO UPDATE`. This needs a SQLDelight SQLite dialect of 3.24 or later, which neither this repo nor Campfire sets today; the databases declare one that the minimum Android version supports.
2. **Every upsert has a round-trip test** that writes a row, upserts it with every field changed, and compares the whole object. A hand-written `SET` list that misses a column fails that test.
3. **Cascades only between a parent and its own children** (a deck and its deck cards; a card and its variants; a result page and its rows). Nothing cascades from network-refreshed data onto user data, and the database boundary makes that impossible anyway.
4. **Foreign keys are enabled on all three platforms, for both databases.** Today only the Android driver enables them; the native and JDBC drivers leave them off by default. Each driver sets `foreign_keys = ON` at connection time, and a test on each driver (Android host, JVM, iOS simulator) deletes a parent and asserts its children are gone and that deleting a referenced snapshot is refused.
5. **Desktop gets file-backed drivers** for both databases, in the OS application-data directory, with the user database's schema version tracked through `user_version` as Campfire's desktop driver does. Phase 1 task #412 already replaces the in-memory desktop driver.

6. **One writer for the user database** *(amendment 5, A3)*. All writes go through it, so that a delete can wait for the queued ones and refuse later ones. No repository writes from a scope of its own outside it.
7. **Deleted text does not stay in the files** *(amendment 5, A3)*. Every connection to the user database sets `secure_delete` when it opens, and each app start runs `PRAGMA wal_checkpoint(TRUNCATE)` before the first query. Design 0007, section 8 has the full sequence and what is still to be verified on each driver.
8. **`pending_erase`** *(amendment 5, A2)* holds at most one row, written in the transaction that empties the database. It is read before anything else uses the database. Only design 0007's `UserDataEraser` writes or clears it.

#### 5.5 Shaped for later sync

The backend is a Ktor server that may later hold accounts and synced decks. Sync is not designed here, but the user tables are shaped so it needs no restructuring:

- **Stable client-generated ids.** Every user row that can be synced has a UUID `id`. No autoincrement ids.
- **Timestamps.** `created_at` and `updated_at` on every user row.
- **Soft deletes.** `deleted_at` on decks, deck cards, collection entries, favorites and packs. Queries filter on `deleted_at IS NULL`. Without sync, a purge step hard-deletes soft-deleted rows at app start; with sync it would wait for acknowledgement. The purge runs only after a pending erase is handled *(amendment 5, A4)*. "Delete my data" (design 0007, section 8) covers an install without an account; design 0003 must define account-wide delete before sync ships *(amendment 5, A5)*.
- **Re-adding revives.** Deck cards, pack cards, favorites and collection entries have unique constraints, and a soft-deleted row still occupies its slot. Adding a card that has a soft-deleted row therefore updates that row (clears `deleted_at`, sets the count, bumps `updated_at`) and never inserts a second one. Every add is written as an upsert on the unique key, and a test covers delete-then-add for each table.
- **Card references are upstream keys**, which are the same on every device.
- **One file per session**, through `UserScope`.

### 6. Prices

```kotlin
@Serializable sealed interface Price {
  val market: Double?; val low: Double?; val currency: String; val trends: PriceTrends?
  val isPerfect: Boolean; val isSigned: Boolean; val isError: Boolean
  data class Raw(val condition: String, /* common */) : Price          // NM, LP, MP, HP, DM
  data class Graded(val company: String, val grade: String, val mid: Double?, val high: Double?, /* common */) : Price
}

// Amendment 2, E7. Every window and number is optional.
@Serializable data class PriceTrends(
  val days1: PriceTrend? = null, val days7: PriceTrend? = null, val days14: PriceTrend? = null,
  val days30: PriceTrend? = null, val days90: PriceTrend? = null, val days180: PriceTrend? = null,
)
@Serializable data class PriceTrend(val priceChange: Double? = null, val percentChange: Double? = null)
```

- **Stored as two JSON lists per variant** (`card_variants.raw_prices` and `card_variants.graded_prices`), not one row per price. The first draft had a `card_prices` table; the review pointed out that a 100-card page with prices could mean thousands of inserts, and that the pricing UI, which would shape those rows, is not designed yet. The catalog is disposable, so moving to rows later costs a version bump.
- **Each list is replaced only when a response includes it.** Design 0002's wire type has separate `rawPrices` and `gradedPrices`, each absent when not included. List pages carry raw prices only, so a list write updates `raw_prices` and leaves `graded_prices` alone. A card fetched without prices changes neither.
- **Graded prices and trends are optional.** Scrydex's plan may return raw prices only. `GameCapabilities` takes the backend's reported capability; where graded prices are unavailable, a graded collection entry is shown as having no price, not a zero or a raw price.
- **A headline price is denormalised onto `cards`** (`headline_price`, `headline_currency`): the near-mint raw market price of the first variant that has one. Grids use it without decoding JSON.
- **Every numeric is nullable.** Scrydex omits `low` on some entries.
- **Rows are keyed by condition and currency** *(amendment 7, A1)*. A variant can have two near-mint rows, so "the near-mint price" here and below means the row in the currency that the card counts in (section 3, "Currency").
- **Prices arrive in bulk, not per card:** with expansion-card pages, the expansion-prices call, or the price batch call (section 8).
- **Age comes from the response body.** Each variant carries `pricesFetchedAt`, the time the backend received the prices from Scrydex (the response time in direct mode). It is stored as `prices_fetched_at`. The app never uses its own clock for price age.
- **The time describes the raw rows** *(amendment 2, A1)*. Every response with prices includes raw rows, so `prices_fetched_at` is written with `raw_prices` and never alone. List routes leave graded rows as they were, so stored graded rows can be older than this time. No graded price is shown at the switch-over; the Phase 5 pricing design must settle graded age before one is.
- **The next refresh time is stored beside the fetch time** *(amendment 3, A2)*. `prices_refresh_not_before` holds the variant's `nextPriceRefreshNotBefore` and is written with `raw_prices` and `prices_fetched_at`, all three together. In backend mode a card's stored prices are refetched only when, for some variant, `prices_fetched_at` is past design 0002's window **and** the current time is not before `prices_refresh_not_before`. A null adds no limit. Prices never fetched are not held back by it. It never starts a refresh: in direct mode stored prices are still refreshed only when the user asks.
- **When a price is stale, and when it gets an "as of" label,** are defined in design 0002's freshness table. A stale price is still shown.
- **Deck and collection value** are computed in the repository from catalog prices for the relevant card keys, as a map of currency to amount, with a count of cards that have no price. After a catalog wipe they are unavailable until a refresh.
- **Deck and booster pack value use each card's cheapest price:** the lowest near-mint raw market price across the card's variants, as the app totals decks today. This is a different rule from the headline price above, on purpose: the headline serves grids and sorting, the total answers what a deck costs to build. Design 0004 specifies it *(amendment 1, A2)*.

The TCGPlayer and Cardmarket tables and types are deleted. Buy links and the purchase buttons on deck and pack builders are removed (decided). That was decided when Scrydex's docs showed no marketplace links. Its answers do have them, as links through scrydex.com; the app does not read them, and the decision stands *(amendment 7, A10)*.

### 7. Search and filters

Search stays online. In backend mode the server answers it from its own database; in desktop direct mode Scrydex does. Results may differ slightly between the two, which the maintainer has accepted; the filter set is the same. The semantics of each are in design 0002.

- **The app builds a `CardQuery`,** the structured query type owned by design 0002 in `:backend:contract`: an optional text match on the name, a list of clauses over named fields, a sort with its direction *(amendment 4, A1)* and a page. Presenters no longer build query strings, and nothing in the app renders Scrydex's `q` syntax; that renderer lives with direct mode in 0002. Today's `appendRange` bug and the wrong `attack.*` field name go away with the hand-built code.
- **One owner for the filter schema.** Each game's search schema (field ids, kinds, operators, and the bounds of range fields *(amendment 4, A1)*) is data in `:backend:contract`. The backend validates against it and direct mode renders from it.
- **Filter options are bundled.** The values a choice filter offers (rarities, subtypes, types) are lists in the same schema, shipped inside the app. This is the easiest and cheapest option: no endpoint, no table, no request. Scrydex has no rarities or subtypes endpoints, unlike pokemontcg.io.
- **How bundles stay current.** The backend's sync compares the values it ingests with the bundled lists and alerts the maintainer when one is missing; the list is updated in the next release. Until then a card with the new value displays normally and is only missing from that one filter. There is no observed-values table.
- **Game modules add presentation only.** `GameDefinition.filterPresentation` maps a field id to a label key, a group, an order and a control hint. The label text and any icon resolve in the game's `ui` module, since `:games:api` has no Compose. The filter sheet is rebuilt at the switch-over to draw every field from the schema and this map (design 0006, section 4); today's `FilterSpec` classes do not survive. A field the app has no presentation for is rendered with a generic control *(amendment 1, A3)*.
- **Pokémon's filters** reproduce today's, except `evolvesTo`: types, supertype, subtypes, rarity, expansion, HP, retreat cost, attack cost and damage, weaknesses, resistances, evolves from. Scrydex has no "evolves to" field, so that filter is dropped.
- **`SearchFilter`** becomes a set of selected values keyed by field id. Its `matches(card)` function, for filtering already-loaded lists such as a deck's cards, is implemented per field kind against canonical values.
- **Page size is 100**, down from 250.

### 8. Loading, paging and freshness

**Result pages.** `result_pages(id, game, language, request, page, count, total_count, next_page, fetched_at)` and `result_page_cards(page_id, card_key, position)`. `request` is the canonical form of a search or an expansion-cards request. For a search it holds the resolved sort direction: a query that leaves the direction out and one that states the sort's default have the same form *(amendment 4, A2)*. `count`, `total_count` and `next_page` come from the contract's page type. `position` is new: today's join table does not record order.

**Bulk loading, never one request per card.** When several cards must be fetched by key (snapshot refresh, pricing a deck, restoring a catalog after a wipe), the repository calls one function, `refresh(keys, withPrices)`, which groups keys by game and language and uses `CatalogApi`'s batch calls, up to 100 cards each. On the backend those are the batch routes and cost nothing. In direct mode design 0002 specifies the Scrydex requests behind them and what they cost the user.

**Freshness windows are defined in design 0002,** in one table covering both modes: prices, the expansion list, search result pages, and card metadata. This document states no numbers of its own. The data layer reads them from one constants object.

A stale result set is refetched from page 1, as Campfire's paging does.

**Expansions are upserted.** Today they use `INSERT OR IGNORE`, so a changed total or logo never updates. Two guards apply:

- The expansion summary nested on a card is partial. `ExpansionSummary(key, name, nameEn, code)` matches design 0002's `ExpansionRefDto`: it has no logo or symbol, and `nameEn` and `code` are nullable. It is written with `ON CONFLICT DO NOTHING`, so it can create a missing row but never overwrite a full one.
- Rows carry `is_complete`. Only a response from the expansions endpoint sets it.

**A missing `code` or `nameEn` is filled from the stored expansion** *(amendment 2, A5)*. Scrydex documents neither on the expansion inside a card, but sends both, and the mapper takes them from there *(amendment 7, A3)*. What follows is for an expansion without them. When the app reads a card from the catalog or writes a snapshot, it takes a null one from that card's `expansions` row if there is one. Refreshing a snapshot never replaces a known value with null, so a refresh after a catalog wipe cannot lose it. The snapshot then carries the code that deck text export needs offline. If the code is still unknown, export writes the expansion id, as design 0006 already does for Japanese cards.

**Expansion extras** *(amendment 2, A6)*. The wire type's `attributes` object is stored unchanged in `expansions.attributes`. The domain `Expansion` does not expose it. The first game that reads an extra (probably Magic's `block`) adds a typed property then, over JSON already stored.

**Gundam has no documented expansions endpoint.** It has one: 28 expansions on 2027-01-02, so nothing has to be built from the summaries on cards *(amendment 7, A11)*.

### 9. Deck rules and game definitions

```kotlin
interface GameDefinition {
  val game: Game
  val capabilities: GameCapabilities   // expansions endpoint, languages, graded prices, legality data
  val formats: List<DeckFormat>
  val boards: List<DeckBoard>
  val rules: Set<Rule>
  val filterPresentation: Map<String, FilterPresentation>   // by field id from 0002's search schema
  // amendment 1, A4: plus presentation data, specified in design 0006 (deck sections and counters,
  // expansion groups, related-card queries, pickers). All plain data; no Compose.
}

interface Rule {
  val name: String
  fun check(deck: DeckContents): Validation   // game, format, cards by board
}
```

Definitions are contributed into a `Map<Game, GameDefinition>` through DI. Features ask the definition instead of branching on the game.

**Amendment 1, A4.** `Validation` carries structured issues, not finished sentences: shared cases (`DeckSize`, `CopyLimit`, `Unchecked`) that shared UI words, and `GameSpecific(code, args)` that the game's `ui` module words, each with the cards concerned. `DeckBoard` has an id (stored in `deck_cards.board`), a kind (main, pinned, section), size limits and an optional picker id. The shapes are in design 0006, Appendix A.

- The six existing rules (size, duplicates, basic, ACE SPEC, Radiant, Prism Star) become the Pokémon set, reading canonical values from `CardAttributes.Pokemon`.
- **Basic** *(amendment 7, A4 and A5)*. A Pokémon is a Basic if its subtypes have `Basic` or `Baby`. One with no subtypes is unchecked.
- **A card with `Unreadable` attributes** is reported as `Unchecked` with the reason `Incomplete`, like a card marked `canonicalIncomplete`. It counts towards the deck's size *(amendment 3, A1)*.
- **Legality** is `Map<String, Legality>` on the card, keyed by format name. `@JvmInline value class Legality(val value: String)` holds the upstream string as delivered *(amendment 2, E3)*. Only the game's rules interpret it, and a value they do not know is never treated as legal. *(Amendment 7, A6.)* Scrydex sends a list, and the mapper turns it into the map with the format's name in lower case, so that it matches `DeckFormat.id`. #565 builds the rule that reads it ([Q2](#amendment-7-q2)).

  | Measured | |
  |---|---|
  | Shape | Pokémon and Lorcana: `{format, status}`. Magic: `{format, legality}`. Gundam, One Piece, Riftbound: none |
  | Pokémon formats and values | `Standard`, `Expanded`, `Unlimited`, `Gym Leader Challenge`; `Legal` and `Not Legal` |
  | Basic Energy | `Not Legal` in Standard for `sve-1` to `sve-8`, which may always be used. Nearly every deck would fail |
  | Bans | None seen. Four cards believed to be banned in Expanded are `Legal`. That belief is from memory and was not checked against the official list |
  | Japanese prints | Regulation mark G is `Not Legal` in Standard on the 101 English cards seen with it, all of `sv3`, and `Legal` on the 100 Japanese ones, all of `sv3_ja`. Old Japanese promos are `Legal` in Standard and `Not Legal` in Expanded |
  | Search | Not searchable |

- **The format rule** *(amendment 7, A6)*. It uses Scrydex's statuses, and `hasLegalityData` becomes true for Pokémon with it (#565). `Legal` passes and `Not Legal` breaks the rule. A card with no status for the format, or another value, is unchecked.
  - **Basic Energy is always legal,** whatever its status. It is an Energy with the subtype `Basic`, which the mapper completes (section 3).
  - **Caveat: bans may be missing.** A banned card can pass, and a note tells the user so.
  - **Caveat: the languages differ.** With the statuses as they are, a Japanese card with mark G passes in Standard and its English print does not. How Japanese prints are checked is open.
  - **Caveat: some format tags will be wrong,** for both reasons.
  - **Legality cannot be a search filter in direct mode,** because Scrydex cannot search it.

- **Where legality data is missing**, the app validates construction rules only (deck size, copy limits, required card types) and says so in the UI. This is the maintainer's decision for Magic. `GameCapabilities.hasLegalityData` drives the note.
- **Evolution grouping** in the deck builder uses `evolves_from` among the cards already in the deck. It makes no network calls. Card detail shows what a card evolves from. **"Evolves into" is dropped** (decided): Scrydex has no such field and no lookup replaces it.

### 10. Where things live

| Module | Contents |
|---|---|
| `:core` | `Game`, `CardKey`, `Card`, `CardAttributes`, `CardVariant`, `Price`, `Expansion`, `Deck`, `DeckContents`, `BoosterPack`, `Legality` |
| `:games:api` | `GameDefinition`, `GameCapabilities`, `Rule`, `FilterPresentation`, `DeckFormat`, `DeckBoard`, `Validation` *(amendment 2, E8)*, `ValidationIssue` and the presentation data types. No Compose. Depends on `:core` and `:backend:contract` (for `CardQuery` and `Clause`) *(amendment 1, A5)*. |
| `:games:pokemon:impl` (later `:games:lorcana:impl`, ...) | that game's definition, rules, filter presentation and presentation data. No Compose. Depends on `:games:api`. |
| `:games:public-ui` | the Compose contract a game implements (`GameUi`), specified in design 0006. Depends on `:games:api` and `:common:compose`. |
| `:games:pokemon:ui` | that game's symbols, attributes block and strings. Depends on `:games:public-ui` and its own `impl`. |
| `:backend:contract` (design 0002) | wire types, `CardQuery`, each game's search schema with bundled option lists |
| `:data:network:api`, `:impl`, `:direct`, `:test` (design 0002) | `CatalogApi` and its backend, direct-mode and fake implementations |
| `:data:db:catalog` | the catalog database, adapters, DAOs, drivers (`AppScope`) |
| `:data:db:user` | the user database, adapters, DAOs, drivers (`UserScope`) |
| `:data:db:mapping` | wire type to DB to domain mappers |
| `:features:cards`, `:features:expansions`, `:features:decks`, ... | repositories, Store wiring, paging in `impl`; depend on `:games:api`, never on a game module |

This removes the inversion the review found: `:core` no longer refers to `Rule`, and no feature `api` module is needed by `:core`.

Only the `:games:pokemon` group is created in Phase 3. Other games' groups arrive with their games. A game is a group of two modules, as a feature is a group, by maintainer decision *(amendment 1, A5)*; where this document says "one module per game" or `:games:pokemon`, read the group.

**Two ways to reach the data, one interface.** Mobile builds call the backend. Desktop calls Scrydex directly with a key the user enters, and does not ship until that mode is complete. Both sit behind `CatalogApi` and return the same wire types, because direct mode uses the same mapper the backend does (design 0002). The app's mappers therefore have one input shape. There are four shapes in all (Scrydex DTO, wire type, database row, domain) and the app owns the last two and the mapping into them.

`core.model` is declared stable for Compose through the stability configuration file, as in Campfire.

## Alternatives considered

**A. Per-game tables and a sealed card hierarchy.** Typed columns per game give SQL filtering. Rejected because every new game and every upstream field is a migration plus new queries, and no query needs those columns while search is online.

**B. Generic attributes (`card_attributes(card_key, name, value)`).** No migrations ever. Rejected because nested data (attacks, Magic faces) does not fit name/value pairs, every read becomes a reassembly, and the domain loses its types.

**C. One database, user tables with no foreign key into catalog tables.** The review recommended this: it is structurally cascade-proof, keeps SQL joins and needs no snapshots. It is the simpler design, and it was put to the maintainer, who kept two databases. What two databases buy in exchange for the snapshot machinery: the catalog needs no migrations at all (a version bump replaces the file), "clear cache" is deleting a file, the migration-guarded surface is only the user tables, and the user database is a self-contained, per-session unit that already holds everything a deck needs, which is the shape a later sync wants.

**D. Composite `(game, language, id)` keys.** Avoids the encoded key. Rejected because every join table and foreign key gains two columns.

**E. Thin stubs (the first draft).** Rejected after review: decks could not validate, group or filter without the catalog.

**F. Old and new models side by side, feature by feature (the first draft's rollout).** Rejected by maintainer decision and by the code: the old user tables hold foreign keys to the old `cards` table, so features cannot move one at a time.

## Open questions

**For the maintainer:** none. Both questions from the previous revision are answered: "evolves into" is dropped, and a new user starts in English with Japanese switched on per game.

Decided and no longer open: two databases and Japanese in the first release (both reconfirmed 2026-12-29), module per game, Magic legality, boards, offline search, collection granularity, hard cut-over, buy links, on-demand validation, bundled filter options.

**To verify with a live Scrydex key**

*(Amendment 7, A11.)* Answered on 2027-01-02, in `docs/research/scrydex-live-verification.md` (PR #646), except item 3 (only English data was found for the other games), item 18 and the currency of graded prices in item 4 (Starter returns neither trends nor graded prices). The list is kept as it was asked.

1. Whether `legalities` is present on Pokémon cards and on any other game, its shape, and every value that occurs, with its casing.
2. Response casing: search envelopes show `pageSize`/`totalCount` while fields are snake_case.
3. Whether ids are unique across languages for the five non-Pokémon games, and how language is scoped for them.
4. For Japanese Pokémon cards: which fields `translation.en` covers and how often it is missing; whether English filter values match Japanese cards or need `translation.en.*` fields; the currency of graded prices.
5. Whether `q=id:(a OR b ...)` works, and its practical length limit (it backs direct mode's batch calls; see design 0002).
6. Whether Gundam has a working expansions endpoint.
7. For One Piece: whether `/expansions/<id>/cards` returns reprinted cards, and how variants map to printings.
8. The variant names that occur per game.
9. Whether stats such as `hp` are always strings, and which non-numeric values occur.
10. `orderBy` on nested fields (today `-set.releaseDate`), and range queries on string fields such as `attacks.damage`.
11. Undocumented fields seen in examples (Lorcana `ink_type` and `cost`, Gundam `block`, Magic `variants[].border_color`).
12. Maximum `page_size` per game.
13. Which raw conditions and grading companies occur in prices, to seed the collection refinement choices.
14. *(Amendment 2.)* Whether each list in `translation.en` (attacks, abilities, rules) always has the length and order of the printed list, and how often it does not. Whether a missing text is absent, null or blank. The documented sample has one attack and no abilities or rules.
15. *(Amendment 2.)* Whether `translation.en` ever has `abilities`, `rules`, `flavor_text`, `resistances`, `ancient_trait` and `evolves_from`. The documented sample shows none of them.
16. *(Amendment 2.)* Which canonical values stay unknown after the translation and the fallback table, counted per field. This decides how large the table has to be.
17. *(Amendment 2.)* Whether the expansion inside a card carries `code` or `translation`. The docs list neither.
18. *(Amendment 2.)* Which `trends` windows occur, and whether a window or a number in it can be missing.
19. *(Amendment 2.)* Whether a response with `include=prices` gives every variant a `prices` list, including variants with no price. If a variant's list can be absent there, the mapper must treat it as empty.

## Rollout

This document changes nothing by itself. Nothing here starts before approval.

**Constraints.**

- Old and new `Card` cannot share the package `app.deckbox.core.model`.
- The old `deck_card_join`, `collection` and `favorites` tables hold foreign keys to the old `cards` table.
- pokemontcg.io keys stop working on **2027-03-01**. `modern` is unreleased (version code 1), so the date affects development builds, not users: after it, the old data layer returns nothing.

**Decided: build the new data layer as unused modules, then switch every feature in one change.** The app is planned as a re-release, so no old format or data is preserved.

1. **During Phase 1:** no model changes. `UserScope` is added with the Metro migration. Phase 1's known-behaviour test for the collection cascade stays as documentation of the old hazard.
2. **Phase 3, build (small PRs, app behaviour unchanged):** new types go in new packages (`app.deckbox.core.cards`, `.decks`, `.games`), so they compile next to the old ones without being used by them. Add `:games:api`, `:games:pokemon`, both databases with their drivers, the mappers from wire types, and repositories over `CatalogApi`. Design 0002's contract, Scrydex module and direct mode are built first, so this layer has real data on desktop and in debug builds before the server exists. No feature or screen depends on any of it yet. Required tests:
   - upserting a card leaves user data intact;
   - deleting the catalog file leaves every deck readable, valid and filterable;
   - foreign-key behaviour on each driver;
   - upsert round-trips;
   - JSON lists with commas and quotes;
   - an undecodable catalog row is a miss, and an undecodable snapshot falls back to its columns;
   - a Japanese card maps to canonical English values, including the missing-translation paths;
   - collection entries: quick add, refining to a condition, refining to a grade, and sums per variant.
3. **Phase 3, fixtures:** record response fixtures per game and language from the live API, decode them in tests, and resolve the verification list. The recordings stay outside the repository until Scrydex answers *(amendment 7)*. Update this document where the API differs.
4. **Phase 3, switch-over (one change):** move every feature to the new model and, in the same change, delete the old model, the old schema and price types, the pokemontcg.io client, the `rarities` and `subtypes` stores, and the purchase buttons. The old `deckbox.db` file is neither opened nor deleted *(amendment 6, E1)*. There is no period in which old and new `Card` are both in use. Target: merged before 2027-03-01. If Phase 1 runs past that date, development builds have no card data until the switch-over lands; nothing else is affected.
5. **Phase 4:** add Lorcana and Magic as attribute classes, game modules, rules and filter lists. No schema change is expected; needing one would mean this design missed something.

## Appendix A: per-game attributes

Field names follow Scrydex's documented card fields. Types are sketches.

**How the mapper reads Pokémon's fields** *(amendment 7, A7)*

| Field | Received | Read as |
|---|---|---|
| `number` | A string. Null on some Pocket cards and old promos. In old Japanese expansions, seen only on Charizard, it is the Pokédex number | If null, the part of the card's id after the expansion's id and a hyphen, so `Card.number` is never null. It is not unique: cards are ordered by `sortOrder` and never looked up by it |
| `evolves_from` | A list, or a string on some Pocket cards | Either; a string is a list of one |
| `hp` | Digits in a string, or null | `Stat` |
| `converted_retreat_cost` | A number or null. On free-retreat cards null in English, 0 or null in Japanese | `Stat`. On a Pokémon with HP and an empty `retreat_cost`, null is 0 |
| Stats of other games | Strings or numbers | Either |

```kotlin
@Serializable @SerialName("pokemon") data class Pokemon(
  // Canonical English values; rules, filters and icons read these. A null element is an unknown value (section 3).
  val supertype: String?,
  val subtypes: List<String?>,
  val types: List<String?>,
  val hp: Stat?,
  val level: String?,
  val evolvesFrom: List<String?>,
  val ancientTrait: Ability?,
  val abilities: List<Ability>,           // type, name, text (native)
  val attacks: List<Attack>,              // cost (canonical), convertedEnergyCost, name, text, damage
  val weaknesses: List<TypeEffect>,
  val resistances: List<TypeEffect>,
  val retreatCost: List<String?>,
  val convertedRetreatCost: Stat?,
  val nationalPokedexNumbers: List<Int>,
  val flavorText: String?,
  val regulationMark: String?,
  val native: PokemonNativeText? = null,       // the canonical values as printed; null for English cards
  val translation: PokemonTranslation? = null, // English texts, where provided; null when there are none
  val canonicalIncomplete: Boolean = false,    // copied from CardDto (amendment 3, E1)
) : CardAttributes {
  @Serializable data class Ability(val type: String?, val name: String, val text: String?)
  @Serializable data class Attack(
    val cost: List<String?>, val convertedEnergyCost: Int?,
    val name: String, val text: String?, val damage: String?,
  )
  @Serializable data class TypeEffect(val type: String?, val value: String?)
}

// Amendment 2, A3 and E2. As printed. The mapper gives each list the length and order of its canonical list.
// A reader ignores a list of any other length, empty included, and shows the canonical values (amendment 3, E3).
@Serializable data class PokemonNativeText(
  val supertype: String? = null,
  val subtypes: List<String> = emptyList(),
  val types: List<String> = emptyList(),
  val weaknessTypes: List<String?> = emptyList(),
  val resistanceTypes: List<String?> = emptyList(),
  val retreatCost: List<String> = emptyList(),
  val attackCosts: List<List<String>> = emptyList(),   // one list per attack
  val evolvesFrom: List<String> = emptyList(),
  val rarity: String? = null,                          // the canonical value is Card.rarity
)

// Amendment 2, A2. English texts. Each list is empty, or has the length and order of the printed list.
@Serializable data class PokemonTranslation(
  val abilities: List<TranslatedText?> = emptyList(),
  val attacks: List<TranslatedText?> = emptyList(),
  val rules: List<String?> = emptyList(),              // lines up with Card.rules
  val ancientTrait: TranslatedText? = null,
  val flavorText: String? = null,
)
@Serializable data class TranslatedText(
  val name: String? = null,                            // null: show the printed one
  val text: String? = null,
  val type: String? = null,                            // abilities only
)

@Serializable @SerialName("magicthegathering") data class Magic(
  val typeLine: String?,
  val supertypes: List<String>, val types: List<String>, val subtypes: List<String>,
  val manaCost: String?, val manaValue: Double?,
  val colors: List<String>, val colorIdentity: List<String>, val colorIndicator: List<String>,
  val power: Stat?, val toughness: Stat?, val loyalty: Stat?,
  val keywords: List<String>,
  val layout: String?,
  val faces: List<MagicFace>,
  val rulings: List<Ruling>,
  val flavorName: String?, val flavorText: String?,
  val isOnlineOnly: Boolean = false,
) : CardAttributes

@Serializable @SerialName("lorcana") data class Lorcana(
  val version: String?,
  val supertype: String?, val subtypes: List<String>,
  val inkTypes: List<String>,
  val cost: Stat?,                         // seen in examples, not in the field list
  val strength: Stat?, val willpower: Stat?, val loreValue: Stat?,
  val keywords: List<NamedText>, val abilities: List<NamedText>,
  val source: String?,
) : CardAttributes

@Serializable @SerialName("gundam") data class Gundam(
  val type: String?, val level: Stat?, val cost: Stat?, val convertedCost: Int?,
  val colors: List<String>, val zones: List<String>, val traits: List<String>,
  val effects: List<TimedEffect>,
  val link: String?, val attackPoints: Stat?, val hitPoints: Stat?,
) : CardAttributes

@Serializable @SerialName("onepiece") data class OnePiece(
  val type: String?, val cost: Stat?, val power: Stat?, val attribute: String?,
  val colors: List<String>, val subtypes: List<String>, val tags: List<String>,
  val printings: List<String>,
) : CardAttributes

@Serializable @SerialName("riftbound") data class Riftbound(
  val type: String?, val domain: String?,
) : CardAttributes

@Serializable data class Stat(val raw: String, val value: Int?)

@Serializable data class VariantAttributes(
  val printings: List<String> = emptyList(),   // One Piece
  val borderColor: String? = null,             // Magic
)
```

## Appendix B: schema sketches

**CatalogDatabase** (file `catalog-v<N>.db`; no migrations)

```sql
CREATE TABLE expansions (
  key TEXT AS ExpansionKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  id TEXT NOT NULL,
  name TEXT NOT NULL,
  name_en TEXT,
  code TEXT,
  series TEXT,
  type TEXT,
  total INTEGER,
  printed_total INTEGER,
  release_date TEXT AS LocalDate,
  logo TEXT,
  symbol TEXT,
  is_online_only INTEGER AS Boolean NOT NULL DEFAULT 0,
  attributes TEXT NOT NULL DEFAULT '{}',   -- JSON extras as received (Magic block, parent_id, flags); section 8
  is_complete INTEGER AS Boolean NOT NULL DEFAULT 0,
  fetched_at INTEGER NOT NULL
);
CREATE INDEX expansions_game ON expansions(game, language, release_date);

CREATE TABLE expansion_sync (
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  fetched_at INTEGER NOT NULL,
  PRIMARY KEY (game, language)
);

CREATE TABLE cards (
  key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  id TEXT NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,
  name TEXT NOT NULL,
  name_en TEXT,
  number TEXT NOT NULL,
  printed_number TEXT,
  sort_order INTEGER,
  rarity TEXT,
  rarity_code TEXT,
  artist TEXT,
  images TEXT AS List<CardImage> NOT NULL,
  rules TEXT AS List<String> NOT NULL,
  legalities TEXT AS Map<String, Legality> NOT NULL,
  attributes TEXT AS CardAttributes NOT NULL,
  headline_price REAL,
  headline_currency TEXT,
  fetched_at INTEGER NOT NULL
);

upsert:
INSERT INTO cards VALUES ?
ON CONFLICT(key) DO UPDATE SET
  name = excluded.name, name_en = excluded.name_en, /* every column */ fetched_at = excluded.fetched_at;

CREATE TABLE card_variants (
  card_key TEXT AS CardKey NOT NULL REFERENCES cards(key) ON DELETE CASCADE,
  name TEXT NOT NULL,
  position INTEGER NOT NULL,
  images TEXT AS List<CardImage> NOT NULL,
  attributes TEXT AS VariantAttributes NOT NULL,
  raw_prices TEXT AS List<Price.Raw>,       -- JSON; NULL until a response includes raw prices
  graded_prices TEXT AS List<Price.Graded>, -- JSON; NULL until a response includes graded prices
  prices_fetched_at INTEGER,                -- pricesFetchedAt from the response body
  prices_refresh_not_before INTEGER,        -- nextPriceRefreshNotBefore from the response body (amendment 3, A2)
  PRIMARY KEY (card_key, name)
);

CREATE TABLE result_pages (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  request TEXT NOT NULL,
  page INTEGER NOT NULL,
  count INTEGER NOT NULL,
  total_count INTEGER NOT NULL,
  next_page INTEGER,
  fetched_at INTEGER NOT NULL,
  UNIQUE (game, language, request, page)
);

CREATE TABLE result_page_cards (
  page_id INTEGER NOT NULL REFERENCES result_pages(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL,
  position INTEGER NOT NULL,
  PRIMARY KEY (page_id, card_key)
);
```

**UserDatabase** (file `user-<sessionId>.db`; `user_cards` is shown in section 5.2; numbered migrations from version 1)

```sql
CREATE TABLE decks (
  id TEXT NOT NULL PRIMARY KEY,            -- UUID
  game TEXT AS Game NOT NULL,
  name TEXT,
  description TEXT,
  tags TEXT AS Set<String> NOT NULL,       -- JSON
  format TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER
);

CREATE TABLE deck_cards (
  id TEXT NOT NULL PRIMARY KEY,
  deck_id TEXT NOT NULL REFERENCES decks(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL REFERENCES user_cards(card_key) ON DELETE RESTRICT,
  board TEXT NOT NULL DEFAULT 'main',
  count INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER,
  UNIQUE (deck_id, card_key, board)
);

CREATE TABLE collection_entries (
  id TEXT NOT NULL PRIMARY KEY,
  card_key TEXT AS CardKey NOT NULL REFERENCES user_cards(card_key) ON DELETE RESTRICT,
  variant TEXT NOT NULL,
  condition TEXT,                          -- optional: NM, LP, MP, HP, DM
  grade_company TEXT,                      -- optional: PSA, CGC, BGS, ...
  grade TEXT,                              -- optional; set together with grade_company
  count INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER,
  CHECK ((grade_company IS NULL) = (grade IS NULL)),
  CHECK (grade IS NULL OR condition IS NULL)
);
CREATE UNIQUE INDEX collection_entries_identity ON collection_entries(
  card_key, variant, ifnull(condition, ''), ifnull(grade_company, ''), ifnull(grade, '')
);

CREATE TABLE favorites (
  card_key TEXT AS CardKey NOT NULL PRIMARY KEY REFERENCES user_cards(card_key) ON DELETE RESTRICT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER
);

CREATE TABLE booster_packs (
  id TEXT NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  name TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER
);

CREATE TABLE booster_pack_cards (
  id TEXT NOT NULL PRIMARY KEY,
  booster_pack_id TEXT NOT NULL REFERENCES booster_packs(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL REFERENCES user_cards(card_key) ON DELETE RESTRICT,
  count INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  deleted_at INTEGER,
  UNIQUE (booster_pack_id, card_key)
);

-- Amendment 5, A2. At most one row: the rows above are deleted, and the later steps of "Delete my data" are not done.
CREATE TABLE pending_erase (
  id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
  resumed INTEGER AS Boolean NOT NULL DEFAULT 0   -- set before the steps are repeated at an app start
);
```

## Appendix C: what happens to today's types and tables

| Today | Becomes |
|---|---|
| `Card` with Pokémon properties | `Card` core + `CardAttributes.Pokemon` |
| `Card.Variant` enum | `CardVariant.name` (string) |
| `Card.TcgPlayer`, `Card.CardMarket`, `tcgPlayerPrices`, `cardMarketPrices` | `Price.Raw` / `Price.Graded`, stored per variant |
| `Card.Image(small, large)` | `List<CardImage>` with type and three sizes |
| `Type`, `SuperType` enums | strings in `CardAttributes.Pokemon`; known values mapped in UI |
| `Legalities` (three fields) | `Map<String, Legality>` |
| `Expansion.ptcgoCode` | `Expansion.code` |
| `CollectionCount` (five fields), `collection` | rows in `collection_entries` |
| `abilities`, `attacks` tables | inside the `attributes` JSON |
| `rarities`, `subtypes` tables and their stores | option lists bundled in the search schema (design 0002) |
| `RemoteKey`, `RemoteKeyCardJoin` | `result_pages`, `result_page_cards` with game, language, position, timestamp |
| `SearchFilter` fixed fields, hand-built `CardQuery` | field-keyed filter; structured `CardQuery` from `:backend:contract` |
| Per-deck legality by SQL join (`Deck.sq`) | computed on demand from card snapshots |
| `tournaments`, `participants`, `deck_lists*` | removed with the parked tournaments feature |

**Removed, with no Scrydex equivalent:**

- TCGPlayer and Cardmarket URLs, buy links and the purchase buttons (decided).
- `Expansion.legalities` and `Expansion.updatedAt`.
- `Card.evolvesTo` and the `evolvesTo` search filter.
- The pokemontcg.io `/rarities` and `/subtypes` lists.

## Appendix D: responses to the review's "should consider" items

| Item | Response |
|---|---|
| Collection key and granularity | Changed. `collection_entries` has a UUID id and optional condition and grade, by maintainer decision; unrecognised variants are kept (section 5.3). |
| Price row volume | Changed. Prices are JSON per variant with a denormalised headline price; every list route carries raw prices and no graded prices, per 0002 (section 6). |
| Upsert needs a dialect | Changed. A 3.24+ dialect is required and every upsert has a full round-trip test (section 5.4). |
| Expansion upsert from card payloads | Changed. Partial summaries insert only when the row is missing (section 8). |
| Scope: six game modules, boards | Kept, by maintainer decision (module per game, boards now). Only `:games:pokemon` is created in Phase 3, and `GameCapabilities` holds only flags that something reads. |
| Query model gaps | Changed. The query model moved to design 0002 (`CardQuery` in `:backend:contract`), which owns its semantics and its verify list; hand-built query strings, with the `attack.*` field-name bug, are gone (section 7). |
| Evolution by search | Changed. Grouping uses `evolves_from` within the deck only; "evolves into" is dropped by maintainer decision (section 9). |
| Rollout problems | Changed. New packages, unused modules first, one switch-over, the 2027-03-01 date, deletion of the old database file (Rollout). |
| Losses not listed | Changed. Listed in Appendix C. |
| Legality fallback | Changed. `regulation_mark` is named as the fallback (section 9). |
| Section 2 wording on languages | Changed. What is undocumented is id uniqueness and URL scoping, not the language fields (section 1). |
