# Design 0006: Multi-game UX

- **Status:** Draft (2026-12-29). PR #466
- **Tracking issue:** #464 (parent #388)
- **Related:** 0001 Multi-game card model and schema (accepted), 0002 Scrydex access and backend (accepted), #462 pricing UI, #463 settings rebuild, #440 Phase 3 switch-over

## Summary

1. **One current game scopes the app.** The four root tabs stay as they are and show one game at a time. A switcher button appears in the root chrome only when the user has more than one game in "My games". With one game there is no switcher, so the first release looks like today's app.
2. **The game travels in screen keys, not in ambient state.** Root screens take a `Game`; card and expansion screens take the keys from design 0001. Adding a second game then adds a switcher and nothing else.
3. **Language is a scope on catalog screens, not a mode of the app.** Browse and Expansions get an English/Japanese switch once Japanese is switched on for the game. Decks and collections mix languages freely.
4. **Shared chrome owns every screen. A game supplies leaves through one interface, `GameUi`:** symbols, the attributes block on card detail, deck sections, validation messages, expansion grouping and copy.
5. **The app's identity is neutral.** Pokémon art leaves shared UI. A game gets one accent colour and a project-drawn glyph, used only where a game is named.

## Context

DeckBox's UI assumes Pokémon as thoroughly as its data model does. What exists today, from reading the code on `modern`:

| Area | Today |
|---|---|
| Root (`shared/.../root/Home.kt`) | Four tabs: Decks, Booster packs, Expansions, Browse. A bottom bar at compact width or compact height, otherwise a rail. A second back stack shows detail screens beside the main one when the rail is in use; `ExpansionDetailScreen` is the only screen that asks for it. |
| Screen keys (`common/screens/Screens.kt`) | No key carries a game. `BrowseScreen` takes a `SuperType`; card and expansion screens take bare ids. |
| Loaders and empty states (`common/compose/widgets`) | `PokeballLoadingIndicator`, `SpinningPokeballLoadingIndicator`, and empty views drawn with Snorlax, Psyduck, the three Kanto starters, a Pokémon egg and a Pokédex. They are used by every feature. |
| Card back | `PokemonCardBack` shows one of three bundled bitmaps of the real card back (English, Japanese, legacy). |
| Card detail (`features/cards/ui`) | `InfoCard` draws HP, type icons, weaknesses, resistances and retreat cost. Related cards are "similar", "evolves from" and "evolves to". Price cards are TCGPlayer and Cardmarket. |
| Deck builder (`common/compose/widgets/builder`) | `CardUiModel` groups by `SuperType`, draws evolution lines, and has tips named Pokémon, Trainer and Energy. `DeckBuilderUiEvent.AddCards` takes a `SuperType`. |
| Filters (`ui/filter`) | `FilterUiState` hard-codes the three supertypes; `TypePicker` draws energy types. |
| Deck list | `TagSlice` reads `legalities.standard`, `.expanded` and `.unlimited`. |
| Expansions | Grouped by `series`. |
| Icons | Project-owned Pokémon vectors in `DeckBoxIcons`, plus 74 distinct icons from the material-icons library across 71 files. Campfire bans that library; #416 tracks the replacement. |
| Copy | "Browse all Pokemon cards", "Pokemon Card Placeholder", and deck headers Pokémon, Trainer, Energy. |
| Deep links | None. The Android manifest declares only the launcher intent. |

Design 0001 gives the UI what it needs to stop assuming: `Game`, keys that include game and language, `GameDefinition` with capabilities, formats, boards and rules, and canonical English values beside native text for Japanese cards. It left the presentation to this document.

Campfire's root (`app/common/.../root/ui/LoggedIn.kt` on `main`) is the model for the chrome: a main back stack keyed on the user session, a second back stack for the supporting pane, an adaptive layout with slots for a bottom bar, a rail and a wide rail, and an account switcher that lives in the navigation chrome. The game switcher here follows that pattern.

Facts about Scrydex come from `docs/research/scrydex-api.md`, which was written from the public docs without a live key. Anything marked *(unverified)* below is flagged there as inferred, inconsistent or absent.

## Goals and non-goals

**Goals**

1. A user who plays one game never sees multi-game machinery.
2. Adding the second game needs no change to navigation, screen keys or saved state.
3. No feature module branches on the game. Per-game presentation plugs in through one interface, in a module that only the app depends on.
4. Shared UI carries no publisher's artwork, and the app never implies endorsement.
5. A feature that a game cannot support is hidden or annotated, never shown broken.
6. The part needed for the Phase 3 switch-over (#440, before 2027-03-01) is small and named.

**Non-goals**

- Price presentation: #462. This document only says where the price block sits.
- The layout of Settings: #463. This document lists the settings it needs.
- Each game's own rules, formats, filters and board list: that game's review in Phase 4.
- A redesign of the root tabs, of the collection feature, or of the deck builder beyond boards.
- Accounts, tiers and ads: design 0003.
- Branding decisions. They are listed as questions.

## Proposal

### 1. Choosing and switching the game

**Recommendation: one current game, app-wide, chosen from "My games".**

- **My games** is the set of games the user has said they play. It is stored per user session.
- **The current game** is one of them. It decides what the four root tabs list and what "New deck" and "New booster pack" create.
- **The switcher** is a button showing the current game's glyph and name. It is drawn only when My games holds more than one game. On phones it sits at the start of the top bar of each root screen and opens a bottom sheet. With a rail it is the rail's header and opens a dropdown. Both list My games with a deck and collection count read from the user database, and end with "Add or remove games".
- **Switching** resets the main back stack to the same tab for the new game and clears the supporting pane. `MainDetailNavigator.resetRoot` already does exactly this when the tab changes.

![Home with one game](assets/0006/02-home-one-game.svg)

![Home with several games](assets/0006/03-home-several-games.svg)

![Game switcher](assets/0006/04-game-switcher.svg)

**The three models compared.**

| | (a) Current game scopes the app | (b) All games mixed, filter per screen | (c) Game tabs in each section |
|---|---|---|---|
| One-game user (most users) | Nothing extra on screen | Nothing extra if filters hide at one game; otherwise a filter on every screen | Nothing extra if the strip hides at one game |
| Several games | One switch changes everything; two taps | Decks of all games in one list; each screen keeps its own game | One tap, always visible |
| Decks and collections belong to one game | Natural: lists hold one game | Lists mix things that cannot be combined; "New deck" must ask for a game every time | Natural |
| Search and Expansions | One game per request, as the API works | A mixed search is one request per game, and sort order across games is undefined. An expansion list across six games is thousands of rows | One game per request |
| State to keep consistent | One value | One per screen; Browse can be on Magic while Decks shows Pokémon | One per section, unless synced, in which case it is (a) drawn as a strip |
| Cost on screen | One button in existing chrome | A filter row on four screens | A tab row on four screens, and six games do not fit a phone |
| While only Pokémon ships | Invisible | Invisible | Invisible |

(b) serves one real want, seeing every deck at once, and pays for it on every other screen. (c) with synced tabs is (a) with a more expensive control. (a) is also what Campfire does for accounts and libraries.

**What (a) costs.** A player of several games cannot see all decks in one list, and switching takes two taps. A cross-game deck list could be added later as a view inside Decks without undoing anything here; it is not proposed now.

**Screens that show one thing are scoped by that thing, not by the current game.** A deck, card or expansion opened from a link, a search result or the back stack renders with its own game's `GameUi`, whatever the current game is. Opening it does not change the current game.

**First run.**

- **While only Pokémon ships** there is no first-run screen. My games is `{Pokémon}` and the app opens on Decks.
- **Once a second game ships**, a new install shows "Which games do you play?": the games in the build, none preselected, at least one required. The same screen is "Add or remove games" later.
- **A user updating from the Pokémon-only release** keeps `{Pokémon}`, skips the screen, and sees a one-time card on Decks saying other games are available.
- **Removing a game** from My games hides it. Its decks and collection stay in the user database and return when it is added again.

![First run](assets/0006/01-first-run.svg)

### 2. Languages

Decided already: English is the default, Japanese is switched on per game, a search runs in one language, and decks and collections may mix languages (design 0001, section 3).

- **Switching Japanese on** is a per-game setting under the game's entry in Settings. Until then nothing about language is drawn. Browse shows a one-time tip that Japanese cards exist.
- **Language scope** is a two-segment switch, "English | 日本語", on Browse and on Expansions. It is drawn only when the game has more than one language switched on. The last scope used is remembered per game. It applies in deck-edit mode too, so a deck can take cards from both.
- **Filters survive a change of scope**, because filters run over canonical English values. That holds on the backend; in desktop direct mode it is *(unverified)* (design 0001, section 3).
- **A language badge** ("JA") is drawn on a card tile whenever the list can hold more than one language: decks, booster packs, favorites, collection, and search results in the non-default scope.
- **Names.** A Japanese card shows its printed name with the English name beside it where Scrydex provides one. Sorting and grouping use the English name, falling back to the printed one.
- **Card text.** Card detail has a "Printed | English" switch for attack, ability and rules text. It is drawn only when the card carries a translation, and the choice is remembered. The default follows the app's own language, which today means English where available. Scrydex describes translation coverage as work in progress, so some cards will show printed text only.
- **Icons do not change with language.** Type and cost symbols resolve from canonical values.
- **Prices keep their currency.** Japanese raw prices are in yen. A deck that mixes languages shows a subtotal per currency; #462 owns that layout.
- **A card the canonical mapper could not complete** (`canonicalIncomplete`) is listed in deck validation as "could not be checked", separate from errors.

On the backend a Japanese-scope search matches either the printed or the English name, so "charizard" finds リザードン (design 0002). In desktop direct mode Scrydex matches the printed name only unless a translation field proves queryable *(unverified)*; the maintainer has accepted small differences there.

![Language scope and Japanese card text](assets/0006/07-language-scope.svg)

### 3. Shared chrome and what a game supplies

**The rule.** A game module never contributes a screen, a presenter or navigation. It supplies data, pure functions and leaf composables, and shared chrome decides where they go.

```kotlin
// :games:ui:api (sketch)
interface GameUi {
  val game: Game
  val identity: GameIdentity        // name, glyph, accent colour, legal notice
  val symbols: GameSymbols          // cost and type iconography
  val cards: CardPresentation       // subtitle, attributes block, related-card queries
  val decks: DeckPresentation       // sections, counters, board labels, validation messages
  val expansions: ExpansionPresentation   // grouping
  val text: GameText                // filter labels, nouns, empty-state copy
}
```

Each game contributes one `GameUi` into a `Map<Game, GameUi>` in `AppScope`. The root provides the map as a composition local, and a screen's UI wraps its content in `GameScope(state.game)`, so leaves such as a symbol resolve the right game without parameter drilling. Member signatures are in Appendix A.

| Surface | Shared chrome owns | The game supplies |
|---|---|---|
| Card tile | Image, count, collection bar, language badge, placeholder, 63:88 shape | Nothing in the first version |
| Card detail | Image and holo effect, name, expansion, number, rarity, variants, prices (#462), collection, the related-cards rows | `cards.subtitle`, the `cards.Attributes` block, `cards.related` as titled queries ("evolves from") |
| Filter sheet | Sheet, sections and a control per field kind, from design 0002's search schema and `GameDefinition.filterPresentation` | Labels (`text`) and option icons (`symbols`) |
| Deck builder | List, counts, add and remove, the board frames, the validation sheet | `decks.sections`, `decks.counters`, board labels, `decks.message` |
| Expansion list | The three card styles, search, favorites row | `expansions.group` |
| Empty states, loaders | Layout and neutral art | Copy only |
| Card back | One neutral placeholder | Nothing |

**Symbols.** `GameSymbols` turns a token (`Fire`, `{B}`, `amber`) into a composable and splits cost strings such as `{2}{B}` into text and tokens. A token the game does not know is drawn by a shared `GenericSymbol`: a disc with a short label. A game with no icon set at all still renders, and every symbol carries its token name for screen readers.

**Boards.** `GameDefinition.boards` lists a game's boards. Each has one of three kinds, and the builder draws them in one scroll:

- **Main:** the deck's list, sectioned by the game.
- **Pinned** (a leader or commander): a slot above the list. Tapping an empty slot opens Browse filtered to cards that may go there. This replaces `BrowseScreen(superType = ...)`.
- **Section** (a sideboard): a headed section below the main board with its own count.

A card moves between boards from its long-press menu. A game with only a main board, which is Pokémon, draws no board headers and looks as the builder does today. Tabs per board were considered and rejected: a one-card leader board does not deserve a tab, and a sideboard is checked against the main deck, so they belong on one screen.

![Deck list with boards](assets/0006/05-deck-boards.svg)

**Validation messages.** A rule returns issues as a code with arguments and card keys. `decks.message` turns an issue into a sentence. Rules stay free of UI strings and can be tested, and later run on the backend, without Compose.

**Modules.**

| Module | Contents | Depends on |
|---|---|---|
| `:games:api` (0001) | `GameDefinition`, capabilities, rules, boards, filter presentation data. No Compose. | `:core` |
| `:games:pokemon` (0001) | Pokémon's definition and rules. No Compose. | `:games:api` |
| `:games:ui:api` (new) | `GameUi` and its member interfaces, `GameScope`, `LocalGameUi` | `:games:api`, `:common:compose` |
| `:games:ui:pokemon` (new) | Pokémon's `GameUi`: energy symbols and type colours (moved from `:common:compose`), the attributes block, evolution lines, strings | `:games:ui:api` |
| `:features:mygames:{api,impl,ui}` (new) | `GameSettings`, the switcher, the My games screen | `:games:ui:api` from `ui` |
| `:ui:attribution` (new, as in Campfire) | The attribution screen | `:games:ui:api` |

Feature `ui` modules depend on `:games:ui:api` and never on a game's module. This puts each game in two modules, logic and UI, where the roadmap records "one module per game". The split keeps rules free of Compose so the backend can run them when decks are stored server-side. It is open question 1.

**What this asks of designs 0001 and 0002.** These refine types that 0001 names without giving a shape:

1. `FilterPresentation` carries group, order and a control hint. Labels and icons resolve in the game's UI module, since `:games:api` has no Compose.
2. `DeckBoard` has an id, a kind (main, pinned, section), size limits and optional clauses for the picker. A format may narrow the list of boards.
3. `Validation` carries structured issues, not finished sentences.
4. `GameCapabilities` gains the flags in section 5. Each is read by something named there.

None changes a schema or a wire type.

### 4. Theming, art and attribution

- **Neutral identity.** The app keeps one colour scheme (today's blue seed, or dynamic colour on Android) in every game.
- **One accent per game.** `identity.accent` colours the game's glyph, the selected row in the switcher and the card-back placeholder. It never re-themes a screen. A full scheme per game was rejected: it imitates the publisher's brand, fights dynamic colour, and multiplies every screenshot and test by six.
- **A glyph, not a logo.** `identity.glyph` is a project-drawn mark. Publishers' logos and wordmarks are not used. Game names appear as plain text.
- **Pokémon art leaves shared UI.** The Poké Ball loaders become one neutral loader. Empty states get neutral, project-owned illustrations. `PokemonCard`, `PokemonCardGrid` and `PokemonList` become `CardTile`, `CardGrid` and `CardList`. Energy symbols and type colours move to `:games:ui:pokemon`.
- **Card back.** The three bundled bitmaps of the real card back are replaced by one drawn placeholder. They are reproductions of a copyrighted design, and each further game would need its own.
- **Character art.** Recommended: remove it from the app, not move it into the Pokémon module. It is open question 2.
- **Icons.** All shared icons come from `DeckBoxIcons`. The material-icons library goes under #416; this design adds the glyphs, a switcher chevron and a language badge to that set.
- **Attribution.** A screen under Settings lists, for each game in the build, the copyright holder's notice and a statement that DeckBox is not affiliated with, endorsed or sponsored by them, plus a line crediting Scrydex for data. The short non-affiliation line also appears on the My games screen. Scrydex's docs recommend attributing images to their copyright holders. No requirement to credit Scrydex was found in them; the credit is a courtesy.
- **Symbols are a judgement call.** Energy, mana and ink symbols are the publishers' marks used as game notation. `GenericSymbol` is the fallback that needs no one's artwork. Which games ship drawn likenesses is open question 3, and the answer may differ once the app carries ads or subscriptions.

### 5. Games with gaps

**The rule.** Hide what cannot work. Annotate what works in part. Never show a control that leads to an empty or wrong result. Root tabs never appear or disappear per game; a gap is explained inside the tab.

Three cases show the range; the full table is Appendix D.

- **Magic has no legality data** (decided in the roadmap). Validation checks construction rules, and the summary strip and details sheet say "Construction rules only". Format tags on deck cards and the legality filter are hidden.
- **Riftbound's documented card is thin:** type, domain, artist and rules. Nothing is flagged. Card detail shows the image, header and rules text, and the sections that have no data are simply absent.
- **One Piece and Riftbound are in beta on Scrydex,** whose terms allow beta features to be withdrawn. They carry a "Beta" label wherever games are listed. If one is withdrawn, its tabs say the catalog is unavailable, and its decks still open from their snapshots.

### 6. Adaptive layout, deep links and restoring state

- **Layout is unchanged in shape.** Compact width or height: bottom bar, switcher in the top bar. Otherwise: rail with the switcher as its header, and the supporting pane for detail screens. Desktop is the rail layout. Moving to Campfire's adaptive scaffold is Phase 1 work and does not change this design.

![Root at expanded width](assets/0006/06-root-expanded.svg)

- **Keys carry the scope.** `DecksScreen(game)`, `BoosterPackScreen(game)`, `ExpansionsScreen(game)` and `BrowseScreen(game, ...)`. Card and expansion screens take `CardKey` and `ExpansionKey`, which contain game and language. A deck screen takes the deck id, and the deck knows its game.
- **One reader of the current game.** Only the root reads the current-game setting, to build the tabs. Presenters take the game from their screen. A saved back stack therefore restores correctly by construction, and presenter tests need no ambient state.
- **Restoring after process death.** The saved back stack is restored as it is. If its root game is no longer in My games, the root resets to Decks for the current game.
- **Deep links.** None exist today and none are needed for Phase 3. The shape is reserved so links are stable when they arrive: `deckbox://{game}/{language}/cards/{id}`, `deckbox://{game}/{language}/expansions/{id}`, `deckbox://decks/{id}`. A link opens its target on top of the current stack without changing the current game. A link to a game outside My games still opens, with an offer to add the game.

### 7. Naming, store listing and onboarding

Not decided here. What stops being true once a second game ships:

- The in-app name "DeckBox" and the id `app.deckbox.android` are already neutral. The store title, subtitle, description, screenshots and launcher icon are the maintainer's to review for Pokémon-only wording and imagery.
- Store rules on using other companies' names and artwork in listings differ between the stores and are stricter than what an app may show inside.
- Onboarding now has one question to ask, in section 1. Whether the Pokémon-only release needs any onboarding is unchanged by this design.

The questions are 5 to 7 under Open questions.

### 8. What Phase 3 needs, and what waits

Issue #440 excludes a game switcher and anything Pokémon in two languages does not need.

**At the switch-over (#440, before 2027-03-01)**

1. Screen keys carry `Game`, `CardKey` and `ExpansionKey`; presenters take the game from the screen.
2. A setting that switches Japanese on, and the language scope switch on Browse and Expansions.
3. Printed and English names, the Printed/English text switch, and the language badge.
4. The "could not be checked" group in deck validation.
5. `:games:ui:api` and `:games:ui:pokemon`, with only the members Phase 3 reads: symbols, the attributes block, related queries, deck sections and counters, validation messages, expansion grouping and filter labels. The switch-over rewrites each of those composables against the new `Card` anyway; this decides which module the rewrite lands in.
6. The two strings that say "Pokémon" where they mean "card".

**If the date is at risk,** item 5 is the one to drop. The Pokémon composables stay where they are and read `CardAttributes.Pokemon` directly, and extracting them becomes the first task of Phase 4. Items 1 to 4 stay: 1 is cheap now and touches saved state and every presenter test later, and 2 to 4 are what Japanese cards need.

**Before the first public release** (which also waits on Scrydex's answer about its terms)

- The attribution screen and notices.
- The card-back placeholder in place of the bundled bitmaps.
- The answers to open questions 2 and 5.

**With the second game (Phase 4)**

- My games, the switcher, first run and the "new games" card.
- Glyphs and accents.
- Board frames in the builder.
- Capability notes other than language.
- The neutral loader and empty-state art, if not done sooner.
- `GenericSymbol`.

## Alternatives considered

**Mixed games with per-screen filters, and per-section game tabs.** Compared in section 1.

**A full colour scheme per game.** Rejected in section 4.

**Game modules contribute whole screens** (a Pokémon card detail, a Magic card detail). It gives each game complete freedom. Rejected: pricing, collection, navigation and adaptive behaviour would be written six times and drift, and a game with thin data would need a full screen to show almost nothing.

**Everything driven by data, with no composables from game modules.** The game would describe its card as rows of label, value and icon tokens. It suits Riftbound and fails Pokémon's attacks and Magic's faces without growing into a layout language. Rejected for the attributes block. Kept where it fits: filters, deck sections, expansion groups and validation messages are data.

**One Compose module per game holding rules and UI.** It matches "one module per game" literally and saves a module per game. Not recommended: rules would depend on Compose and could not run on the backend.

**Per-board tabs in the deck builder.** Rejected in section 3.

**The current game as ambient state read by presenters.** Fewer constructor parameters. Rejected: a restored back stack could disagree with the setting, and every presenter test would need to set the state up.

## Open questions

**For the maintainer**

1. **Two modules per game.** May a game be `:games:<game>` for rules and `:games:ui:<game>` for presentation, where the roadmap says one module per game? Recommended: yes.
2. **Pokémon character art.** Remove Snorlax, Psyduck, the starters, the egg, the Pokédex and the Poké Ball loaders from the app, or keep them inside the Pokémon module? Recommended: remove, and commission or draw neutral art.
3. **Game symbols.** Ship project-drawn energy, mana and ink symbols inside each game's UI module, or neutral tokens? Recommended: likenesses only for a game whose publisher's fan-content terms the maintainer has read, neutral tokens otherwise. This needs a second look when ads and subscriptions arrive.
4. **Default text on Japanese cards.** English where available, or as printed? Recommended: English where available, with the printed name always shown.
5. **Name and listing.** Does "DeckBox" stay the store name, with what subtitle? Is this a new listing or an update to the existing one? Do game names appear in the listing's title or only its description? Does the launcher icon need to change?
6. **Timing of neutral art.** Must the neutral loader and empty states be in the first public release, or may the Pokémon-only release keep today's art? Recommended: the card back and attribution are required for that release; the rest may wait for Phase 4.
7. **A website for links.** Should `deckboxtcg.app` serve app links, or do custom-scheme links suffice until sharing is designed?
8. **Beta games.** Listed like any other with a Beta label, or behind an opt-in? Recommended: listed with the label.

**To verify with a live key.** No new items. This design depends on items 1, 3, 4, 6 and 7 of design 0001's list, and on design 0002's direct-mode checks for Japanese names.

## Rollout

Nothing here starts before approval.

1. **Phase 3, with the new modules (app behaviour unchanged):** add `:games:ui:api` and `:games:ui:pokemon` next to P3-10 (#433). Test the pure functions: deck sections, expansion grouping, message formatting, symbol parsing.
2. **Phase 3, in the switch-over (#440):** items 1 to 6 of section 8. Presenter tests cover language scope and the text switch. A test asserts that every shipped game has a `GameUi` and that every field in its search schema has a label.
3. **Before the first public release:** `:ui:attribution`, the card-back placeholder, and the store listing review.
4. **Phase 4, before the second game's module:** `:features:mygames`, glyphs and accents, board frames, capability notes, neutral art. Each is its own issue. They can be built and tested against Pokémon and a fake second game in `:games:ui:test`.
5. **Each later game** adds its two modules and goes through its own review. Needing a change to shared chrome for a game means this design missed something, and the fix is a PR against this document.

**Backing out.** Items in step 4 sit behind "My games holds more than one game", so shipping a build with one game switches all of it off. The fallback for step 1 is in section 8.

## Appendix A: `GameUi` members

Sketches. Names and parameters are for implementation review.

```kotlin
@Immutable data class GameIdentity(
  val name: StringResource,        // "Pokémon", "Disney Lorcana"
  val glyph: ImageVector,          // project-drawn; not the publisher's logo
  val accent: Color,
  val notice: StringResource,      // copyright holder and non-affiliation line
)

interface GameSymbols {
  @Composable fun Symbol(token: String, modifier: Modifier)
  fun knows(token: String): Boolean
  fun parse(text: String): List<TextPart>     // TextPart.Plain | TextPart.Symbol(token)
}

interface CardPresentation {
  fun subtitle(card: Card): String?                                    // Lorcana version, Magic type line
  @Composable fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier)
  fun related(card: Card): List<RelatedCards>                          // title + CardQuery
}

interface DeckPresentation {
  fun sections(board: DeckBoard, cards: List<Stacked<Card>>): List<DeckSection>
  fun counters(contents: DeckContents): List<DeckCounter>              // today's Pokémon / Trainer / Energy counts
  fun boardLabel(board: DeckBoard): StringResource
  @Composable fun message(issue: ValidationIssue): String
}

data class DeckSection(
  val id: String,
  val title: StringResource,
  val symbol: String?,                       // token for the header icon
  val items: List<DeckItem>,                 // DeckItem.Single | DeckItem.Group (an evolution line)
  val tip: DeckTip?,                         // "add basic Energy", with an optional picker query
)

interface ExpansionPresentation {
  fun group(expansions: List<Expansion>): List<ExpansionGroup>         // title + expansions
}

interface GameText {
  fun filterLabel(fieldId: String): StringResource?
  fun optionLabel(fieldId: String, value: String): StringResource?    // null: show the value
  val cards: PluralStringResource
  val browseHint: StringResource             // "Search Pokémon cards"
}
```

Additions this asks of `:games:api`:

```kotlin
data class DeckBoard(
  val id: String,                            // stored in deck_cards.board
  val kind: Kind,                            // Main, Pinned, Section
  val min: Int?, val max: Int?,
  val picker: List<Clause> = emptyList(),    // narrows Browse when filling this board
) { enum class Kind { Main, Pinned, Section } }

data class ValidationIssue(
  val code: String,                          // "deck.size", "pokemon.basic.missing"
  val severity: Severity,                    // Error, Unchecked
  val args: List<String>,
  val cards: List<CardKey>,
)

data class GameCapabilities(
  val languages: List<String>,
  val hasLegalityData: Boolean,
  val hasExpansionList: Boolean,
  val hasExpansionProgress: Boolean,
  val maturity: Maturity,                    // Stable, Beta
  val deckTextFormats: List<String>,
  // graded prices and trends come from the backend's config, as in 0001
)
```

## Appendix B: screens, state and composables

Names follow the target convention (`XScreen`, `XPresenter`, `XUi`, `XUiState`). Screen keys live in feature `api` modules once Phase 1 moves them; until then they stay in `:common:screens`.

**New**

| Screen | Module | Notes | Phase |
|---|---|---|---|
| `GameSwitcherScreen` | `:features:mygames` | Embedded with `CircuitContent` in root top bars and the rail header. State: `current`, `visible`. Draws nothing when My games holds one game. | 4 |
| `GamePickerScreen` | `:features:mygames` | Overlay: bottom sheet or dropdown. Result: a `Game`, or "manage". | 4 |
| `MyGamesScreen(firstRun)` | `:features:mygames` | First run and "Add or remove games". | 4 |
| `AttributionScreen` | `:ui:attribution` | | Before release |

`GameSettings` in `:features:mygames:api`, bound in `UserScope`: `currentGame`, `myGames`, `languages(game)`, `searchLanguage(game)` and `cardTextMode`, each with an `observeX()` flow as Campfire's settings have. Phase 3 needs `languages`, `searchLanguage` and `cardTextMode` only, so the interface arrives then and the screens later.

**Changed**

| Screen | Key | State and events |
|---|---|---|
| Decks | `DecksScreen(game)` | Adds `game`. Deck tags come from computed validation and the game's formats, replacing three fixed legality fields. |
| Deck builder | `DeckBuilderScreen(id)` | `boards: ImmutableList<BoardUiModel>` replaces the flat `cards`. `AddCards(board, picker)` replaces `AddCards(superType)`. Adds `MoveCard(key, from, to)`. Validation gains a note and an "unchecked" group. `DeckPriceState` follows #462. |
| Deck picker, booster pack picker | add `game` | List only that game's decks or packs. |
| Booster packs, builder | `BoosterPackScreen(game)` | As decks, with a single board. |
| Expansions | `ExpansionsScreen(game)` | Adds `languageScope: LanguageScope?` and `ChangeLanguage`. Groups come from `expansions.group`. |
| Expansion detail | `ExpansionDetailScreen(key: ExpansionKey)` | Progress hidden by capability. |
| Browse | `BrowseScreen(game, deckId, packId, picker)` | Adds `languageScope` and `ChangeLanguage`. `picker` clauses replace `superType`. |
| Filter | (embedded) | `FilterUiState.fields` built from the search schema and `filterPresentation`. `subtypes`, `rarities` and the fixed supertype set go. |
| Card detail, pager | `CardDetailScreen(key: CardKey, ...)` | Adds `textMode`, `canSwitchText` and `SwitchText`. "Evolves into" goes. Related rows come from `cards.related`. |
| Collection editor | `CardCollectionEditorScreen(key: CardKey)` | Variants are the card's own list (0001). |
| Deck text importer | add `game` | Shown only when the game has a text format. |
| Settings | per #463 | Needs entries for games, languages per game and card text. |

**Shared composables in `:common:compose`**

| Today | Becomes |
|---|---|
| `PokemonCard`, `PokemonCardGrid`, `PokemonList` | `CardTile`, `CardGrid`, `CardList` |
| `PokemonCardBack` and three bitmaps | `CardBackPlaceholder` |
| `PokeballLoadingIndicator`, `SpinningPokeballLoadingIndicator` | `LoadingIndicator` |
| `DefaultEmptyView`, `SearchEmptyView` with character art | The same, with neutral art |
| `PokemonEvolution`, `icons/types/*`, `TiledTypeIcons`, `PokemonTypeColor` | Move to `:games:ui:pokemon` |
| `CardUiModel` (`SectionHeader(superType)`, `EvolutionLine`, `Tip.Pokemon` ...) | `SectionHeader(section)`, `Group`, `Single`, `Tip(DeckTip)`; `sizeOf(superType)` goes |
| (none) | `GenericSymbol`, `LanguageBadge`, `LanguageScopeSwitch`, `CapabilityNote` |

## Appendix C: how each game might use the extension points

Illustrative, from general knowledge of the games and from the fields the research note lists. Each game's own review decides, and nothing here was checked against live data.

| Game | Symbols | Deck sections | Boards | Expansion grouping |
|---|---|---|---|---|
| Pokémon | Energy types | Pokémon (with evolution lines), Trainer, Energy | Main | Series |
| Lorcana | Ink types | Card type | Main | Flat, newest first; Main and Promo |
| Magic | Mana symbols in costs and rules text | Card type | Main, sideboard; a commander slot in formats that have one | Year, with the expansion type as a filter |
| One Piece | Colours | Card type | Leader slot, main | Expansion type |
| Gundam | Colours | Card type | Main, and a second deck if its review finds one in the data | From card summaries *(unverified)* |
| Riftbound | Domains | Type | Decided in its review; the documented data is thin | Flat |

## Appendix D: games with gaps

"Flag" is the `GameCapabilities` member the UI reads.

| Gap | Source | What the UI does | Flag |
|---|---|---|---|
| Magic has no legality data | Not found in Scrydex's docs; decided in the roadmap | Validation checks construction rules. The summary strip and the details sheet say "Construction rules only". Format tags on deck cards and the legality filter are hidden. | `hasLegalityData` |
| Pokémon legality may be missing | *(unverified)*: queryable but not in the field list | If absent, Standard is derived from the regulation mark (0001) and the details sheet says so. | `hasLegalityData` |
| Riftbound's documented card has only type, domain, artist and rules | Research note | Card detail shows the image, header and rules text. Filters are whatever its schema lists. Deck sections group by type. Cost symbols are not drawn. | None: less data, same code |
| One Piece and Riftbound are in beta; Scrydex's terms allow beta features to be withdrawn | Research note | A "Beta" label wherever the game is listed. If the backend's config stops listing the game, its tabs show "catalog unavailable"; decks still open from snapshots. | `maturity`, `/v1/config` |
| Gundam has no documented expansions endpoint | *(unverified)*: the docs page is a 404 | Expansions are built from card summaries if that works (0001). If not, the tab explains and offers Browse. | `hasExpansionList` |
| One Piece reprint sets | 0001, section 4 | Browsing a reprint set works. Collection progress per expansion is hidden until One Piece's review settles how to count it. | `hasExpansionProgress` |
| Graded prices are "coming soon" for Magic, Gundam and Riftbound and "in beta" for One Piece | Research note | A graded collection entry shows no price (0001). | From `/v1/config` |
| Only Pokémon has a second language | Language scoping for other games is not documented | No language switch for other games. | `languages` |
| A game has no deck text format | Each game's review | The import and export entries are hidden. | `deckTextFormats` |
| Expansion has no logo or symbol (Lorcana has no symbol) | Research note | The expansion card falls back to the expansion's code as text. | None |
