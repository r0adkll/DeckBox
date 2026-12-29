# Design 0001: Multi-game card model and schema

- **Status:** Draft, revised after design review, awaiting maintainer approval
- **Tracking issue:** #388
- **Related:** 0002 Scrydex access and backend (PR #390)

## Changes since review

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
| 1. Two databases: cost understated | Two databases stay, by maintainer decision. Stubs are replaced by full **card snapshots** in the user database, so decks validate, group, filter and show legality with the catalog absent. Snapshot lifecycle, a stored validation summary on decks, a versioned disposable catalog file and file-backed desktop drivers are specified (section 5). What still needs the catalog is stated plainly: prices. |
| 2. Foreign keys per platform | Foreign keys are enabled on Android, iOS and desktop for both databases, with a test per driver (section 5.4). |
| 3. Variants cannot hold variant data | `card_variants` gains an `attributes` JSON column. Expansion browsing reads the expansion's result list, not `cards.expansion_key`, which makes One Piece reprint sets correct. The remaining One Piece limit is named (section 4). |
| 4. Japanese Pokémon | Designed in full: language in the key and in cache keys, canonical English fields for rules, filters and icons, native text for display, expansion translations, one language per search, per-currency prices, and defined behaviour when a translation is missing (section 3). |
| 5. Filter options have no upstream | Closed vocabularies are bundled per game; open ones are a bundled seed merged with values observed while ingesting cards. The `evolvesTo` filter is dropped and listed as a loss (section 7). |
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

Facts about Scrydex come from its public docs, read on 2026-12-29 without a live key. Anything marked *(unverified)* is inferred from examples or inconsistent in the docs.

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
data class Card(
  val key: CardKey,
  val game: Game,
  val language: String,
  val name: String,              // as printed, in the card's language
  val nameEn: String?,           // canonical English name; equals name for English cards
  val number: String,
  val printedNumber: String?,
  val rarity: String?,
  val rarityCode: String?,
  val artist: String?,
  val rules: List<String>,
  val images: List<CardImage>,   // type (front/back), small, medium, large
  val expansion: ExpansionSummary,
  val legalities: Map<String, Legality>,   // open keys; empty when the API gives none
  val variants: List<CardVariant>,
  val attributes: CardAttributes,
)

@Serializable sealed interface CardAttributes {
  @Serializable @SerialName("pokemon") data class Pokemon(/* Appendix A */) : CardAttributes
  @Serializable @SerialName("magicthegathering") data class Magic(/* ... */) : CardAttributes
  // Lorcana, Gundam, OnePiece, Riftbound
}
```

- **Stats are strings in Scrydex** (`hp`, `power`, `cost`), because values like `*` occur. The domain keeps both: `Stat(raw: String, value: Int?)`.
- **Enumerations become open.** Pokémon `types` and `supertype` are strings with known values recognised by the UI, so a new value from the API does not fail to decode.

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

- **The catalog is a cache of API responses.** The app reads cards by key and by cached result page. Filtering by HP or mana value is done by Scrydex (online search is a maintainer decision), so columns for game-specific fields would never be queried.
- **A new game is a new Kotlin class, not a migration.** That is goal 2.
- **All list columns become JSON**, which removes the comma-splitting bug.

What it costs:

- **No SQL filtering on game-specific fields.** Filtering the cards inside a deck or an expansion happens in Kotlin over decoded cards. Those lists are small.
- **Stored JSON must stay decodable.** Section 2.3 defines how.

#### 2.3 JSON compatibility

The stored format is the `@Serializable` domain class, so a change to a Kotlin class can make stored rows undecodable without any SQLDelight schema change. The rules:

1. **Discriminator.** `CardAttributes` is serialised polymorphically with class discriminator `"game"`. The column adapter is an ordinary `ColumnAdapter<CardAttributes, String>` over that polymorphic serializer, so it needs no other column. The mapper asserts that the decoded type matches the row's `game`.
2. **New properties need defaults.** A property added to an attributes class must be nullable or have a default, so old rows still decode. Decoding ignores unknown keys.
3. **Catalog content version.** A constant `CATALOG_CONTENT_VERSION` is part of the catalog database's file name (section 5.1). It is bumped for any catalog schema change, any incompatible class change, and whenever the app starts using an upstream field that existing rows lack. A bump means a new empty file; everything refetches on demand.
4. **Decode failure is a cache miss.** If a row fails to decode anyway, the reader returns "absent", the row is refetched, and the failure is logged. This is Campfire's `BookInfoStore.decode` behaviour. Nothing crashes on a bad row.
5. **Card rows go stale.** A card row older than 30 days is refreshed the next time its expansion page or a bulk request (section 8) is fetched. Metadata changes rarely; the window is long on purpose and matches 0002.

Snapshots in the user database use the same JSON and follow rules 1, 2 and 4, with their own fallback (section 5.2).

### 3. Languages (Japanese Pokémon in the first release)

Scrydex returns Japanese Pokémon cards with `name`, `supertype`, `subtypes` and `types` in Japanese, and English under `translation.en`. Translation coverage is described as work in progress. The unscoped endpoint returns mixed languages; `/pokemon/v1/en/...` and `/pokemon/v1/ja/...` scope by language.

**Canonical and native values.**

| Value | Canonical (English) | Native |
|---|---|---|
| Name | `Card.nameEn` | `Card.name` |
| Supertype, subtypes, types, weakness and resistance types, retreat cost | the fields on `CardAttributes.Pokemon` | `CardAttributes.Pokemon.native` |
| Attack and ability names and text, rules, flavour text | `translation` fields, where present | the main fields |

- **Rules, filters, icons and grouping read canonical values only.** The duplicate rule groups by `nameEn`, so an English and a Japanese print of the same card count together. Type icons, the Basic check and in-deck filters compare English values.
- **Display reads native values**, with the English shown alongside or on a toggle where a translation exists. That presentation is a UX decision outside this document; the model carries both.
- **For English cards** canonical and native are the same and `native` is null.

**When a translation is missing.**

1. The mapper first uses `translation.en`.
2. For the closed vocabularies (supertype, energy types, the common subtypes), it falls back to a small Japanese-to-English table bundled in `:games:pokemon`.
3. If a canonical value is still unknown, it is left null and the card is marked `canonicalIncomplete`. Deck validation reports such a card as "could not be checked" instead of passing or failing it. It still displays, counts and prices normally.
4. A missing `nameEn` makes the duplicate rule group by native name for that card.

**Search scope.** A search runs in one language. The query carries a language, the request uses the language-scoped path, and the language is part of the cached query's key. The default comes from a per-game language setting, and the search screen can switch scope. Mixed-language result lists are not offered in the first release, because sort order and filter values differ by language. Whether English filter values (`types:fire`) match Japanese cards, or need `translation.en.types`, must be checked with a live key.

**Expansions.** `expansions` has `language`, `name` and `name_en` (from `translation.en.name`). The expansion list is fetched and cached per language.

**Decks and collections may mix languages.** Nothing in the user schema restricts a deck to one language.

**Currency.** Raw prices for Japanese cards are in JPY. Currency is stored per price and never converted in the data layer. Any total is a map of currency to amount, so a mixed deck's value is two subtotals. How those are presented is a pricing-UI decision.

**Other games.** `GameCapabilities.languages` lists what a game offers; it is `[en]` for the five other games until their language scoping is verified.

### 4. Variants, printings and expansion browsing

Scrydex models finishes and printings as `variants[]` on a card, with names such as `holofoil`, `reverseHolofoil`, `coldFoil`, `mangaAltArt`. There is no published list, so the name is an open string and the `Card.Variant` enum is removed.

```kotlin
data class CardVariant(
  val name: String,
  val images: List<CardImage>,
  val prices: List<Price>,
  val attributes: VariantAttributes,   // printings (One Piece), borderColor (Magic), future extras
)
```

`card_variants(card_key, name, position, images, attributes, prices, prices_fetched_at)`, primary key `(card_key, name)`. `attributes` is a JSON column decoded leniently into one class with optional fields, so a new per-variant field needs no migration.

**Expansion browsing never filters on `cards.expansion_key`.** The cards of an expansion are the stored result list of that expansion's request (section 8), in the order the API returned them. This matters for One Piece, where a card's `expansion` is its debut set and reprint sets are found with `q=printings:<code>`. `GameDefinition` supplies the request used to list an expansion's cards, so One Piece can use the printings query.

**Known limit, One Piece.** Collection progress per expansion is computed in the user database from each snapshot's debut expansion and its `printings` list. Whether a reprint-set count should include every reprinted card, and which variant belongs to which set, depends on data that needs a live key. This is deferred to One Piece's own review in Phase 4 and does not affect the schema: `printings` is already stored on the snapshot and on variants.

### 5. Two databases

| | `CatalogDatabase` | `UserDatabase` |
|---|---|---|
| Holds | expansions, cards, variants with prices, result pages, filter options, sync timestamps | decks, deck cards, collection entries, favorites, booster packs, card snapshots |
| Source | Scrydex; can always be refetched | the user; cannot be recreated |
| DI scope | `AppScope` | `UserScope` |
| On change | new file, old file deleted | numbered migrations, verified, guarded by Danger |
| Wipe | safe at any time | never |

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
  snapshot TEXT NOT NULL,          -- JSON: the Card without prices
  snapshot_version INTEGER NOT NULL,
  refreshed_at INTEGER NOT NULL
);
```

- **Written** when a card is first added to a deck, collection, pack or favorites, in the same transaction as that row.
- **Refreshed** whenever the repository stores a fresh copy of that card in the catalog. One statement updates the snapshot for keys that already exist in `user_cards`.
- **Decoded with a fallback.** If the snapshot JSON fails to decode after an app update, the row still renders from its plain columns (name, number, images, expansion), and the key is queued for a bulk refresh. A snapshot is never deleted because it failed to decode.
- **Garbage-collected, not cascaded.** User tables reference `user_cards` with `ON DELETE RESTRICT`. A maintenance query deletes snapshots that no deck card, collection entry, favorite or pack card references. It runs after rows are purged (section 5.5) and at most once per app start.
- **Size.** A snapshot is a few kilobytes. A user with 10,000 distinct cards stores tens of megabytes at the outside; typical use is far below that.

What each feature needs when the catalog is empty or wiped:

| Feature | Reads | Works with no catalog and no network |
|---|---|---|
| Deck list, thumbnails | `decks`, `deck_cards`, `user_cards` columns | Yes |
| Deck validation and legality tags | snapshots, plus the stored summary below | Yes |
| Evolution grouping, in-deck filtering and sorting | snapshots | Yes |
| Collection counts and progress per expansion | `collection_entries`, `user_cards` | Yes. The expansion's total comes from the catalog and shows as unknown until refetched. |
| Card detail for an owned or decked card | snapshot | Yes, without prices |
| Deck and collection value | catalog prices | **No.** Shown as unavailable until prices are refetched (section 6). |
| Browsing and search | catalog, network | No, by decision (online search). |

Opening a deck therefore costs no network requests and no Scrydex credits. This also answers the 0002 review's point that loading a 60-card deck by key would cost 60 credits: decks never load card by card (section 8).

**Stored validation summary.** The deck list shows legality per deck today through a SQL join. `decks.validation` stores a small JSON summary (formats the deck is legal in, failed rules, cards that could not be checked, computed-at time). It is recomputed when the deck's contents change and when a snapshot of one of its cards is refreshed. The deck list reads the summary and never loads cards.

#### 5.3 User tables

Full definitions are in Appendix B.

- `decks(id, game, name, description, tags, format, validation, ...)`
- `deck_cards(id, deck_id, card_key, board, count, ...)`, unique on `(deck_id, card_key, board)`. `board` is `main` for Pokémon and allows sideboards, commanders and leaders without a migration.
- `collection_entries(id, card_key, variant, condition, grade_company, grade, count, ...)`
- `favorites(card_key, ...)`
- `booster_packs`, `booster_pack_cards`: same shape as decks, with a game.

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

#### 5.5 Shaped for later sync

The backend is a Ktor server that may later hold accounts and synced decks. Sync is not designed here, but the user tables are shaped so it needs no restructuring:

- **Stable client-generated ids.** Every user row that can be synced has a UUID `id`. No autoincrement ids.
- **Timestamps.** `created_at` and `updated_at` on every user row.
- **Soft deletes.** `deleted_at` on decks, deck cards, collection entries, favorites and packs. Queries filter on `deleted_at IS NULL`. Without sync, a purge step hard-deletes soft-deleted rows at app start; with sync it would wait for acknowledgement.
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
```

- **Stored as one JSON list per variant** (`card_variants.prices`), not one row per price. The first draft had a `card_prices` table; the review pointed out that a 100-card page with prices could mean thousands of inserts, and that the pricing UI, which would shape those rows, is not designed yet. The catalog is disposable, so moving to rows later costs a version bump.
- **A headline price is denormalised onto `cards`** (`headline_price`, `headline_currency`): the near-mint raw market price of the first variant that has one. Grids and price sorting use it without decoding JSON.
- **Every numeric is nullable.** Scrydex omits `low` on some entries.
- **A card fetched without prices never clears stored prices.** Only a response that asked for prices writes them.
- **Prices arrive in bulk, not per card.** Per 0002, prices come with expansion-card pages (and possibly a bulk request, section 8). Each write records `prices_fetched_at` per variant.
- **Age comes from the backend.** The backend may serve a cached response, so the app cannot use its own clock. 0002 defines a response header carrying the upstream fetch time; the client passes it to the database as `prices_fetched_at`. In desktop direct mode the response time is used.
- **Stale after 24 hours from the upstream fetch time.** A stale price is still shown, with its date.
- **Deck and collection value** are computed in the repository from catalog prices for the relevant card keys, as a map of currency to amount, with a count of cards that have no price. After a catalog wipe they are unavailable until a refresh.

The TCGPlayer and Cardmarket tables and types are deleted. Scrydex does not expose marketplace names or purchase links, so buy links and the purchase buttons on deck and pack builders are removed (decided).

### 7. Search and filters

Search stays remote. The app builds a structured query, and one renderer turns it into Scrydex's `q` syntax.

```kotlin
data class CardQuery(
  val game: Game, val language: String,
  val text: TextMatch?, val clauses: List<Clause>, val orderBy: List<Order>,
)

sealed interface TextMatch {            // on name
  data class Contains(val value: String) : TextMatch   // name:*value*
  data class Prefix(val value: String) : TextMatch     // name:value*
  data class Exact(val value: String) : TextMatch      // !name:"value"
}

sealed interface Clause {
  data class AnyOf(val field: String, val values: Set<String>) : Clause
  data class Range(val field: String, val min: Bound?, val max: Bound?) : Clause   // Bound(value, inclusive)
  data class Equals(val field: String, val value: String, val exact: Boolean = false) : Clause
  data class Not(val clause: Clause) : Clause
}
```

- **One renderer, one place for escaping and quoting**, next to the network client and unit-tested against the documented syntax. Presenters no longer build query strings. Today's `appendRange` bug and the wrong `attack.*` field name (the field is `attacks.*`) go away with the hand-built code.
- **Filters are declared per game.** `GameDefinition.filters` lists `FilterField`s: kind (choice, multi-choice, range, text), the Scrydex field name, and its option source. The existing `FilterSpec` UI renders a field by kind.
- **Filter options.** Scrydex has no rarities or subtypes endpoints, unlike pokemontcg.io. Each field declares one of two sources:
  - *Bundled:* closed vocabularies (Pokémon supertypes and energy types, Magic colours) are static lists in the game's module.
  - *Observed:* open vocabularies (rarities, subtypes) start from a bundled seed list and are merged with values seen while ingesting cards, kept in a catalog table `filter_options(game, language, field, value)`. A newly printed rarity appears once any card with it has been loaded.
- **Pokémon's filters** reproduce today's, except `evolvesTo`: types, supertype, subtypes, rarity, expansion, HP, retreat cost, attack cost and damage, weaknesses, resistances, evolves from. Scrydex has no "evolves to" field, so that filter is dropped.
- **`SearchFilter`** becomes a set of selected values keyed by field. Its `matches(card)` function, for filtering already-loaded lists, is implemented per field kind against canonical values.
- **Page size is 100**, down from 250.

### 8. Loading, paging and freshness

**Result pages.** `result_pages(id, game, language, request, page, count, total_count, next_page, fetched_at)` and `result_page_cards(page_id, card_key, position)`. `request` is the canonical form of a search or an expansion-cards request. `position` is new: today's join table does not record order.

**Bulk loading, never one request per card.** When several cards must be fetched by key (snapshot refresh, pricing a deck, restoring a catalog after a wipe), the repository issues batched requests of up to 100 cards. Two candidate mechanisms exist and 0002 chooses between them: an id query (`q=id:(a OR b ...)`, whose support is *(unverified)*), or fetching the expansion pages that contain the cards, which are shared across users in the backend cache. The data layer exposes one call, `refresh(keys, withPrices)`, and hides which is used.

**Freshness windows.** These are the same numbers as 0002, which owns them:

| Data | Stale after | Measured from |
|---|---|---|
| Prices | 24 hours | upstream fetch time from the backend header |
| Expansion list, per game and language | 24 hours | app fetch time |
| Search result pages | 72 hours | app fetch time |
| Expansion-card pages (metadata) | 30 days | app fetch time |
| Card rows | 30 days | app fetch time |

A stale result set is refetched from page 1, as Campfire's paging does.

**Expansions are upserted.** Today they use `INSERT OR IGNORE`, so a changed total or logo never updates. Two guards apply:

- The expansion summary nested on a card is partial (no logo, symbol or code). It is written with `ON CONFLICT DO NOTHING`, so it can create a missing row but never overwrite a full one.
- Rows carry `is_complete`. Only a response from the expansions endpoint sets it.

**Gundam has no documented expansions endpoint.** If it does not exist, Gundam expansions are built from the summaries on cards *(unverified)*, and `GameCapabilities` records that.

### 9. Deck rules and game definitions

```kotlin
interface GameDefinition {
  val game: Game
  val capabilities: GameCapabilities   // expansions endpoint, languages, graded prices, legality data
  val formats: List<DeckFormat>
  val boards: List<DeckBoard>
  val rules: Set<Rule>
  val filters: List<FilterField>
  fun expansionCardsRequest(expansion: Expansion): CardQuery
}

interface Rule {
  val name: String
  fun check(deck: DeckContents): Validation   // game, format, cards by board
}
```

Definitions are contributed into a `Map<Game, GameDefinition>` through DI. Features ask the definition instead of branching on the game.

- The six existing rules (size, duplicates, basic, ACE SPEC, Radiant, Prism Star) become the Pokémon set, reading canonical values from `CardAttributes.Pokemon`.
- **Legality** is `Map<String, Legality>` on the card, keyed by format name. Scrydex's documented fields include no legalities for any game. For Pokémon the field probably exists, since `legalities.standard:banned` is a documented query *(unverified)*; if it does not, Standard can be approximated from `regulation_mark`.
- **Where legality data is missing**, the app validates construction rules only (deck size, copy limits, required card types) and says so in the UI. This is the maintainer's decision for Magic. `GameCapabilities.hasLegalityData` drives the note.
- **Evolution grouping** in the deck builder uses `evolves_from` among the cards already in the deck. It makes no network calls. The card-detail "evolves into" section becomes one cached search, run only when the user opens that section (open question 1).

### 10. Where things live

| Module | Contents |
|---|---|
| `:core` | `Game`, `CardKey`, `Card`, `CardAttributes`, `CardVariant`, `Price`, `Expansion`, `Deck`, `DeckContents`, `Legality`, `Validation` |
| `:games:api` | `GameDefinition`, `GameCapabilities`, `Rule`, `FilterField`, `DeckFormat`, `DeckBoard`. Depends only on `:core`. |
| `:games:pokemon` (later `:games:lorcana`, ...) | that game's definition, rules, filter list, bundled option lists, translation table. Depends on `:games:api`. |
| `:data:network:api` | Scrydex DTOs (snake_case, lenient), `CardQuery`, the catalog API interface, the endpoint configuration |
| `:data:network:impl` | Ktor client, `q` renderer |
| `:data:db:catalog` | the catalog database, adapters, DAOs, drivers (`AppScope`) |
| `:data:db:user` | the user database, adapters, DAOs, drivers (`UserScope`) |
| `:data:db:mapping` | DTO to DB to domain mappers |
| `:features:cards`, `:features:expansions`, `:features:decks`, ... | repositories, Store wiring, paging in `impl`; depend on `:games:api`, never on a game module |

This removes the inversion the review found: `:core` no longer refers to `Rule`, and no feature `api` module is needed by `:core`.

Only `:games:pokemon` is created in Phase 3. Other game modules arrive with their games.

**Two ways to reach Scrydex, one set of DTOs.** Mobile builds call the backend; desktop calls Scrydex directly with a key the user enters. Per 0002 the backend mirrors Scrydex's paths and JSON, so both use the same DTOs and the same client. They differ only in an injected endpoint configuration:

```kotlin
sealed interface CatalogEndpoint {
  data class Backend(val baseUrl: String) : CatalogEndpoint                 // attestation header added by 0002's plugin
  data class Direct(val apiKey: String, val teamId: String) : CatalogEndpoint  // api.scrydex.com, X-Api-Key, X-Team-ID
}
```

If 0002's revision ends up reshaping responses, the DTO layer gains a second mapping; the database and domain models do not change.

`core.model` is declared stable for Compose through the stability configuration file, as in Campfire.

## Alternatives considered

**A. Per-game tables and a sealed card hierarchy.** Typed columns per game give SQL filtering. Rejected because every new game and every upstream field is a migration plus new queries, and no query needs those columns while search is online.

**B. Generic attributes (`card_attributes(card_key, name, value)`).** No migrations ever. Rejected because nested data (attacks, Magic faces) does not fit name/value pairs, every read becomes a reassembly, and the domain loses its types.

**C. One database, user tables with no foreign key into catalog tables.** The review recommended this: it is structurally cascade-proof, keeps SQL joins and needs no snapshots. It is the simpler design, and it was put to the maintainer, who kept two databases. What two databases buy in exchange for the snapshot machinery: the catalog needs no migrations at all (a version bump replaces the file), "clear cache" is deleting a file, the migration-guarded surface is only the user tables, and the user database is a self-contained, per-session unit that already holds everything a deck needs, which is the shape a later sync wants.

**D. Composite `(game, language, id)` keys.** Avoids the encoded key. Rejected because every join table and foreign key gains two columns.

**E. Thin stubs (the first draft).** Rejected after review: decks could not validate, group or filter without the catalog.

**F. Old and new models side by side, feature by feature (the first draft's rollout).** Rejected by maintainer decision and by the code: the old user tables hold foreign keys to the old `cards` table, so features cannot move one at a time.

## Open questions

**For the maintainer**

1. **"Evolves into" on card detail.** Keep it as an on-demand search (one request when the section is opened, cached 72 hours), or drop it? *Recommendation:* keep, loaded only when opened. 0002 budgets it.
2. **Which language a new user starts in.** *Recommendation:* English for every game, with Japanese switched on per game in settings or from the search screen's scope control.

Decided since the first draft and no longer open: two databases, module per game, Magic legality, Japanese cards, boards, offline search, collection granularity, cut-over strategy, buy links.

**To verify with a live Scrydex key**

1. Whether `legalities` is present on Pokémon cards and on any other game, and its shape.
2. Response casing: search envelopes show `pageSize`/`totalCount` while fields are snake_case.
3. Whether ids are unique across languages for the five non-Pokémon games, and how language is scoped for them.
4. For Japanese Pokémon cards: which fields `translation.en` covers and how often it is missing; whether English filter values match Japanese cards or need `translation.en.*` fields; the currency of graded prices.
5. Whether `q=id:(a OR b ...)` works, and its practical length limit.
6. Whether Gundam has a working expansions endpoint.
7. For One Piece: whether `/expansions/<id>/cards` returns reprinted cards, and how variants map to printings.
8. The variant names that occur per game.
9. Whether stats such as `hp` are always strings, and which non-numeric values occur.
10. `orderBy` on nested fields (today `-set.releaseDate`), and range queries on string fields such as `attacks.damage`.
11. Undocumented fields seen in examples (Lorcana `ink_type` and `cost`, Gundam `block`, Magic `variants[].border_color`).
12. Maximum `page_size` per game.
13. Which raw conditions and grading companies occur in prices, to seed the collection refinement choices.

## Rollout

This document changes nothing by itself. Nothing here starts before approval.

**Constraints.**

- Old and new `Card` cannot share the package `app.deckbox.core.model`.
- The old `deck_card_join`, `collection` and `favorites` tables hold foreign keys to the old `cards` table.
- pokemontcg.io keys stop working on **2027-03-01**. `modern` is unreleased (version code 1), so the date affects development builds, not users: after it, the old data layer returns nothing.

**Decided: build the new data layer as unused modules, then switch every feature in one change.**

1. **During Phase 1:** no model changes. `UserScope` is added with the Metro migration. Phase 1's known-behaviour test for the collection cascade stays as documentation of the old hazard.
2. **Phase 3, build (small PRs, app behaviour unchanged):** new types go in new packages (`app.deckbox.core.cards`, `.decks`, `.games`), so they compile next to the old ones without being used by them. Add `:games:api`, `:games:pokemon`, both databases with their drivers, mappers, the network DTOs and renderer, and repositories. No feature or screen depends on any of it yet. Required tests:
   - upserting a card leaves user data intact;
   - deleting the catalog file leaves every deck readable, valid and filterable;
   - foreign-key behaviour on each driver;
   - upsert round-trips;
   - JSON lists with commas and quotes;
   - an undecodable catalog row is a miss, and an undecodable snapshot falls back to its columns;
   - a Japanese card maps to canonical English values, including the missing-translation paths;
   - collection entries: quick add, refining to a condition, refining to a grade, and sums per variant.
3. **Phase 3, fixtures:** record response fixtures per game and language from the live API, decode them in tests, and resolve the verification list. Update this document where the API differs.
4. **Phase 3, switch-over (one change):** move every feature to the new model and, in the same change, delete the old model, the old schema and price types, the pokemontcg.io client, the `rarities` and `subtypes` stores, and the purchase buttons. On first launch the old `deckbox.db` file is deleted. There is no period in which old and new `Card` are both in use. Target: merged before 2027-03-01. If Phase 1 runs past that date, development builds have no card data until the switch-over lands; nothing else is affected.
5. **Phase 4:** add Lorcana and Magic as attribute classes, game modules, rules and filter lists. No schema change is expected; needing one would mean this design missed something.

## Appendix A: per-game attributes

Field names follow Scrydex's documented card fields. Types are sketches.

```kotlin
@Serializable @SerialName("pokemon") data class Pokemon(
  // Canonical English values; rules, filters and icons read these.
  val supertype: String?,
  val subtypes: List<String>,
  val types: List<String>,
  val hp: Stat?,
  val level: String?,
  val evolvesFrom: List<String>,
  val ancientTrait: Ability?,
  val abilities: List<Ability>,           // type, name, text (native)
  val attacks: List<Attack>,              // cost (canonical), convertedEnergyCost, name, text, damage
  val weaknesses: List<TypeEffect>,
  val resistances: List<TypeEffect>,
  val retreatCost: List<String>,
  val convertedRetreatCost: Stat?,
  val nationalPokedexNumbers: List<Int>,
  val flavorText: String?,
  val regulationMark: String?,
  val native: PokemonNativeText? = null,       // supertype, subtypes, types as printed; null for English cards
  val translation: PokemonTranslation? = null, // English attack, ability and rules text, where provided
  val canonicalIncomplete: Boolean = false,
) : CardAttributes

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
  attributes TEXT NOT NULL DEFAULT '{}',   -- JSON for game-specific extras (Magic block, parent_id, flags)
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
  prices TEXT AS List<Price>,          -- JSON; NULL until a priced response arrives
  prices_fetched_at INTEGER,           -- upstream fetch time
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

CREATE TABLE filter_options (
  game TEXT AS Game NOT NULL,
  language TEXT NOT NULL,
  field TEXT NOT NULL,
  value TEXT NOT NULL,
  PRIMARY KEY (game, language, field, value)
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
  validation TEXT AS DeckValidationSummary,-- JSON; recomputed on change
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
| `rarities`, `subtypes` tables and their stores | bundled lists plus `filter_options` |
| `RemoteKey`, `RemoteKeyCardJoin` | `result_pages`, `result_page_cards` with game, language, position, timestamp |
| `SearchFilter` fixed fields, hand-built `CardQuery` | field-keyed filter, `CardQuery` clauses, one renderer |
| Per-deck legality by SQL join (`Deck.sq`) | `decks.validation` summary |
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
| Price row volume | Changed. Prices are JSON per variant with a denormalised headline price; list requests carry prices only on expansion pages, per 0002 (section 6). |
| Upsert needs a dialect | Changed. A 3.24+ dialect is required and every upsert has a full round-trip test (section 5.4). |
| Expansion upsert from card payloads | Changed. Partial summaries insert only when the row is missing (section 8). |
| Scope: six game modules, boards | Kept, by maintainer decision (module per game, boards now). Only `:games:pokemon` is created in Phase 3, and `GameCapabilities` holds only flags that something reads. |
| Query model gaps | Changed. Exclusive bounds, a defined `TextMatch`, the `attacks.*` fix; nested `orderBy` and string ranges are on the verify list (section 7). |
| Evolution by search | Changed. Grouping uses `evolves_from` within the deck only; "evolves into" on card detail is on demand (section 9, open question 1). |
| Rollout problems | Changed. New packages, unused modules first, one switch-over, the 2027-03-01 date, deletion of the old database file (Rollout). |
| Losses not listed | Changed. Listed in Appendix C. |
| Legality fallback | Changed. `regulation_mark` is named as the fallback (section 9). |
| Section 2 wording on languages | Changed. What is undocumented is id uniqueness and URL scoping, not the language fields (section 1). |
