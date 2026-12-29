# Design 0001: Multi-game card model and schema

- **Status:** Draft, awaiting review
- **Tracking issue:** #388
- **Related:** 0002 Scrydex access and proxy backend (drafted in parallel)

## Context

DeckBox today models exactly one game. Pokémon is assumed at every layer:

- **Domain.** `Card` (`core/.../model/Card.kt`) has `hp`, `types`, `evolvesFrom`, `attacks`, `weaknesses`, `retreatCost` and `nationalPokedexNumbers` as top-level properties, a fixed five-value `Variant` enum, and price types shaped like TCGPlayer and Cardmarket responses. `Legalities` has three fixed fields (standard, expanded, unlimited).
- **Schema.** `cards` has one column per Pokémon attribute. `collection` and `tcgPlayerPrices` have one column per variant. Nothing records which game a row belongs to.
- **Lists are comma-joined strings** with no escaping, so a rule text containing a comma is split when read back.
- **User data hangs off cached API data.** `collection.cardId` references `cards(id)` with `ON DELETE CASCADE`, and `Card.sq` writes with `INSERT OR REPLACE`. On Android, where foreign keys are enabled, re-fetching a card should delete its collection row.
- **Search is Pokémon-shaped.** `SearchFilter` has fixed fields (HP, retreat cost, weaknesses), and `CardQuery` builds the query string by hand, with a bug in range filters.

The data source is moving to Scrydex, which serves six games through one API shape. The decisions recorded in #388 apply here: this is a fresh app, the schema is replaced rather than migrated, the app follows Campfire's three model layers (network DTOs, DB models, domain models) with the database as Store's source of truth, and Pokémon ships first, followed by Lorcana and Magic: The Gathering.

Facts about Scrydex in this document come from its public docs, read on 2026-12-29 without a live key. Anything marked *(unverified)* is inferred from examples or is inconsistent in the docs.

## Goals and non-goals

**Goals**

1. One domain model and one schema that hold cards from all six Scrydex games.
2. Adding a game after Pokémon requires no schema migration.
3. Refreshing or wiping cached API data can never delete or corrupt decks, collections or favorites.
4. Variants and prices are data (rows), not structure (columns or enum values).
5. Game-specific behavior (attributes, filters, deck rules) plugs in per game without `when (game)` scattered through features.

**Non-goals**

- How the app reaches Scrydex, key handling, the proxy, credit budgeting: design 0002. This document assumes the app receives Scrydex-shaped JSON.
- Pricing UI, price history charts, graded-price presentation.
- Multi-game UX: game switching, per-game theming, icons, card backs.
- Sealed products, sold listings, population reports, card scanning. The schema leaves room for them; they get their own designs.
- Importing data from the current `modern` schema or the legacy app.

## Proposal

### 1. Game is a first-class value

```kotlin
enum class Game(val slug: String) {
  Pokemon("pokemon"), Lorcana("lorcana"), Magic("magicthegathering"),
  Gundam("gundam"), OnePiece("onepiece"), Riftbound("riftbound"),
}
```

Every catalog row and every user-data row carries a game. A deck, a booster pack and a search each belong to exactly one game.

Each game also has a `GameDefinition`, contributed into a `Map<Game, GameDefinition>` through DI. It describes what the game supports, because Scrydex coverage is uneven:

```kotlin
interface GameDefinition {
  val game: Game
  val capabilities: GameCapabilities   // expansions endpoint, sealed, graded prices, languages
  val formats: List<DeckFormat>        // e.g. Standard, Expanded; empty if none
  val boards: List<DeckBoard>          // e.g. Main; Main + Sideboard; Leader + Main
  val rules: Set<Rule>                 // deck validation, see section 7
  val filters: List<FilterField>       // search filters, see section 6
}
```

Features ask the definition instead of branching on the game.

### 2. Identity

Scrydex ids are only unique within a game (`base1-4`, `KTK-214`, `OP13-118`). The app uses a game-qualified key everywhere:

```kotlin
@JvmInline value class CardKey(val value: String)        // "pokemon:base1-4"
@JvmInline value class ExpansionKey(val value: String)   // "pokemon:base1"
```

The key is a single `TEXT` column, with `game` and the raw Scrydex `id` stored beside it. A single-column key keeps every join table and foreign key to one column. The cost is a small redundancy (the game appears in the key and in its own column), which the mapper enforces.

**Language.** Pokémon Japanese cards have their own ids (`sv10_ja-1`, expansion `m1s_ja`), so the id already distinguishes languages and no language component is needed in the key. `language_code` is stored on cards and expansions as a filterable column. Language handling for the other five games is not documented *(unverified)*; if another game turns out to reuse an id across languages, the key format gains a language segment before that game ships.

### 3. Card shape: common core plus typed per-game attributes

A card is a common core that every game shares, plus one attributes object whose type depends on the game.

```kotlin
data class Card(
  val key: CardKey,
  val game: Game,
  val name: String,
  val number: String,
  val printedNumber: String?,
  val rarity: String?,
  val rarityCode: String?,
  val artist: String?,
  val rules: List<String>,
  val images: List<CardImage>,          // type (front/back), small, medium, large
  val expansion: ExpansionSummary,
  val languageCode: String?,
  val legalities: Map<String, Legality>,  // open keys; empty when the API gives none
  val variants: List<CardVariant>,
  val attributes: CardAttributes,
)

sealed interface CardAttributes {
  data class Pokemon(val supertype: String, val subtypes: List<String>, val hp: Stat?, /* ... */) : CardAttributes
  data class Magic(val typeLine: String?, val manaCost: String?, val manaValue: Double?, /* ... */) : CardAttributes
  data class Lorcana(/* ... */) : CardAttributes
  data class Gundam(/* ... */) : CardAttributes
  data class OnePiece(/* ... */) : CardAttributes
  data class Riftbound(/* ... */) : CardAttributes
}
```

Full field lists are in Appendix A. Two details:

- **Stats are strings in Scrydex** (`hp`, `power`, `cost`, even `converted_retreat_cost`), because values like `*` or `1+` occur. The domain keeps the raw string and a parsed number side by side (`Stat(raw: String, value: Int?)`).
- **Enumerations become open.** Pokémon `types` and `supertype` stay as strings in the model with known values recognised by the UI, so a new energy type or card class from the API does not fail to decode.

**In the database** the common core is columns on one `cards` table, and the attributes object is one JSON `TEXT` column, serialised with kotlinx.serialization and decoded by game:

```sql
CREATE TABLE cards (
  key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  id TEXT NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,
  name TEXT NOT NULL,
  number TEXT NOT NULL,
  sort_order INTEGER,
  rarity TEXT,
  language_code TEXT,
  images TEXT AS List<CardImage> NOT NULL,       -- JSON
  rules TEXT AS List<String> NOT NULL,           -- JSON
  legalities TEXT AS Map<String, Legality> NOT NULL, -- JSON
  attributes TEXT AS CardAttributes NOT NULL,    -- JSON, shape depends on game
  fetched_at INTEGER NOT NULL
  -- remaining common columns in Appendix B
);
```

Why this shape:

- **The catalog is a cache of API responses.** The app reads cards by key, by expansion and by cached search page. It does not run SQL predicates over HP or mana value; filtering is done by Scrydex. Columns for game-specific fields would be paid for and never queried.
- **A new game is a new Kotlin class, not a migration.** That is goal 2.
- **Upstream additions are cheap.** With lenient JSON decoding, a field Scrydex adds is ignored until the app wants it. Riftbound's model is thin today and will grow.
- **All list columns become JSON**, which removes the comma-splitting bug as a side effect.

What it costs:

- **No SQL filtering on game-specific fields.** Local filtering (for example, filtering the cards inside a deck) happens in Kotlin over decoded cards. Deck-sized and expansion-sized lists make this acceptable. A fully offline search over the whole cached catalog would need promoted columns or SQLite's JSON functions; that is out of scope and noted under Open questions.
- **A changed attribute class must stay decodable.** Since the catalog is disposable (section 5), the fallback for an incompatible change is to bump the catalog version and refetch.

### 4. Variants and prices are rows

Scrydex models finishes and printings as `variants[]` on a card, with names such as `holofoil`, `reverseHolofoil`, `coldFoil`, `mangaAltArt`. There is no published list of names, so the variant name is an open string, and the `Card.Variant` enum is removed.

```kotlin
data class CardVariant(val name: String, val images: List<CardImage>, val prices: List<Price>)

sealed interface Price {
  val market: Double?; val low: Double?; val currency: String; val trends: PriceTrends?
  val isPerfect: Boolean; val isSigned: Boolean; val isError: Boolean
  data class Raw(val condition: String, /* common */) : Price          // NM, LP, MP, HP, DM
  data class Graded(val company: String, val grade: String, val mid: Double?, val high: Double?, /* common */) : Price
}
```

Tables (full definitions in Appendix B):

- `card_variants(card_key, name, position, images)`, primary key `(card_key, name)`.
- `card_prices`: one row per variant and condition (raw) or per variant, company and grade (graded). Every numeric is nullable, because Scrydex omits `low` on some entries. Trends are a JSON column.
- `card_price_sync(card_key, fetched_at)`: when prices for a card were last fetched.

Rules for prices:

- **Prices are replaced per card in one transaction:** delete that card's price rows, insert the new set, update `card_price_sync`.
- **A card fetched without prices never clears stored prices.** Only a response that asked for prices touches the price tables.
- **Prices are stale after 24 hours.** Scrydex says prices change at most once a day. A stale price is still shown, with its date, while a refresh runs.
- **Currency is stored per row** (USD, or JPY for Japanese cards) and never converted in the data layer. Totals across currencies are a pricing-UI question.

The TCGPlayer and Cardmarket tables and types are deleted. Scrydex does not expose marketplace names or purchase links.

### 5. Two databases: disposable catalog, protected user data

**Recommendation: split storage into two SQLDelight databases.**

| | `CatalogDatabase` | `UserDatabase` |
|---|---|---|
| Holds | expansions, cards, variants, prices, paging keys, sync timestamps | decks, deck cards, collection counts, favorites, booster packs, card stubs |
| Source | Scrydex; can always be refetched | the user; cannot be recreated |
| On schema change | may be dropped and rebuilt | numbered migrations, verified, guarded by Danger |
| Wipe | safe at any time ("clear cache") | never |

No foreign key crosses the boundary, which makes goal 3 structural: nothing done to the catalog can cascade into user data. It also keeps the strict migration discipline on the small set of tables where it matters, and gives a single file to back up or sync later.

Because SQLDelight cannot join across databases, user data must be displayable without the catalog. `UserDatabase` therefore keeps a **card stub** for every card the user has touched:

```sql
CREATE TABLE card_stubs (
  card_key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,
  name TEXT NOT NULL,
  number TEXT NOT NULL,
  image_small TEXT,
  updated_at INTEGER NOT NULL
);
```

A stub is written when a card is added to a deck, collection, pack or favorites, and refreshed when the full card is next loaded. User tables reference `card_stubs` with `ON DELETE RESTRICT`. Deck lists, deck thumbnails and collection totals per expansion read stubs only; full card data is loaded from the catalog (and through it, the network) by key when a screen needs it.

User tables, in outline:

- `decks(id, game, name, description, tags, format, created_at, updated_at)`
- `deck_cards(deck_id, card_key, board, count)`, primary key `(deck_id, card_key, board)`. `board` is `main` for Pokémon and allows sideboards, commanders and leaders later without a migration.
- `collection_counts(card_key, variant, count, updated_at)`, primary key `(card_key, variant)`. This replaces the five count columns.
- `favorites(card_key, created_at)`
- `booster_packs`, `booster_pack_cards`: same shape as decks, with a game.

Two write rules apply to both databases, and each gets a test:

1. **Upsert, never `INSERT OR REPLACE`.** `REPLACE` deletes the row first, which is what triggers cascades. All writes use `INSERT ... ON CONFLICT DO UPDATE`.
2. **No `ON DELETE CASCADE` from user data onto anything refreshed from the network.** Cascades remain only between a parent and its own children (a deck and its deck cards; a card and its variants).

The trade-off is real: two databases mean two drivers, two sets of DAOs, the stub table to keep current, and joins done in repositories instead of SQL. The alternative of one database with the same two write rules is listed below; it is simpler but leaves the protection to convention.

### 6. Search and filters

Search stays remote. The app builds a structured query, and one renderer turns it into Scrydex's `q` syntax.

```kotlin
data class CardQuery(val game: Game, val text: TextMatch?, val clauses: List<Clause>, val orderBy: List<Order>, val languageCode: String?)

sealed interface Clause {
  data class AnyOf(val field: String, val values: Set<String>) : Clause   // (types:fire OR types:water)
  data class Range(val field: String, val min: Int?, val max: Int?) : Clause // hp:[150 TO *]
  data class Equals(val field: String, val value: String, val exact: Boolean = false) : Clause
  data class Not(val clause: Clause) : Clause
}
```

- **One renderer, one place for escaping and quoting.** It lives next to the network client. Presenters no longer build query strings, and the range bug in today's `CardQuery.appendRange` disappears with the hand-built code. The renderer is unit-tested against the documented syntax.
- **Filters are declared per game.** `GameDefinition.filters` lists `FilterField`s (kind: choice, multi-choice, range, text; the Scrydex field name; where its options come from). The existing `FilterSpec` UI classes render a field by kind, so there is one range control, not one per attribute. Pokémon's list reproduces today's filters (types, supertype, subtypes, rarity, expansion, HP, retreat cost, attack cost and damage, weaknesses, resistances).
- **`SearchFilter` becomes a generic set of selected values keyed by field.** Its `matches(card)` function, used for filtering already-loaded lists, is implemented per field kind against the decoded card.
- **Page size is 100** (the documented maximum for most games), down from 250.

### 7. Deck rules

The multibound `Rule` interface is kept and moves to the decks `api` module:

```kotlin
interface Rule {
  val name: String
  fun check(deck: DeckContents): Validation   // game, format, cards by board
}
```

Each game's rules come from its `GameDefinition`. The six existing rules (size, duplicates, basic, ACE SPEC, Radiant, Prism Star) become the Pokémon set, reading `CardAttributes.Pokemon`.

**Legality** is `Map<String, Legality>` on the card, keyed by format name, replacing the three fixed fields. A deck's format comes from `GameDefinition.formats`.

Scrydex's documented card fields do not include legalities for any game. For Pokémon the field is probably present, since `legalities.standard:banned` is a documented query *(unverified)*. For Magic nothing suggests it exists. Where legality data is missing, the app validates **construction rules only** (deck size, copy limits, required card types) and says plainly that format legality is not checked. Bringing in a second data source for Magic legality is not proposed here.

### 8. Paging and refresh

- `remote_keys(id, game, query, page, count, total_count, next_page, fetched_at)` and `remote_key_cards(remote_key_id, card_key, position)`. `position` is new: today's join table does not record result order.
- **A cached query is stale after 24 hours** and is refetched from page 1, as Campfire's paging does.
- **Expansions are upserted.** Today they are written with `INSERT OR IGNORE`, so a changed total or logo never updates. `expansion_sync(game, fetched_at)` drives a 24-hour refresh per game, plus pull-to-refresh.
- **Gundam has no documented expansions endpoint.** If it does not exist, expansion rows for Gundam are built from the expansion summary nested on each card *(unverified)*. `GameCapabilities` records which approach a game uses.

### 9. Where things live

| Module | Contents |
|---|---|
| `:core` | `Game`, `CardKey`, `Card`, `CardAttributes`, `CardVariant`, `Price`, `Expansion`, `Deck`, `Legality`, `GameDefinition` and related types |
| `:data:network:api` | Scrydex DTOs (snake_case, lenient), `CardQuery`, the catalog API interface |
| `:data:network:impl` | Ktor client, `q` renderer |
| `:data:db:catalog`, `:data:db:user` | the two databases, adapters, DAOs |
| `:data:db:mapping` | DTO to DB to domain mappers |
| `:features:cards`, `:features:expansions` | repositories, Store wiring, paging (in `impl`) |
| `:features:decks` | `Rule` in `api`; validation engine in `impl` |
| `:games:<game>` | one small module per game: its `GameDefinition`, rules and filter list |

`core.model` is declared stable for Compose through the stability configuration file, as in Campfire, so `:core` does not depend on Compose.

## Alternatives considered

**A. Per-game tables and a sealed card hierarchy.** `cards` holds the core and `pokemon_cards`, `magic_cards`, and so on hold typed columns. This gives SQL filtering and compile-checked columns. It was rejected because every new game and every upstream field addition is a migration plus a new set of queries and mappers, and the app has no query that needs those columns. It optimises for local search, which is not planned.

**B. Generic attributes (`card_attributes(card_key, name, value)`).** No migrations ever, and any game fits. It was rejected because nested data (attacks with costs, Magic card faces) does not fit name/value pairs without inventing an encoding, every card read becomes a multi-row reassembly, and the domain loses its types, so rules and UI would be written against string lookups.

**C. One database, with the two write rules.** Keep catalog and user tables together, drop the cascade, use upserts. Joins stay in SQL and no stub table is needed. It was rejected as the recommendation because the protection then depends on every future query following the rules, catalog schema changes fall under the same migration discipline as user data, and "clear cache" becomes a careful multi-table delete. It is the fallback if two databases prove awkward in practice.

**D. Composite `(game, id)` keys.** Avoids the redundant encoded key. Rejected because every join table and foreign key gains a column, and paging and user tables are mostly join tables.

## Open questions

**For the maintainer**

1. **Two databases or one?** The recommendation is two (section 5). Alternative C is the simpler option.
2. **One module per game** (`:games:pokemon`, ...), or packages inside existing feature modules? The recommendation is modules, so a game can be added or held back as a unit.
3. **Magic legality.** Is "construction rules only, legality not checked" acceptable for the first Magic release, or should a second data source be designed?
4. **Japanese Pokémon cards in the first release?** The model supports them; including them affects search scoping and price currency (JPY).
5. **Deck boards now.** `deck_cards.board` is included from the start so sideboards and leaders need no migration. Confirm, or keep decks flat until Magic.
6. **Offline catalog search.** Not planned here. If it is wanted, attributes that need filtering must be promoted to columns, which changes the choice in section 3.

**To verify with a live Scrydex key**

1. Whether `legalities` is present on Pokémon cards and on any other game, and its shape.
2. Response casing: search envelopes show `pageSize`/`totalCount` while fields are snake_case; whether the `casing` parameter applies to search.
3. Whether ids are unique across languages for the five non-Pokémon games, and how language is scoped for them.
4. Whether Gundam has a working expansions endpoint.
5. The variant names that actually occur per game, to seed display names.
6. Whether stats such as `hp` are always strings, and which non-numeric values occur.
7. Whether graded prices, `mid` and `high` appear for games other than Pokémon and Lorcana.
8. The undocumented fields seen in examples (Lorcana `ink_type` and `cost`, Gundam `block`, Magic `variants[].border_color`).
9. Maximum `page_size` per game (100 documented; 250 for One Piece and Riftbound).

## Rollout

This document changes nothing by itself. After approval:

1. **During Phase 1 (modernization):** no model changes. The existing Pokémon model is carried through the toolchain and module work untouched.
2. **Phase 3, step 1:** add the new `:core` types, both databases and mappers alongside the old ones, with database tests using in-memory drivers. Required tests: upserting a card leaves collection counts intact; dropping the catalog leaves all user data readable; JSON list round-trips with commas and quotes.
3. **Phase 3, step 2:** record response fixtures per game from the live API and decode them in tests, resolving the verification list above. Update this document where the API differs.
4. **Phase 3, step 3:** move features onto the new model one at a time (expansions, cards and search, collection, decks, booster packs), then delete the old model, schema and price types.
5. **Phase 4:** add Lorcana and Magic as attribute classes, game definitions, rules and filter lists. No schema change is expected; needing one would mean this design missed something and should be revisited.

## Appendix A: per-game attributes

Field names follow Scrydex's documented card fields. Types are sketches.

```kotlin
sealed interface CardAttributes {

  @Serializable data class Pokemon(
    val supertype: String,
    val subtypes: List<String>,
    val types: List<String>,
    val hp: Stat?,
    val level: String?,
    val evolvesFrom: List<String>,
    val ancientTrait: Ability?,
    val abilities: List<Ability>,           // type, name, text
    val attacks: List<Attack>,              // cost, convertedEnergyCost, name, text, damage
    val weaknesses: List<TypeEffect>,
    val resistances: List<TypeEffect>,
    val retreatCost: List<String>,
    val convertedRetreatCost: Stat?,
    val nationalPokedexNumbers: List<Int>,
    val flavorText: String?,
    val regulationMark: String?,
    val translation: PokemonTranslation?,   // English text for Japanese cards
  ) : CardAttributes

  @Serializable data class Magic(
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
    val isOnlineOnly: Boolean,
  ) : CardAttributes

  @Serializable data class Lorcana(
    val version: String?,
    val supertype: String?, val subtypes: List<String>,
    val inkTypes: List<String>,
    val cost: Stat?,                         // seen in examples, not in the field list
    val strength: Stat?, val willpower: Stat?, val loreValue: Stat?,
    val keywords: List<NamedText>, val abilities: List<NamedText>,
    val source: String?,
  ) : CardAttributes

  @Serializable data class Gundam(
    val type: String?, val level: Stat?, val cost: Stat?, val convertedCost: Int?,
    val colors: List<String>, val zones: List<String>, val traits: List<String>,
    val effects: List<TimedEffect>,          // timings, text
    val link: String?, val attackPoints: Stat?, val hitPoints: Stat?,
  ) : CardAttributes

  @Serializable data class OnePiece(
    val type: String?, val cost: Stat?, val power: Stat?, val attribute: String?,
    val colors: List<String>, val subtypes: List<String>, val tags: List<String>,
    val printings: List<String>,             // expansion codes the card appeared in
  ) : CardAttributes

  @Serializable data class Riftbound(
    val type: String?, val domain: String?,
  ) : CardAttributes
}

@Serializable data class Stat(val raw: String, val value: Int?)
```

`Evolution` grouping in the deck builder currently uses `evolvesFrom` and `evolvesTo`. Scrydex documents only `evolves_from` (as a list); "evolves to" is derived by searching for cards whose `evolves_from` contains the name.

## Appendix B: schema sketches

**CatalogDatabase**

```sql
CREATE TABLE expansions (
  key TEXT AS ExpansionKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  id TEXT NOT NULL,
  name TEXT NOT NULL,
  code TEXT,
  series TEXT,
  type TEXT,
  total INTEGER,
  printed_total INTEGER,
  language_code TEXT,
  release_date TEXT AS LocalDate,
  logo TEXT,
  symbol TEXT,
  is_online_only INTEGER AS Boolean NOT NULL DEFAULT 0,
  attributes TEXT NOT NULL DEFAULT '{}',   -- JSON for game-specific extras (Magic block, parent_id, flags)
  fetched_at INTEGER NOT NULL
);
CREATE INDEX expansions_game ON expansions(game, release_date);

CREATE TABLE expansion_sync (
  game TEXT AS Game NOT NULL PRIMARY KEY,
  fetched_at INTEGER NOT NULL
);

CREATE TABLE cards (
  key TEXT AS CardKey NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  id TEXT NOT NULL,
  expansion_key TEXT AS ExpansionKey NOT NULL,
  name TEXT NOT NULL,
  number TEXT NOT NULL,
  printed_number TEXT,
  sort_order INTEGER,
  rarity TEXT,
  rarity_code TEXT,
  artist TEXT,
  language_code TEXT,
  images TEXT AS List<CardImage> NOT NULL,
  rules TEXT AS List<String> NOT NULL,
  legalities TEXT AS Map<String, Legality> NOT NULL,
  attributes TEXT AS CardAttributes NOT NULL,
  fetched_at INTEGER NOT NULL
);
CREATE INDEX cards_expansion ON cards(expansion_key, sort_order);

upsert:
INSERT INTO cards VALUES ?
ON CONFLICT(key) DO UPDATE SET
  name = excluded.name, number = excluded.number, /* ... */ fetched_at = excluded.fetched_at;

CREATE TABLE card_variants (
  card_key TEXT AS CardKey NOT NULL REFERENCES cards(key) ON DELETE CASCADE,
  name TEXT NOT NULL,
  position INTEGER NOT NULL,
  images TEXT AS List<CardImage> NOT NULL,
  PRIMARY KEY (card_key, name)
);

CREATE TABLE card_prices (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  card_key TEXT AS CardKey NOT NULL REFERENCES cards(key) ON DELETE CASCADE,
  variant TEXT NOT NULL,
  kind TEXT NOT NULL,              -- raw | graded
  condition TEXT,                  -- raw only
  company TEXT,                    -- graded only
  grade TEXT,                      -- graded only
  is_perfect INTEGER AS Boolean NOT NULL DEFAULT 0,
  is_signed INTEGER AS Boolean NOT NULL DEFAULT 0,
  is_error INTEGER AS Boolean NOT NULL DEFAULT 0,
  low REAL, mid REAL, high REAL, market REAL,
  currency TEXT NOT NULL,
  trends TEXT                      -- JSON: days_1 .. days_180 { price_change, percent_change }
);
CREATE INDEX card_prices_card ON card_prices(card_key, variant);

CREATE TABLE card_price_sync (
  card_key TEXT AS CardKey NOT NULL PRIMARY KEY REFERENCES cards(key) ON DELETE CASCADE,
  fetched_at INTEGER NOT NULL
);

CREATE TABLE remote_keys (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  game TEXT AS Game NOT NULL,
  query TEXT NOT NULL,
  page INTEGER NOT NULL,
  count INTEGER NOT NULL,
  total_count INTEGER NOT NULL,
  next_page INTEGER,
  fetched_at INTEGER NOT NULL,
  UNIQUE (game, query, page)
);

CREATE TABLE remote_key_cards (
  remote_key_id INTEGER NOT NULL REFERENCES remote_keys(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL,
  position INTEGER NOT NULL,
  PRIMARY KEY (remote_key_id, card_key)
);
```

**UserDatabase** (`card_stubs` is shown in section 5)

```sql
CREATE TABLE decks (
  id TEXT NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  name TEXT,
  description TEXT,
  tags TEXT AS Set<String> NOT NULL,       -- JSON
  format TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE deck_cards (
  deck_id TEXT NOT NULL REFERENCES decks(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL REFERENCES card_stubs(card_key) ON DELETE RESTRICT,
  board TEXT NOT NULL DEFAULT 'main',
  count INTEGER NOT NULL,
  PRIMARY KEY (deck_id, card_key, board)
);

CREATE TABLE collection_counts (
  card_key TEXT AS CardKey NOT NULL REFERENCES card_stubs(card_key) ON DELETE RESTRICT,
  variant TEXT NOT NULL,
  count INTEGER NOT NULL,
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (card_key, variant)
);

CREATE TABLE favorites (
  card_key TEXT AS CardKey NOT NULL PRIMARY KEY REFERENCES card_stubs(card_key) ON DELETE RESTRICT,
  created_at INTEGER NOT NULL
);

CREATE TABLE booster_packs (
  id TEXT NOT NULL PRIMARY KEY,
  game TEXT AS Game NOT NULL,
  name TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);

CREATE TABLE booster_pack_cards (
  booster_pack_id TEXT NOT NULL REFERENCES booster_packs(id) ON DELETE CASCADE,
  card_key TEXT AS CardKey NOT NULL REFERENCES card_stubs(card_key) ON DELETE RESTRICT,
  count INTEGER NOT NULL,
  PRIMARY KEY (booster_pack_id, card_key)
);
```

## Appendix C: what happens to today's types and tables

| Today | Becomes |
|---|---|
| `Card` with Pokémon properties | `Card` core + `CardAttributes.Pokemon` |
| `Card.Variant` enum | `CardVariant.name` (string) |
| `Card.TcgPlayer`, `Card.CardMarket`, `tcgPlayerPrices`, `cardMarketPrices` | `Price.Raw` / `Price.Graded`, `card_prices` |
| `Card.Image(small, large)` | `List<CardImage>` with type and three sizes |
| `Type`, `SuperType` enums | strings in `CardAttributes.Pokemon`; known values mapped in UI |
| `Legalities` (three fields) | `Map<String, Legality>` |
| `Expansion.ptcgoCode` | `Expansion.code` |
| `CollectionCount` (five fields), `collection` | rows in `collection_counts` |
| `abilities`, `attacks` tables | inside the `attributes` JSON |
| `rarities`, `subtypes` tables | filter option sources, per game (cached lists) |
| `RemoteKey`, `RemoteKeyCardJoin` | `remote_keys`, `remote_key_cards` with game, position, timestamp |
| `SearchFilter` fixed fields, hand-built `CardQuery` | field-keyed filter, `CardQuery` clauses, one renderer |
| `tournaments`, `participants`, `deck_lists*` | removed with the parked tournaments feature |
