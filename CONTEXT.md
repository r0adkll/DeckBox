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

**Language**:
The language a card was printed in. Pokémon cards exist in English and Japanese catalogs with different expansion ids.

### User data

**Deck**:
A user-built list of cards for one game, with a count per card.
_Avoid_: Decklist (that is the exported text form), build

**Collection**:
The cards a user owns, counted per variant.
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

**Proxy**:
The DeckBox backend that sits between the apps and Scrydex. It holds the Scrydex key and caches responses. The apps never call Scrydex directly.
_Avoid_: Server, API (ambiguous with Scrydex), BFF

**Credit**:
The unit Scrydex bills in. Most requests cost one credit.

**Design doc**:
A numbered proposal in `docs/design/` that must be approved before a design change is implemented.
_Avoid_: RFC, spec, ADR
