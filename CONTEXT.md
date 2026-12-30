# DeckBox

A deck-building and collection app for trading card games on Android, iOS and desktop.

Where the old pokemontcg.io vocabulary and the Scrydex vocabulary differ, DeckBox uses the Scrydex term. Existing code still uses some of the avoided terms; rename when you touch it as part of the modernization, not as drive-by changes.

## Language

### Catalog

**Game**:
A trading card game that DeckBox supports, identified by its Scrydex slug (`pokemon`, `lorcana`, `magicthegathering`, `gundam`, `onepiece`, `riftbound`). Every card, expansion, deck and collection entry belongs to exactly one game.
_Avoid_: TCG (as a type name), franchise, category

**Catalog**:
The card, expansion and sealed-product data that comes from Scrydex and is cached locally. It can be thrown away and fetched again.
_Avoid_: Card database, API data

**Expansion**:
A released group of cards within a game, such as Base Set or Bloomburrow.
_Avoid_: Set, release, series (a series is a group of Pokémon expansions)

**Card**:
One entry in an expansion, identified by expansion and number (for example `base1-4`). A card is not a physical copy and not a specific finish.
_Avoid_: Print, printing

**Variant**:
A distinct version of a card that is priced and collected separately, such as `normal`, `reverseHolofoil` or `altArt`. Variant names are open strings supplied by Scrydex, not a fixed list. Prices and collection counts attach to a variant, not to the card.
_Avoid_: Finish, foil type, printing, edition

**Sealed product**:
An unopened retail product such as a booster pack, booster box or elite trainer box.
_Avoid_: Product, sealed item. Do not confuse with **Booster pack** below.

**My games**:
The set of games the user plays. The **current game** is the one of them the app is showing.

**Language**:
The language a card was printed in. Pokémon cards exist in English and Japanese catalogs with different expansion ids.

### User data

**Deck**:
A user-built list of cards for one game, with a count per card, divided into boards.
_Avoid_: Decklist (that is the exported text form), build

**Board**:
A named part of a deck, such as the main deck or a sideboard. Which boards exist depends on the game.
_Avoid_: Zone, section (see **Deck section**), pile

**Deck section**:
A grouping of the cards on one board for display, such as Pokémon, Trainer and Energy, supplied by the game. Not a board.

**Collection**:
The cards a user owns, counted per variant, optionally split by condition or by grading company and grade.
_Avoid_: Inventory, binder, library

**Booster pack**:
A DeckBox feature: a user-defined bundle of cards that can be added to decks together. It is unrelated to retail booster packs.
_Avoid_: Pack (ambiguous with sealed products), bundle

**Favorite**:
A card the user has marked for quick access.

### Pricing

**Raw price**:
A price for an ungraded card, given per variant and condition.
_Avoid_: Ungraded price, market price (that is one field of a price)

**Graded price**:
A price for a card graded by a grading company, given per variant, company and grade.
_Avoid_: Slab price

**Condition**:
The physical state of a raw card: NM, LP, MP, HP or DM.

**Grading company**:
The company that graded a card, such as PSA, CGC or BGS.
_Avoid_: Grader

**Market price**:
The `market` field of a price: Scrydex's calculated current value. `low`, `mid` and `high` are separate fields.

**Price trend**:
The change in a price over a fixed window (1, 7, 14, 30, 90 or 180 days), delivered with the price.

**Price history**:
Daily past prices for a card, fetched separately from the card.
_Avoid_: Price chart (that is the UI), trend

**Listing**:
A completed sale of a card on a marketplace, as reported by Scrydex. Not an item currently for sale.
_Avoid_: Sale, offer

**Population report**:
How many copies of a card a grading company has graded at each grade.
_Avoid_: Pop count, census

### Infrastructure

**Backend**:
The DeckBox server, a Kotlin Ktor application at `api.deckboxtcg.app`. It holds the Scrydex key, keeps a scheduled, synced copy of the catalog and current prices, answers the apps from that copy, and is where accounts and entitlements will live. The mobile apps call the backend and never call Scrydex directly.
_Avoid_: Proxy (it is expected to do more than forward requests), server, API (ambiguous with Scrydex), BFF

**Direct mode**:
The app reaching Scrydex itself, without the backend, and returning the same wire types as the backend. It exists on desktop, with a Scrydex key the user supplies, and in Android debug builds, with a developer key from Gradle properties. It is never in release mobile builds and never on iOS.

**Catalog database**:
The local database that caches the catalog. It can be deleted and rebuilt at any time. It is separate from the user database.

**User database**:
The local database that holds decks, collections, favorites and other data the user created. It is never deleted or emptied, except when the user asks to delete their data, and every schema change needs a migration.

**Wire type**:
A versioned type in the shared contract module that describes data exchanged between the backend and the apps. Distinct from the domain model and from Scrydex's own JSON.
_Avoid_: DTO in prose (ambiguous with the Scrydex client's types), API model. The `Dto` suffix on wire type names in code, such as `CardDto`, is kept.

**Price snapshot**:
The backend's own stored record of a variant's raw price for one condition, written on a day the fetched price had changed. The backend collects these as it syncs, independent of Scrydex's price history; they are not yet served to the apps.

**Account**:
A user's identity on the backend. Not yet designed; today every install is a single anonymous session.
_Avoid_: Profile, login

**Tier**:
A level of service a user is on, such as the free ad-supported tier or a paid subscription tier. Not yet designed.
_Avoid_: Plan (that is Scrydex's word for what DeckBox pays for), level, membership

**Entitlement**:
What a user's tier permits, as decided by the backend: for example how much fresh API access they get. Not yet designed.
_Avoid_: Permission (that is an OS concept), feature flag

**Credit**:
The unit Scrydex bills DeckBox in. Most requests cost one credit. Credits are a backend cost, not something users see.

**Design doc**:
A numbered proposal in `docs/design/` that must be approved before a design change is implemented.
_Avoid_: RFC, spec, ADR
