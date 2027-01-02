# Design 0006: Multi-game UX

## Status

**Accepted (2026-12-29).** Revision 2. Tracking issue: #464 (parent #388). PR: #466.

- **Builds on:** design 0001 (card model) and design 0002 (Scrydex access and backend), both accepted.
- **Revised together with** design 0004 (pricing UI, PR #468) and design 0005 (settings, PR #467).
- **The one list of what the Phase 3 switch-over (#440) needs** across all three is [`switch-over-scope.md`](switch-over-scope.md), added with this revision.
- Facts about Scrydex come from `docs/research/scrydex-api.md`, written from the public docs without a live key. Anything marked *(unverified)* is flagged there as inferred, inconsistent or absent. [Amendment 6](#amendment-6) has what a live key showed.

## Amendment 1 (2026-12-29): partial translations and the Japanese tip

**Accepted by the maintainer on 2026-12-29** (PR #510). It follows from design 0001's amendment 2, which answers gaps found while building the domain types (#432, PR #508).

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 2, "Card text" | Says what "per field" means: an attack's name and text fall back separately, and a list that cannot be matched to the printed one shows as printed. | Design 0001 amendment 2, A2. |
| A2 | Section 2, "Card text" | A symbol whose canonical value is unknown is drawn from the printed value with `GenericSymbol`. | Design 0001 amendment 2, A4. |
| A3 | Section 2, "The tip" | Says when it shows, and points to design 0005 for its wording and setting. | Neither existed (#489). |

## Amendment 2 (2026-12-30): range bounds and the contains-match

**Accepted by the maintainer on 2026-12-30** (PR #525). It follows from design 0002's amendment 4, which gives the search schema and the query model what the filter sheet needs (#426, PR #519).

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 4, Appendix F | A range control reads its bounds from `SearchField.min` and `max`. Without both it has no slider, only the two number fields. | Design 0002 amendment 4, A1. The bounds may be null. |
| A2 | Appendix F | A text control produces a `Contains` clause, and nothing when it is blank. The same rule filters inside a deck. | Design 0002 amendment 4, A2. |

**Further maintainer decision** (2026-12-30, round 12). It is marked with its number where it applies.

| # | Point | Decision |
|---|---|---|
| P1 | A slider handle at the end of its track | That side of the range is open, so a card beyond the bound is still found. |

## Amendment 3 (2026-12-31): labels with arguments, and the suggested card in a tip

**Accepted by the maintainer on 2026-12-31** (PR #567, round 15). Building the presentation data (#476, PR #564) showed that a label could not carry a name, and that `DeckTip` had lost the card today's energy tip suggests. The maintainer decided both, and the points marked P below, in round 14. Round 15 settled the rest, marked R. `:games:api` and `:games:pokemon:impl` are merged with the old shapes, and no screen uses them yet.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 3 ("Labels"), Appendix A | A label is a `Label`: a key and an ordered list of string arguments. The game's `ui` module resolves it. | Maintainer decision (P5). The picker chip reads "evolves from Charmander", and a bare key has nowhere to put the name. |
| A2 | Section 3 ("Tips") | A tip's one label resolves to a title, lines of advice and a button text. | Maintainer decision (P5). Today's tips have all three. |
| A3 | Section 3 ("Tips"), Appendix A | `DeckTip` gains `suggestion`: a label with the type and count, the count, and the `CardKey` of a card. The text always shows. The card shows only when it is already stored, and nothing is fetched for it. | Maintainer decisions (P4, R1). Today's empty-energy tip suggests a basic Energy and how many to add, but downloads the cards to do so. |
| A4 | Section 3 ("Deck sections") | An evolution line with a missing middle stage is shown as separate single cards. | Maintainer decision (P3). Showing the cards apart makes the gap visible. |
| A5 | Section 3 ("Deck sections", "Expansion groups"), Appendix A | Cards with an unknown supertype go in an "Other" section, with a counter only when there are any. Expansions with no series go under an "Other" heading, last. | Maintainer decision (P6). They were listed under Pokémon, and under an empty title. The counter and the group's place were accepted in round 15. |
| A6 | Section 2, "Deck checks"; Appendix D | Format legality is a later rule (#565). While a game has no legality data, or a deck has no format, the check shows one note for the deck and lists no cards. Once there are data, a card whose legality is not known is "could not be checked", never legal. | Maintainer decision (P1), narrowed as described below. |
| A7 | Section 3 ("Deck tags") | The contents are checked once per format, and a tag requires card legality only. There is no format tag without legality data. The deck list's legality sort uses the tag. | Maintainer decisions (R2, R3). An unfinished deck keeps its tag, as today, and the fields the sort reads are deleted. |
| A8 | Section 2, "Deck text export"; Appendix A | `DeckSection` gains `exportName`, the plain heading for deck text. | Maintainer decision (R4). `GameUi.label` is `@Composable`, and export is not. |

**How A6 narrows P1.** Round 14 said that, until the rule exists, cards of unknown legality show under "could not be checked". Pokémon has no legality data today, so that would list every card of every deck and no deck would read as valid. No deck has a format to check against either: no Phase 3 screen or issue sets `Deck.format`. Design 0001, section 9 already says what to do without data: check construction rules only, and say so. P1's per-card listing therefore starts with #565.

**Errata** (Appendix A follows what PR #564 merged; no change of design)

| # | Correction |
|---|---|
| E1 | `DeckItem.Group` holds stages, because a link is drawn between stages and not between prints of one stage. `DeckItem.cards` gives an item's cards in the order they are drawn, and `DeckSection.count` is the number of copies in the section. |
| E2 | `GameDefinition` also has `pickers(card)` and `picker(id)`: "evolves from this card" needs a card, and a screen key holds only an id. |
| E3 | `FieldPresentation` is `FilterPresentation`, in a map by field id, and its `group` is a label key. |

**Where each piece lands**

| Issue | Piece |
|---|---|
| #477 | In `:games:api` and `:games:pokemon:impl`: `Label`, the `DeckTip` shape, computing the suggestion, `exportName`, the "Other" section, counter and expansion group, the published arguments and their tests. In the `ui` modules: `GameUi.label(Label)`, `GameUi.tip` and Pokémon's strings. |
| #481 | The locked chip draws `picker.label`. The tip's button opens `pickerId`. |
| #483 | The builder draws the tip's text and the suggestion. When the suggested card is stored, it also draws the card and adds it on tap. It deletes `BasicEnergyUseCase`. |
| #484 | The deck-level note, the "could not be checked" group, deck tags per format, and the deck list's legality sort. |
| #485 | Deck text takes its headings from `exportName` and skips a section that is not drawn. The image export places Other's cards last. It also decides how to handle the changed card order (section 2). |
| #488 | Card detail draws `RelatedCards.label`. |
| #440 | The expansion list draws `ExpansionGroup.label`, in its own move of that screen. |
| #565 | The legality rule, the `UncheckedReason` for it, and switching `hasLegalityData` on. |

## Amendment 4 (2027-01-01): what the switch-over built

**Accepted by the maintainer on 2027-01-01** (PR #628). The switch-over (#440) was built on `phase3/switch-over` before these points went through design review. This amendment lists where the merged code added wording or behaviour that this document did not specify, or departed from it. Quoted texts are the strings in the code. The text below is corrected in place and marked "amendment 4".

Status:

- **Accepted as built:** this document was silent, and the built behaviour is now the design. Where the text below says nothing on a point, the table is the specification.
- **Departure, accepted as built:** the code contradicted this document, whose text is corrected below.
- **Changed:** the built behaviour was not accepted. The text below states the decided behaviour, and the code does not conform until the row names the pull request that built it.
- **Follow-up accepted:** accepted 2027-01-01, and not built until the row names the pull request that did. The row describes what was built at the time, and the note what was decided.

| # | Where | This document | Built | Why | Status |
|---|---|---|---|---|---|
| A1 | Section 2, "Deck text export and import" | "Import reads English lists only" | The importer also reads the Japanese lines that DeckBox writes, with an expansion id such as `sv3_ja`. Japanese set codes such as `SV3` are still not read (`DefaultDeckTextParser`, `DecklistIds`, PR #615) | Otherwise DeckBox could not read its own export | **Departure, accepted as built** ([note](#amendment-4-a1)) |
| A2 | Section 2, "Deck text export and import" | "The export sheet warns" | A dialog before the text is shared: "This deck has Japanese cards" / "Other tools may not read the lines of these cards." with *Export* and *Cancel* (`TextExportWarning`, PR #615) | The app has no export sheet, only a menu with Text and Image | **Departure, accepted as built** ([note](#amendment-4-a2)) |
| A3 | Appendix B, "Card detail, pager" | `CardDetailScreen(key, source)` | `CardDetailScreen` has the card's key, name and image, and a `deckId` or `packId`. Only `CardDetailPagerScreen` has the sealed source (PR #611) | Browse opened from a deck is a search and is also about that deck, which one source cannot say | **Departure, accepted as built** ([note](#amendment-4-a3)) |
| A4 | Section 2, "Deck checks"; figure 09 | The figure ends with a "Passed" list | Not built (PR #613) | `Validation` carries issues only, so nothing says which rules passed | **Follow-up accepted**, not built: [#565](https://github.com/r0adkll/DeckBox/issues/565) ([note](#amendment-4-a4)) |
| A5 | Section 2, "Deck text export and import" | Silent on what an import costs | In direct mode neither *Import deck* nor the importer's Retry names its cost (`DeckTextImporterUi`, PRs #615 and #624). A33 is the part that contradicts a design | No design gives a text or a place | **Follow-up accepted**, built in [#639](https://github.com/r0adkll/DeckBox/pull/639) ([note](#amendment-4-a5)) |
| A6 | Figure 07 | A removable chip, "Fire ×", beside the language switch | Not built. The filter button shows that a filter is on (`BrowseUi`, PR #619) | No text specifies the chips, and a range or a text filter would need wording | **Follow-up accepted**, not built: [#632](https://github.com/r0adkll/DeckBox/issues/632) ([note](#amendment-4-a6)) |
| A7 | Section 2, "What follows the setting, and what follows the data" | "A Japanese card's link to its expansion, which always opens" | Card detail has no link to the expansion, for any card. The expansion itself does open with Japanese off (`InfoCard`, PR #619) | It had none before the switch-over either | **Follow-up accepted**, not built: [#633](https://github.com/r0adkll/DeckBox/issues/633) ([note](#amendment-4-a7)) |
| A8 | Section 3, "Related-card rows" | Silent on direct mode | In direct mode, and while the catalog is blocked, a row shows only what is stored, and is left out if its search never was. Nothing offers to load it (`CardDetailPresenter`, PR #611) | Each row is a search, so opening a card could cost 2 credits more | **Follow-up accepted**, built in [#642](https://github.com/r0adkll/DeckBox/pull/642) ([note](#amendment-4-a8)) |
| A9 | Section 2, "Deck checks"; figure 09 | Has the texts for copies and for a missing English name only | **Missing details:** "Some of its details are missing" / "The rules could not be checked for this card. Check yourself that the deck may have it, and how many copies." **Size:** "Too few cards" or "Too many cards" / "30 cards; the deck needs exactly 60.", "… needs at least 60." or "70 cards; the limit is 60." **Summary:** "No problems found", "Not checked", and "Tap for details." alone where the note on construction rules does not apply. **Pokémon:** "The deck has no Basic Pokémon", "2 ACE SPEC cards; the limit is 1", "2 Radiant Pokémon; the limit is 1" (`DeckCheckSheet`, `DeckCheckSummary`, `PokemonWording`, PR #613) | The check needs them | Accepted as built |
| A10 | Section 2, "Deck text export and import" | Silent on when the importer looks cards up | In direct mode only on *Import deck*; until then lines that are not stored are in grey italic. In backend mode they are looked up 500 ms after typing stops. A card that does not exist is marked, and no deck is made (`DeckTextImporterPresenter`, PR #615) | Typing must not spend credits | Accepted as built |
| A11 | Section 2, "Deck text export and import" | Gives the headings and their order, not the form of a line | `4 Charmander OBF 26` with no leading asterisk, and `Pokemon: 18`, where the count is copies. The importer also reads lines with an asterisk (`TextConverter`, PR #615) | The form that other tools write and read | Accepted as built |
| A12 | Section 2, "Scope" | Silent on a search that is already on screen | Changing the language runs the same search again without asking: in direct mode 1 credit, or none if it is stored. Expansions loads the other list in the same way. Changing back is free (`BrowsePresenter`, `ExpansionsPresenter`, PR #619) | Design 0005, section 4 lets the app load what is not stored | Accepted as built |
| A13 | Section 2, "Badges" | A badge in decks, booster packs and favorites | None on the small images of the deck list, the booster pack list and the pager, nor in the check sheet (PR #616) | The lists only have image addresses. Figure 09 draws none in the sheet | Accepted as built |
| A14 | Section 8 | Printed names are tagged as Japanese | Series headings and artist names are not (`ExpansionsContent`, `InfoCard`, PRs #616 and #617) | The catalog does not say which language they are in | Accepted as built |
| A15 | Section 2, "Favorites" | A list in every language, with badges and no scope switch | No filter, edit mode, grid size button or collection bar. Kept: the count on a tile, the long press to the collection editor, and the grid size of expansions. The row on Expansions also shows while the list loads or fails (`FavoritesUi`, `ExpansionsContent`, PRs #611 and #619) | The old screen had them because it was an expansion | Accepted as built |
| A16 | Section 2, "Favorites" | The pager's source is an expansion, a search, favorites or a deck | Also a booster pack. A card on Browse now opens in the pager, over the search (`PagedCards`, `BrowsePresenter`, PR #611) | Nothing else would use the search source | Accepted as built |
| A17 | Section 2, "Favorites" | Silent on what the pager loads | The stored pages of an expansion or a search, and the next one within three cards of the end. Favorites, decks and packs are read once, in the builder's order (`CardDetailPagerPresenter`, PR #611). What each card then fetches is A34 | Opening it from an expansion or a search costs nothing unless the card is near the end, where scrolling the list would have cost the same | Accepted as built |
| A18 | Section 3, "Card detail"; section 5 | Silent on the old tint and labels | The card is no longer tinted by its type, "Set" reads "Expansion", and the number is as printed (`InfoCard`, PR #609) | A shared screen does not know a game's colours, and the glossary says expansion | Accepted as built |
| A19 | Section 2, "Deck checks" | Silent on legality outside decks | Not shown on card detail, and the legality row is gone from expansion cards (PRs #609 and #617) | Pokémon has no legality data, and an expansion has none in the new model | Accepted as built |
| A20 | Section 3, "The card picker" | A locked chip above the user's own filters | Under the search bar and at the top of the sheet, read out as "Fixed filter: Trainer". *Clear all* leaves it. On an expansion the sheet shows the expansion in the same way (`FixedFilterChip`, PRs #608 and #617) | The user's filters are in the sheet, which is usually closed | Accepted as built |
| A21 | Section 4 | Silent on the grid size button, which was in the old filter | In the search bar on Browse and in the top bar of an expansion, beside the filter button (PRs #608 and #617) | The new sheet has no place for it | Accepted as built |
| A22 | Section 4 | "Expansion options are loaded per scope" | Loaded only when the sheet opens (`BrowsePresenter`, PR #608) | The list can cost a credit, and most visits never open the sheet | Accepted as built |
| A23 | Section 2, "Search" | Silent on how text matches | Anywhere in a name; before, only at its start (`BrowsePresenter`, PR #608) | "charizard" missed "Dark Charizard" | Accepted as built |
| A24 | Figures 07 and 10 | The hint "Search Pokémon cards" and the title "Expansions" | As before the switch-over: the hint is "Search for any card", and Expansions has no title (PR #619) | Seen only in the figures | Accepted as built |
| A25 | Section 3 | Silent | The download button is gone from expansion cards (PR #619) | It did nothing | Accepted as built |
| A26 | Section 3 | Silent | The deck builder's switch "Only show cards in collection" is gone (PR #627, #614) | It did nothing | Accepted as built (round 19) |
| A27 | Section 3, "Deck tags" | The deck list has a legality sort | The booster pack list does not offer one. A saved one counts as "Last updated" (`BoosterPackOrder.kt`, PR #610) | A pack has no format and is not checked | Accepted as built |
| A28 | Section 3 | Silent on errors | "Uh-oh! Unable to load this card", "… these cards", "… more cards", "… this expansion", "… your decks", "Uh-oh! Unable to look up these cards" and "Uh-oh! Looks like the expansions failed to load." All but the first, and the related rows on card detail, come with "Retry". The importer's Retry looks the cards up and does not import them (PRs #609, #617, #623 and #624) | A failure looked like an empty list, or loaded forever | Accepted as built. Retry is changed by amendment 6, A9 |
| A29 | Section 3 | Silent | "No cards found" for an empty related row, and for filters that find nothing without a search text (PRs #609 and #623) | The old texts named a Pokémon row, or quoted an empty search | Accepted as built |
| A30 | Section 3 | Silent on an expansion whose size is not known | "12 of ?", and no progress bar (`CollectionProgress.kt`, PR #617) | The catalog may not give the number | Accepted as built |
| A31 | Section 3 | Silent on a deck without a name | "Added to deck", without the name (`CardDetailPresenter`, PR #602) | It said `Added to ""` | Accepted as built |
| A32 | Section 7 | Silent on a new deck or pack that was never changed | It is not stored. If the system ends the app while one is open, coming back closes the deck builder, and the booster pack builder shows its error view (PRs #610 and #612) | Leaving an untouched deck should leave nothing behind | Accepted as built |
| A33 | Section 2, "Deck text export and import"; design 0002, "Direct mode" | Design 0002: "Nothing stored is refetched automatically", and a refresh shows its cost first | On *Import deck*, when a set code is not in the stored expansion list and the list is past its window, the importer fetches the list again. In direct mode that is 1 credit per 100 expansions, and the button does not say so (`DefaultDeckTextParser.findExpansions`, PR #615) | The code may belong to an expansion newer than the list | **Changed**, built in [#639](https://github.com/r0adkll/DeckBox/pull/639) ([note](#amendment-4-a33)) |
| A34 | Section 2, "Favorites"; design 0004, Appendix B | "Card detail, card not stored: automatic, 1 credit". Silent on cards reached by swiping | Each page of the pager is a card detail, and fetches by itself if its prices are not stored. In direct mode, swiping through favorites, a deck or a pack can cost 1 credit per card. An imported deck is the worst case, because an import stores cards without prices. A tap far along the strip of small images may also load cards it passes (`CardDetailPagerUi`, `CardPricesPresenter`, `DefaultDeckTextParser`, PRs #611, #615 and #618) | Cards opened from an expansion or a search come with prices. That these do not was missed. The strip is reasoned, not observed | **Follow-up accepted**, built in [#637](https://github.com/r0adkll/DeckBox/pull/637) ([note](#amendment-4-a34)) |
| A35 | Section 3 | Silent on lists that cannot be read | The booster pack list, the booster pack picker, the collection editor and both builders show "A Snorlax has blocked the path." / "Please try another way.", without Retry. The deck picker looks as if there were no decks (`BoosterPackUi`, `BoosterPackPickerUi`, `CardCollectionEditorUi`, `SectionBuilder`, `DeckPickerPresenter`) | Left over from before the switch-over. A28 covers the other screens | **Follow-up accepted**, not built: [#635](https://github.com/r0adkll/DeckBox/issues/635) ([note](#amendment-4-a35)) |
| A36 | Section 8 | Silent on these screen-reader texts | "Has problems", "Edit cards", "Add a copy of …" and "Remove a copy of …" in the builders; "Logo of …" on Expansions; "Edit collection" and "Stop editing collection" on an expansion (`SectionBuilderSheet`, `SectionBuilder`, `SectionList`, `ExpansionImages`, `expansions_ui_strings.xml`) | Icons and images need a name | Accepted as built |

A5, A33 and A34 come from [#629](https://github.com/r0adkll/DeckBox/issues/629) and are built ([#637](https://github.com/r0adkll/DeckBox/pull/637), [#639](https://github.com/r0adkll/DeckBox/pull/639)). As first built, the items of #629 could spend Scrydex credits in a way the designs do not allow or do not say, or hide that a request failed. None of them could happen, because no build links a direct client yet. #629 blocks the one that will (#431). The table describes them as built, and the notes say what was decided.

<a id="amendment-4-a1"></a>**A1. Japanese lines in an import.** The form of the ids was provisional until #425. Amendment 6, A3 settles it.

<a id="amendment-4-a2"></a>**A2. The export warning.** The decision covers the dialog and its texts.

<a id="amendment-4-a3"></a>**A3. The key of card detail.** Nothing a user sees changes.

<a id="amendment-4-a4"></a>**A4. The "Passed" list.** Decided: it is dropped from figure 09, and is looked at again with the legality rule (#565).

<a id="amendment-4-a5"></a>**A5. The cost of an import.** An import costs 1 credit for every 100 cards of a language that are not stored, and more if the expansion list is missing or old (A33). Decided: before the direct client is linked (#431), the button names the cost, such as "Import deck · about 2 credits", and Retry in the same way. It can only be an estimate, because without the expansion list the cards are not known.

**Decided by the implementation, not yet seen by the maintainer** ([#639](https://github.com/r0adkll/DeckBox/pull/639)). When the expansion list has to be fetched and none is stored, its length is not known, and a list of more than 100 expansions takes more than one request. The buttons then say "Import deck · at least 2 credits" and "Retry · at least 2 credits", with the cost of one page of the list and of the cards, if every line names a card that exists. With a stored list, however old, its length is used and they say "about".

<a id="amendment-4-a6"></a>**A6. Filter chips under the search bar.** Decided: a follow-up, not blocking, for a row of removable chips, one per selected filter, with wording for ranges and text. Amendment 5 specifies them.

<a id="amendment-4-a7"></a>**A7. From a card to its expansion.** Decided: a follow-up, not blocking, that makes the "Expansion" entry on card detail open `ExpansionDetailScreen`, for cards of every language. In direct mode an expansion that is not stored then costs 1 credit per 100 cards.

<a id="amendment-4-a8"></a>**A8. Related cards in direct mode.** Little else stores these exact searches, so the rows will almost always be missing. Decided: a follow-up, before desktop ships, that keeps each row's title and puts a button under it, such as "Load · 1 credit". After a failure that cannot succeed the button goes (amendment 7, A3).

<a id="amendment-4-a33"></a>**A33. An old expansion list on import.** Decided: in direct mode the importer fetches the list again only once the button names the cost (A5). Until then it uses the stored list and marks the line as not found.

<a id="amendment-4-a34"></a>**A34. Prices while swiping.** Decided: in direct mode only the card that the user opened fetches by itself. A card reached by swiping shows "Prices not loaded." and a button with the cost.

<a id="amendment-4-a35"></a>**A35. Failures without Retry.** Decided: a follow-up, not about credits and not blocking, that gives each of these lists the error view of A28 with a text of its own.

## Amendment 5 (2027-01-01): applied filters under the search bar

**Accepted by the maintainer on 2027-01-01** (PR #643). Figure 07 draws a removable chip, "Fire ×", under the search bar on Browse. The switch-over did not build it, because no text specified it (amendment 4, A6). [#632](https://github.com/r0adkll/DeckBox/issues/632) asks to specify the wording, then build. This amendment is the first half. It is accepted, so building can start, and #632 stays open until the chips are built.

The rules are in section 4, ["Applied filters"](#applied-filters), with figure 11. The strings are in Appendix F.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 4 | Every filter that the user applied in the sheet gets a chip. The search text, the language and a locked chip do not. | Each of those already has its own control or chip on the screen. |
| A2 | Section 4 | A chip reads "label: value", such as "Type: Fire". **Departs from figure 07,** which says "Fire". | Pokémon has "Fire" under Type, Weakness and Resistance. |
| A3 | Section 4 | One chip per selected value. **Narrows amendment 4, A6,** which says one per selected filter. | A count, such as "Rarity: 3 selected", hides what is selected, and removing it would drop all three. |
| A4 | Section 4; section 8 | The chips have a row of their own, which scrolls sideways beside a fixed *Clear all*. **Departs from figure 07,** which draws the chip beside the language switch, and from "Filter chips wrap" in section 8, which now means those in the sheet. | On a phone the switch leaves room for about one chip. The row stays on screen while the cards scroll, so wrapped chips could fill a small screen. |
| A5 | Section 4 | Removing a chip waits for the same pause as typing, then searches. In direct mode that can cost 1 credit, and the chip does not say so. | The user changes the search on screen, as by typing. |
| A6 | Section 4 | *Undo* after *Clear all*. | Many selections, or a typed text, are slow to make again. |
| A7 | Section 4 | The chip is one button. Its name, keys, focus and announcements are specified. | Section 8 has nothing for it. |

**Maintainer decisions** (2027-01-01)

| Row | Point | Decision |
|---|---|---|
| A5 | Cost of removing a chip in direct mode | It can cost 1 credit, and no cost is shown |
| A2 | Field name | On every chip |
| A4 | Overflow | One row that scrolls sideways, with *Clear all* fixed at its end |
| A3 | Several values of one field | One chip per value |
| A6 | *Undo* | After *Clear all* only |

**For the implementation issue**

- **`:ui:filter`:** the ordered list of chips, the row, and a `FilterUiEvent` that removes one value, or a whole range or text, from the latest selection, so that two quick removals both count. Another puts the cleared filter back. The sheet and the chips share the wording of a range (`summary()` in `FilterControls.kt`).
- **`:ui:browse`:** two values where there is one today. `FilterUiState.applied` draws the chips. A new *searched* value, the text and filter of the last search, is saved with the screen and feeds the query, the results and their texts. `hasScopeRow` counts the chip row too.
- **`:common:compose`:** `CardGrid` can read its cards with `LazyPagingItems.peek`, which loads no page, during the pause. `stringResourceOfName` takes a label as a second argument and keeps the language of the name.
- **No change** to `:games:api`, `:games:pokemon:*`, the query, the schema or a database.
- **Tests:**
  - *wording and order:* every kind of selection, a reversed range, an unknown option, a field without a label, a selection that gives no clause, an expansion that is not stored or not read yet;
  - *removing:* one value of several, the last value, a range, a text; *Clear all* and *Undo*; a double tap;
  - *requests in direct mode* (`BrowseRequestsTest`): one for three quick removals, two for two slow ones, one when text is typed just before; one when the pause is ended by clearing the text, by a change of language (without the old expansions) or by closing the sheet after more than 500 ms; none for a stored search, for *Undo* in the pause, with no key or at the limit, for a restored expansion filter, or for scrolling, *Refresh* and *Retry* in the pause; one more when a filter is put back whose search was still loading;
  - *the pause:* the last chip removed from an empty result keeps its text until the search runs;
  - *accessibility:* names, announcements, touch targets, keys and focus.
- **By hand:** TalkBack and VoiceOver after a removal, a held key on each desktop system, and the mouse wheel over the row.

<a id="amendment-6"></a>
## Amendment 6 (2027-01-01): what the live API returns

**Accepted by the maintainer on 2027-01-02** (PR #648). From the first measurement with a live key (#425), made on 2027-01-02 UTC. The findings are in `docs/research/scrydex-live-verification.md`, merged with PR #646. It goes with amendment 7 of designs [0001](0001-multi-game-card-model.md#amendment-7) and [0002](0002-scrydex-access-and-proxy.md#amendment-7), which have the evidence and questions Q1 to Q4.

| # | Where | Change | Why |
|---|---|---|---|
| A1 | Section 2, "Search"; section 4 | In direct mode a Japanese search matches the English name too, and filters take English values. | Measured. |
| A2 | Section 4, "Rules" | In direct mode several choices at once can find more than was chosen, and there is no attack damage range (Q4). | Design 0002, amendment 7, A4. |
| A3 | Section 2, "Deck text export and import" | A line ends with the part of the card's id after its expansion's id, not `number`. The form is no longer provisional. | The two are the same on 1,183 of 1,191 numbered cards. They differ on `cel25c-20_A`, `cel25c-4_A` and six Charizards in old Japanese expansions, such as `base1_ja-21` with the number 6, and a line with the number would not lead back to those. |
| A4 | The same | When a code stands for several expansions, the importer takes only a card with the line's name, loosely compared. Otherwise the line is not found. **Some lines that are found today will not be** (Q6). | "Charizard CEL 4" from another tool means `cel25c-4_A`. Today the importer takes the other card with the number 4, `cel25-4`, without a word. |
| A5 | Section 3, "Tips" and "Expansion groups" | `sve-1` to `sve-8` are confirmed, and every expansion has a series. | Measured. |
| A6 | Section 2, "Deck checks"; section 3, "Deck tags"; Appendix D | #565 builds the format rule on Scrydex's statuses, with caveats (Q2). The tags and the "Legality" sort work once it does. Two points are open. | Maintainer decision. What is wrong with the statuses is in design 0001, section 9. |
| A7 | Appendix D | Gundam's expansion list exists, and One Piece's reprints come with the expansion. | Measured. |
| A8 | "To verify with a live key" | Says what is answered. | |
| A9 | Amendment 4, A28 | **Changes accepted text:** in direct mode these "Retry" buttons name their cost, and a search that cannot succeed has none. | Design 0005, amendment 5, [Q5](0005-settings.md#amendment-5-q5). |

**Maintainer decisions** (2027-01-02)

| Row | Point | Decision |
|---|---|---|
| A2 | Attack damage filter in direct mode (Q4) | Left out, also inside an expansion |
| A4 | Lines with a shared set code (Q6) | The name has to match, loosely compared. A line reported as not found is better than the wrong card |
| A6 | Format legality (Q2) | Scrydex's data with caveats. #565 stays open and the "Legality" sort stays |
| A9 | Retry in direct mode (Q5) | Names its cost, and nothing that was charged is repeated without a tap. **Changes the accepted amendment 4, A28** |
| | Pokémon TCG Pocket cards (Q3) | Hidden everywhere |

<a id="amendment-6-q6"></a>**Q6. Lines with a code that several expansions share,** as it was put. Chosen: the first option. Nine English codes are shared, such as `BRS`, `LOR`, `SIT` and `CRZ`, and they include whole main sets.

| Option | Effect | To build |
|---|---|---|
| **Recommended: the name has to match** (A4) | Never a wrong card. A line whose name is spelled differently is reported as not found, and the user can add that card by hand | Small |
| As today: if no name matches, take the first card with that number | Such lines are found, and now and then the deck silently gets a wrong card | Nothing |

<a id="amendment-7"></a>
## Amendment 7 (2027-01-02): the importer's errata, and two buttons

**Accepted by the maintainer on 2027-01-02** (PR #PRNUM, round 21). A1 and A2 are errata from building amendment 6, A4 (#651, PR #662). A3 is a decision that follows PR #663, which removed Retry after a failure that cannot succeed. It goes with [amendment 8 of design 0002](0002-scrydex-access-and-proxy.md#amendment-8) and amendment 6 of design 0005.

| # | Where | This document | Built | Why | Status |
|---|---|---|---|---|---|
| A1 | Section 2, "Deck text export and import" | Names are compared ignoring case, accents, extra spaces and a part in parentheses at the end | ’ ‘ ʼ \` and ´ also count as a straight apostrophe (`looseName`, PR #662) | Other tools write "Boss’s Orders" | Accepted as built (round 21) |
| A2 | The same | Gives the words for a line that is not found, but not their place | "No card has this name and number: {line}" stands above the text, one for each such line, and both the name and the number are underlined (`DeckTextImporterUi`, PR #662) | The importer had no place to say anything about a line | Accepted as built (round 21) |
| A3 | Amendment 4, A8; design 0005, Appendix E, "Catalog states" | In direct mode a related row offers "Load · 1 credit", and stored cards past their window offer *Refresh* | Both stay after a failure that cannot succeed (PR #663) | The user could pay again for the same rejection | **Changed:** neither is offered after such a failure. Not built: [#665](https://github.com/r0adkll/DeckBox/issues/665) |

**Maintainer decisions** (2027-01-02, round 21)

| Row | Point | Decision |
|---|---|---|
| A1, A2 | X6. The importer as built | Confirmed |
| A3 | X7. The two buttons left after a failure that cannot succeed | Both are removed, in a follow-up issue |

## Changes in this revision

This revision answers the independent review on PR #466 and applies the maintainer's round 6, round 7 and round 8 decisions.

**Maintainer decisions applied**

| Decision | Effect here |
|---|---|
| Games are a module group per game, as Campfire groups a feature: `:games:<game>:impl` and `:games:<game>:ui` | Section 3. The "rules might run on the backend" argument is dropped; the split follows the project's own module convention. |
| The filter sheet is rebuilt from the search schema **for the switch-over** | Designed in section 4 and listed as an early, explicit task in the scope document, against the reviewer's advice to defer it. The risk is stated there. |
| Japanese and English prints are the same card for deck checks; a card that cannot be matched is "could not be checked" | Section 2. A missing English name now makes the card unchecked, which closes the false pass the review found. |
| Japanese cards show English text where available, printed name always visible | Section 2. The wireframe that showed "Printed" selected is corrected. |
| Pokémon character art, Poké Ball loaders and the bundled card-back images are removed before the first public release; today's energy symbols stay; each later game's symbols are decided in its own review | Section 5. |
| Beta games are listed with a Beta label. The app keeps the name DeckBox with a game-neutral subtitle | Sections 5 and 6. |
| Design 0005 owns game and language settings | This document's `GameSettings` and its `:features:mygames` data layer are gone. Section 2 names what it reads. |
| The attribution credits Scrydex by name as the source of card data and prices, beside the card copyright holders (2026-12-29, round 8; delegated by the maintainer to the coordinator) | Section 5. The wording is a draft in design 0005 that the maintainer must approve before public release. |
| 2027-03-01 is a target, not a hard deadline, and no fallback applies automatically (2026-12-29, round 8; delegated by the maintainer to the coordinator) | The scope document is reworded. The older filter specs are used only if the maintainer chooses that (Alternatives). |

**Review items, by number in the review**

| # | Review item | Resolution |
|---|---|---|
| 1 | Module cycle; `:backend:contract` missing | Data types sit in `:games:api`, below both the shared widgets and the game modules. The Compose contract is a separate small module. The table names every edge (section 3). |
| 2 | The switch-over list was incomplete | Replaced by [`switch-over-scope.md`](switch-over-scope.md), which includes the filter sheet, deck tags from computed validation, the picker, the settings interface and the Japanese tip. The fallback keeps structured validation. |
| 3 | Favorites has no key | Its own `FavoritesScreen(game)` (section 2). |
| 4 | "Filters survive a change of scope" is false for the expansion filter | It is cleared with a notice, and expansion options load per scope (section 4). |
| 5 | Two sources of truth for the current game; first root key unspecified | The root key is the source of truth. A factory builds the first stack; restoration rules are stated (section 7). |
| 6 | Language edges | Each is specified in section 2: Japanese switched off again, the copy-limit false pass, the text default, partial translations, deck text export. |
| 7 | No accessibility section | Section 8. |

Responses to the "should consider" items and the conflicts table are in [Appendix E](#appendix-e-responses-to-the-review).

## Summary

1. **One current game scopes the app.** The four root tabs show one game at a time. A switcher appears only when the user has more than one game, so the first release looks like today's app.
2. **The game travels in screen keys.** Root screens take a `Game`; card and expansion screens take design 0001's keys.
3. **Language is a scope on catalog screens, not a mode of the app.** Browse and Expansions get an English/Japanese switch once Japanese is on. Decks, booster packs and favorites mix languages.
4. **Shared screens own everything; a game supplies data and a few leaves.** Rules, filters, deck sections and grouping are plain data from the game's `impl` module. Its `ui` module supplies only symbols, the attributes block on card detail, and strings.
5. **Filters are built from the game's search schema,** not written per game.
6. **The app's identity is neutral.** A game gets one accent colour and a project-drawn glyph, used only where a game is named.

## Context

DeckBox's UI assumes Pokémon as thoroughly as its data model does. From the code on `modern`:

| Area | Today |
|---|---|
| Root (`app/common/.../root/Home.kt`) | Four tabs: Decks, Booster packs, Expansions, Browse. A bottom bar at compact width or height, otherwise a rail. A second back stack shows detail screens beside the main one; `ExpansionDetailScreen` is the only screen that asks for it. |
| First back stack | Built as `listOf(DecksScreen())` in three platform entry points, above the root. |
| Screen keys (`common/screens/Screens.kt`) | No key carries a game. `BrowseScreen` takes a `SuperType`; card and expansion screens take bare ids. |
| Favorites | A pseudo-expansion, `Expansion.FAVORITES`, handled inside the expansion detail and card pager presenters. |
| Filters (`ui/filter`) | `FilterUiState` hard-codes the three supertypes, subtypes and rarities. Five concept-specific specs: type, attribute, rarity, expansions, slider. |
| Deck builder (`common/compose/widgets/builder`) | `CardUiModel` groups by `SuperType`, draws evolution lines, and has tips named Pokémon, Trainer and Energy. `AddCards` takes a `SuperType`. |
| Deck list | `TagSlice` reads `legalities.standard`, `.expanded` and `.unlimited`. |
| Deck export | `TextConverter` and `ImageConverter` group by `SuperType`. |
| Card detail | `InfoCard` draws HP, type icons, weaknesses, resistances and retreat cost. |
| Collection | No collection list screen exists: only the per-card editor and progress bars on expansions. |
| Art | Poké Ball loaders, empty views drawn with seven Pokémon characters and props, and three bundled bitmaps of the real card back. |
| Icons | Project-owned Pokémon vectors, plus the material-icons library in 71 files (#416 replaces it). |

Design 0001 gives the UI what it needs to stop assuming: `Game`, keys with game and language, `GameDefinition`, and canonical English values beside native text. It left presentation to this document.

**Campfire's root** (`LoggedIn.kt`) is the model for the chrome: an adaptive layout, a second back stack for the supporting pane, and an account switcher in the navigation chrome that hides when there is one account. Campfire keeps its scope ambient (root screens are objects; the session keys the composition). This design departs from that for the game, and section 7 says why.

## Goals and non-goals

**Goals**

1. A user who plays one game never sees multi-game machinery.
2. Adding the second game needs no change to navigation, screen keys or saved state.
3. No feature module branches on the game.
4. Shared UI carries no publisher's artwork, and the app never implies endorsement.
5. A feature a game cannot support is hidden or annotated, never shown broken.
6. What the switch-over needs is named, sized and separate from what waits.

**Non-goals**

- Price presentation: design 0004.
- The layout of Settings and the settings themselves: design 0005.
- Each game's own rules, formats, filters, boards and symbols: that game's review in Phase 4.
- A collection list screen, and collection value across games. "Collection" here means the per-card editor and expansion progress.
- Accounts, tiers and ads: design 0003.
- Deep links. None exist, and a link to a deck cannot be stable until sync or sharing is designed.

## Proposal

### 1. Choosing and switching the game

**One current game, app-wide, chosen from "My games".**

- **My games** is the set of games the user plays; **the current game** is one of them. Both are settings in design 0005's `GameSettings`.
- **The switcher** is a button with the current game's glyph and name, drawn only when My games holds more than one game. It lists My games, each with a count of decks and of owned cards (two count queries on the user database), marks Beta games, and ends with "Add or remove games".
- **Where it sits.** With a rail it is the rail's header and opens a dropdown. On phones it sits at the start of the top bar and opens a bottom sheet. Each root screen owns its top bar today and Browse's is a full-width search field, so the switcher comes from a shared app-bar module (`:ui:appbar`, the way Campfire places its library switcher), not from a screen embedded four times. On compact Browse and Expansions it takes the leading slot and the language switch stays on its own row beneath.
- **Switching** calls `resetRoot` to the same tab for the new game with Circuit's `saveState` and `restoreState`, so each game keeps its own back stack, scroll position and query per tab. The supporting pane is cleared.
- **A screen that shows one thing is scoped by that thing.** A deck, card or expansion renders with its own game, whatever the current game is, and opening it does not change the current game.

![Home with one game](assets/0006/02-home-one-game.svg)

![Home with several games](assets/0006/03-home-several-games.svg)

![Game switcher](assets/0006/04-game-switcher.svg)

All of this is Phase 4. In Phase 3 the game is the constant `Game.Pokemon` and nothing above is drawn.

**Why this model.** The alternatives are every game mixed with a filter on each screen, or game tabs inside each section. Mixing serves one real want, seeing every deck at once, and pays for it everywhere else: search and expansion lists are one request per game, and a list of decks from games that cannot be combined needs "New deck" to ask for a game every time. Tabs per section, kept in sync, are this model with a more expensive control. The comparison table is in [Appendix C](#appendix-c-the-three-models-compared-and-first-run).

**What it costs.** A player of several games cannot see all decks in one list, and switching takes two taps. A cross-game deck list could be added later as a view inside Decks.

**First run** is unchanged while only Pokémon ships. What a second game adds is in [Appendix C](#appendix-c-the-three-models-compared-and-first-run).

### 2. Languages

Decided already: English is the default, Japanese is switched on per game, a search runs in one language, and decks may mix languages (design 0001).

![Language scope and Japanese card text](assets/0006/07-language-scope.svg)

For the "Fire ×" chip, figure 11 in section 4 replaces this figure *(amendment 5, A2 and A4)*.

![Expansions with a second language, and a card with no translation](assets/0006/10-expansions-language.svg)

**What follows the setting, and what follows the data.**

| Follows the *setting* (Japanese switched on for the game) | Follows the *data* (the card or list at hand) |
|---|---|
| The "English \| 日本語" scope switch on Browse, Expansions and the deck builder's card picker | The language badge on a tile |
| The Japanese expansion list | The Printed/English text switch on a Japanese card |
| The "Japanese cards exist" tip | A Japanese card's link to its expansion, which always opens |

So switching Japanese off again removes the scope switch and resets the scope to English, and every Japanese card already in a deck, booster pack or favorites still shows its badge, its text switch and its prices.

**Scope.**

- The scope switch is drawn only when the game has more than one language on. The last scope is one setting per game, shared by Browse, Expansions and the card picker: changing it in one changes the others.
- The scope is read from settings by the presenter, not carried in the screen key. That is the ambient pattern this design rejects for the game (section 7). It is accepted here because a restored screen in the "wrong" language is still a correct screen, and the alternative puts a language in four more keys for a preference.

**Badges.** A language badge ("JA") is drawn on a card that is not English, only in lists that can mix languages: decks, booster packs and favorites. A search or an expansion in one scope draws none, because the switch already says which language is shown.

**Favorites** becomes its own screen, `FavoritesScreen(game)`, opened from the Favorites row on Expansions. It lists the game's favorites in every language, with badges and no scope switch. The pseudo-expansion goes; the card pager takes its source as a sealed type (an expansion, a search, favorites, a deck).

**Names.** A Japanese card shows its printed name, always, with the English name beside it where Scrydex provides one. Sorting and grouping use the English name and fall back to the printed one.

**Card text** (maintainer decision).

- The default is English where available. A "Printed | English" switch on card detail changes it; the choice is design 0005's card text setting.
- **Translation is per field.** In English mode each attack, ability and rule shows its translation if it has one and its printed text if not. The switch is drawn when at least one field has a translation. A card with none shows printed text and a line saying no translation is available.
- *(Amendment 1, A1.)* The name and the text of an attack or ability fall back separately. If Scrydex's translated list has a different length from the printed one, the mapper cannot tell which entry belongs to which, so that whole list shows as printed. The switch is drawn when `CardAttributes.Pokemon.translation` is not null (design 0001, section 3).
- Symbols do not change with language: they resolve from canonical values. Where a canonical value is unknown, `GenericSymbol` shows the printed one *(amendment 1, A2)*.

**Deck checks** (maintainer decision).

![A deck that mixes languages, and cards that could not be checked](assets/0006/09-mixed-language-deck.svg)

The figure's "Passed" list is dropped *(amendment 4, A4)*.

- **English and Japanese prints of a card count as the same card** for the copy limit, matched on the English name. Language is irrelevant to format legality: a Japanese print is checked exactly as its English print is. **Scrydex's statuses do not allow this as they are:** they differ between the two prints, and nothing links one to the other. How #565 checks Japanese prints is open ([Q2](0001-multi-game-card-model.md#amendment-7-q2)) *(amendment 6, A6)*.
- **A card that cannot be matched is "could not be checked".** That covers a card the canonical mapper could not complete, and a card with no English name. Such a card is never passed silently and never counted as a separate card. This closes a false pass in design 0001, where a missing English name fell back to the printed name and four English plus four Japanese copies would validate; it needs the amendment listed below.
- **Format legality has no rule yet** *(amendment 3, A6)*. #565 builds it on Scrydex's statuses, with basic Energy always legal and a note that bans may be missing. Some results will be wrong (design 0001, section 9, "The format rule") *(amendment 6, A6)*.
  - *The game has no legality data* (`GameCapabilities.hasLegalityData` is false, as for Pokémon today), *or the deck has no format:* the check sheet shows one note for the whole deck, "Construction rules only. Not a legality check." (figure 09). The note is not an issue: it lists no cards and does not make the deck invalid. The screen derives it from those two values.
  - *The game has data, and the deck is checked against a format:* a card with no value for that format, or with a value the game does not recognise, is `Unchecked`. A recognised value other than legal is a broken rule.
  - No Phase 3 screen sets `Deck.format`, so every deck shows the note until a later design lets the user choose one. Until then the second case is used only for deck tags (section 3).
  - *(Amendment 6, A6.)* So the note about bans has no place yet: the sheet shows the note above for every deck, and the tag stands on the deck list. Where the user reads it, and its words, are open and come before #565 is built.
- The summary never says a deck is valid while any card is unchecked, and the unchecked cards are listed with what the user should check by hand.

**Deck text export and import.**

- Export writes every card. A Japanese card has no English expansion code, so it is written with its own expansion id, and a dialog before the text is shared warns that other tools may not read those lines *(amendment 4, A2)*.
- **The last part of a line** is what follows the expansion's id and a hyphen in the card's id, for every card *(amendment 6, A3)*. It is the card's number on nearly all cards. The importer joins the two again, so every line that DeckBox writes leads back to its card.
- **A code that several expansions share,** such as `CEL` *(amendment 6, A4)*. The importer looks in all of them and takes the card with the line's name. Names are compared ignoring case, accents, extra spaces and a part in parentheses at the end, such as "Boss's Orders (Cyrus)". The characters ’ ‘ ʼ \` and ´ count as a straight apostrophe *(amendment 7, A1)*. If none matches, or the line has no name and more than one expansion has such a card, the line is not found, and the importer says "No card has this name and number: {line}" ([Q6](#amendment-6-q6)). That stands above the text, one for each such line, and the line's name and number are underlined *(amendment 7, A2)*. With a code of one expansion the name is not checked, as before.
- A section's heading in the text is `DeckSection.exportName` *(amendment 3, A8)*: "Pokemon", "Trainers", "Energy" and "Other", as plain English from the game's `impl`. It belongs to the text format, so it is not translated and is not a label. An empty Other section is left out, so it adds nothing to the text of an English deck. The other three headings are written even when empty, as today.
- **The text of an English deck may still change.** Sections sort their cards by name and put evolution lines first, and a Trainer that starts a line, such as a fossil, moves to the Pokémon section. Today's export keeps the deck's own order. #485 decides how to handle this.
- Import reads English lists, and the Japanese lines that DeckBox itself writes *(amendment 4, A1)*.
- **In direct mode an import names its cost** on *Import deck* and on Retry, and fetches a stored expansion list again only when that cost is shown *(amendment 4, A5 and A33)*. Built in [#639](https://github.com/r0adkll/DeckBox/pull/639).
- `TextConverter` and `ImageConverter` are rewritten against deck sections at the switch-over, since `SuperType` is deleted.

**Search.** On the backend a Japanese-scope search matches the printed or the English name (design 0002). In desktop direct mode it does too: "hariz" finds リザードン *(amendment 6, A1)*. A text with `"`, `*` or `\` is not sent there (design 0005, Appendix E). The maintainer has accepted small differences.

**The tip.** Browse shows a one-time tip that Japanese cards can be switched on. It shows while the game offers Japanese and `GameSettings.japaneseTipDone` is false, so it stays until it is dismissed or Japanese is switched on. It is hidden while the catalog cannot be asked *(design 0005, amendment 4, A2)*. Design 0005 has the setting (section 3) and the wording (Appendix E) *(amendment 1, A3)*. It is small, and it is the first thing to cut from the switch-over.

### 3. Shared screens and what a game supplies

**The rule.** A game never contributes a screen, a presenter or navigation. It supplies data, pure functions and a few leaf composables, and shared screens decide where they go.

**Modules** (maintainer decision: a group per game).

| Module | Contents | Depends on |
|---|---|---|
| `:games:api` | `GameDefinition`, capabilities, rules, boards, filter presentation, and the plain data that describes a deck or a card to shared UI: `Label`, `DeckSection`, `DeckItem`, `DeckTip`, `TextPart`, `ValidationIssue`. No Compose. | `:core`, `:backend:contract` |
| `:games:pokemon:impl` | Pokémon's definition: rules, formats, filter presentation, deck sections and counters, expansion grouping, related-card queries. No Compose. | `:games:api` |
| `:games:public-ui` | The Compose contract: `GameUi`, `GameScope`, `LocalGameUi`. Named as `:features:decks:public-ui` is. | `:games:api`, `:common:compose` |
| `:games:pokemon:ui` | Pokémon's `GameUi`: energy symbols and type colours, the attributes block, strings. | `:games:public-ui`, `:games:pokemon:impl` |
| `:games:test` | A fake second game, for tests of shared screens. | `:games:public-ui` |

- **No cycle.** `:common:compose` depends on `:games:api` for the data types its builder widgets draw, and on nothing above it. Where a widget needs a game's symbol it takes a slot, which the feature UI fills from `LocalGameUi`. `GenericSymbol`, the fallback, lives in `:common:compose`.
- **Feature `ui` modules** depend on `:games:api` and `:games:public-ui`, never on a game. Only the app modules depend on `:games:<game>:impl` and `:ui`.
- **`:games:api` depends on `:backend:contract`** because a related-cards row and a picker are queries (`CardQuery`, `Clause`). Design 0001 says it depends only on `:core`; that is an amendment.

**What the game's `impl` supplies, as data.** All of it is testable without Compose. A label is a key with arguments, which the game's `ui` module resolves *(amendment 3, A1)*.

| Supplied | Used by |
|---|---|
| Deck sections for a board: id, label, symbol token, items (single cards or groups such as an evolution line), an optional tip | The deck and booster pack builders, deck export |
| Deck counters | The builder header |
| Expansion groups | The expansion list |
| Related-card rows: a label and a query | Card detail |
| Pickers: an id, a label and the clauses it stands for ("basic Energy", "evolves from this card") | The card picker |
| Filter presentation: group, order, control hint and label key per search field | The filter sheet (section 4) |
| Validation issues, structured | The deck check |

**What the game's `ui` supplies.**

```kotlin
// :games:public-ui. Provisional until a second game's review gives a second data point.
interface GameUi {
  val game: Game
  val identity: GameIdentity                                   // name, glyph, accent, notice
  @Composable fun Symbol(token: String, modifier: Modifier)    // falls back to GenericSymbol
  fun knows(token: String): Boolean
  @Composable fun Attributes(card: Card, textMode: CardTextMode, modifier: Modifier)
  @Composable fun label(label: Label): String                  // every label except a tip's (amendment 3, A1)
  @Composable fun tip(label: Label): TipText                   // amendment 3, A2
  @Composable fun message(issue: ValidationIssue.GameSpecific): String
}
```

`TipText` is `data class TipText(val title: String, val lines: List<String>, val action: String?)`. `action` is null for a tip that opens no picker.

Each game contributes one `GameUi` into a map in `AppScope`. The root provides the map as a composition local, and a screen wraps its content in `GameScope(state.game)`. The interface is designed from one implementation; it is frozen at what Pokémon uses and marked provisional.

| Surface | Shared screen owns | The game supplies |
|---|---|---|
| Card tile | Image, count, collection bar, language badge, placeholder | Nothing |
| Card detail | Image, name, expansion, number, rarity, variants, prices (0004), collection, related rows. In direct mode a related row that is not stored offers "Load · 1 credit" *(amendment 4, A8)*, but not after a failure that cannot succeed *(amendment 7, A3)* | The `Attributes` block; related rows as data |
| Filter sheet | Everything | Presentation data, labels, symbols |
| Deck builder | List, counts, add and remove, board frames, the check sheet | Sections, counters, tips as data; labels |
| Expansion list | Card styles, search, favorites row | Groups as data |
| Empty states, loaders, card back | Layout and neutral art | Nothing |

**Labels** *(amendment 3, A1)*. A `Label` is a key and its arguments, in the order the key documents.

- **An argument is a value, not wording:** a name as text, or a number in decimal digits. It is never another key or part of a sentence. The game's `ui` module supplies every word around it, so a shared screen never builds game-specific wording.
- **Plurals.** A label that needs a plural parses its numeric argument in the game's `ui` module and uses a plural resource.
- **What is a `Label`:** the label of `DeckSection`, `DeckTip`, `DeckCounter`, `RelatedCards`, `Picker` and `ExpansionGroup`. These are computed from cards or expansions, so they can need a value.
- **What stays a plain key:** `DeckFormat.labelKey`, and `FilterPresentation.labelKey` and `group`. They are fixed in the build and never have a value. A screen resolves one with `label(Label(key))`.
- **"Evolves from" gets its name from the picker id.** `pickers(card)` builds the id `evolves-from:Charmander` from the card's canonical English name. `picker(id)` reads the name back, and both return the label `Label("picker_evolves_from", ["Charmander"])`. A restored card picker therefore shows the same chip without loading the card. The chip uses the English name for a Japanese card too, because that is the name its clause matches.
- **Published keys.** `PokemonLabels.all` stays the set of every key. Beside it, `PokemonLabels.arguments` maps a key to its number of arguments; a key that is not in it takes none. `PokemonLabels.tips` is the subset that resolves through `GameUi.tip`. The published-keys test checks that every label the definition produces has its key in `all` and the published number of arguments. #477's test resolves every key with that many sample arguments and checks that each one appears in the text.

**Tips** *(amendment 3, A2 and A3)*. `GameUi.tip(label)` returns a title, lines of advice, and the text of the button that opens `pickerId`. The section's symbol is the tip's icon. `DeckTip.pickerId` alone decides whether the button is drawn: with a null `pickerId` a screen ignores `action`. A test in #477 checks that every tip with a `pickerId` has an `action`.

A tip can also suggest what to add: `CardSuggestion(label: Label, count: Int, card: CardKey)`.

- **The game computes it** in `sections(board, cards)`, from the board and its cards alone, with no lookup. It is therefore worked out again whenever the deck's cards change, for example when another type becomes the leading one. It is null when there is nothing to suggest, which is always so for a game that makes no suggestions.
- **Pokémon's rule is today's.** Only the empty Energy section's tip has a suggestion.
  - The count is the space left on the board (60 less the cards in it), at most 14.
  - The type is the one most copies of the deck's Pokémon have, read from canonical `types`. A Pokémon with two types counts for both. In a tie, the type met first wins.
  - There is no suggestion without a Pokémon, without space, without a known type, or when the leading type has no basic Energy in the list below.
- **The text always shows** when there is a suggestion. Its label is `Label("suggestion_basic_energy", ["12", "Fire"])`, which the game's `ui` module words as "Add 12 Fire Energy" with a plural resource. It needs no card.
- **The tip's button then opens the basic Energy picker:** `pickerId` is `basic-energy` when there is a suggestion, and `energy` when there is none.
- **The card is an extra.** The builder asks the card repository for the stored card with the key `card`: from the catalog, then from the user database's snapshot. If it is stored, the tip also shows the card, and tapping the suggestion adds `count` copies. If not, the suggestion is text only. The builder asks again whenever the sections are worked out.
- **Nothing is ever fetched for it,** in any mode, because opening and editing a deck costs no request (design 0001, section 5.2; design 0005, Appendix E).
- **The keys are a fixed list** in `:games:pokemon:impl`: `pokemon:en:sve-1` to `sve-8` for Grass, Fire, Water, Lightning, Psychic, Fighting, Darkness and Metal. Today's app searches the same expansion and matches names, which would put game logic in a shared screen. The card is the English print whatever language the deck's cards are in. All eight exist in that order *(amendment 6, A5)*. If one goes away, only the card is missing, not the text.
- **The booster pack builder** shows no tips, as today, so it ignores the suggestion.

**Deck sections** *(amendment 3, A4 and A5)*.

- An evolution line joins only stages that follow each other in the deck. Charmander and Charizard without Charmeleon are two single cards.
- Pokémon's sections are Pokémon, Trainer, Energy and Other. Other holds the single cards whose supertype is none of the three, including cards this build cannot read. A card that belongs to an evolution line stays in the line.
- `sections` always returns Other, last, with no symbol and no tip. A section with no items and no tip is not drawn, so most decks never show it.
- `counters` includes Other only when the deck has at least one card with such a supertype. It counts by supertype, like the other counters, and has no symbol.

**Expansion groups** *(amendment 3, A5)*. The heading is a `Label`. A series is the key `expansion_series` with the catalog's series name as its argument, shown as given. Expansions with no series share one group with the key `expansion_other`, which reads "Other". A catalog series that is itself named "Other", ignoring letter case, is merged into that group, so there are never two such headings. The group is always last, whatever its dates; inside it the newest expansion is first, as in every group. Today every expansion has a series, in English for both languages, and each language has one named "Other" *(amendment 6, A5)*.

**The card picker.** Today the builder opens Browse with a `SuperType`. That type is deleted, so the picker is Phase 3 work. Browse takes a picker id, `BrowseScreen(game, deckId, packId, board, pickerId)`, and the presenter resolves the id to clauses through the game definition. A screen key holds only ids, so it stays saveable. The fixed clauses show as a locked chip above the user's own filters, worded by the picker's label *(amendment 3, A1)*.

**Validation.** `Rule.check` returns structured issues, not sentences:

- shared cases that shared UI words itself (`DeckSize`, `CopyLimit`, `Unchecked`), so no game re-implements "too many copies";
- `GameSpecific(code, args)` for the rest, worded by the game's `ui`;
- each with the cards it concerns.

**Deck tags.** The deck list's Standard/Expanded/Unlimited tags come from the computed check against the game's formats, replacing the three legality fields `TagSlice` reads today.

- *(Amendment 3, A7.)* The deck's contents are checked once per format, in the order of `GameDefinition.formats`: `validate(contents.copy(format = f.id))`. `Deck.format` plays no part. The deck gets one tag, for the first format that passes, as today. The results are cached in memory per format.
- While `hasLegalityData` is false there is no format tag, because the check cannot support one. The user's own tags still show. The format name in the builder's header follows the same rule.
- **A tag requires card legality only,** as today, not a deck that passes the whole check. A format passes when `validate(contents.copy(format = f.id))` gives no issue that `validate(contents.copy(format = null))` does not also give. What is left after that comparison comes from the legality rule, so only that rule may read the format. An unfinished deck, or one that breaks a copy limit, keeps its tag. A card that is not legal, or whose legality is unknown, removes it.
- **The deck list's legality sort uses the tag:** untagged decks first, then Unlimited, Expanded and Standard (the reverse of `GameDefinition.formats`), as today. Decks with the same tag keep the order they came in. This sort needs the tag of every deck, not only of those on screen; the check reads stored snapshots and its results are cached. While `hasLegalityData` is false every deck is untagged and nothing is checked for the sort. The sort stays, and changes nothing until #565 *(amendment 6, A6)*.
- Until #565, real Pokémon decks show no format tag. #484 tests tags and the sort with a game definition that has legality data and a legality rule.

**Boards** are Phase 4: a main list, a pinned slot and a headed section, drawn in one scroll ([Appendix D](#appendix-d-phase-4-boards-and-games-with-gaps)). Pokémon has one board and draws no board headers.

**Capabilities.** Design 0001's `GameCapabilities` stays as accepted, including price capability from the backend. Flags for beta status, a missing expansion list, expansion progress and deck text formats are added by the Phase 4 review of the first game that needs each. Nothing in Phase 3 reads them.

### 4. The filter sheet

The maintainer decided the generic filter sheet is built for the switch-over. Today's sheet is five hand-written Pokémon specs over hard-coded state, so this is a rewrite of `:ui:filter`.

![The filter sheet](assets/0006/08-filter-sheet.svg)

**Inputs.**

- **The search schema** (design 0002's `SearchSchema`, bundled per game): each field's id, kind, operators, whether it is numeric, its bounds if it is a range *(amendment 2, A1)*, and its options.
- **The game's `FilterPresentation`:** for each field id, a group, an order, a control hint and a label key.

**Controls and state.** Six controls cover every field kind: chips, a searchable list, a symbol grid, a range, a text field and an expansion picker. The selection is a map from field id to values, a range or text; one function turns it into design 0002's query clauses, and a second evaluates it against a card for filtering inside a deck. The table, the state types and the tests are in [Appendix F](#appendix-f-filter-sheet-detail).

**Rules.**

- **Changing language scope keeps every selection except the expansion,** which is cleared with a short notice ("Expansion filter cleared: expansions differ by language"). Japanese expansions have different ids. Expansion options are loaded per scope. Today's "visible expansion format" option goes the same way.
- **Option labels are the schema's English values** in the first release. Per-option string resources would be hundreds per game.
- **A field the schema has and the presentation lacks** is still shown, last, under "More", and a test fails so it gets a proper place.
- In desktop direct mode filters take English values for Japanese cards too *(amendment 6, A1)*. A single choice is exact. Several at once can find longer values as well, until a test shows an exact form (design 0002, "Direct mode differs"). There is no attack damage range there, also not inside an expansion ([Q4](0002-scrydex-access-and-proxy.md#amendment-7-q4)) *(amendment 6, A2)*.

**Sequencing.** It depends only on the contract (#426) and `:games:api` (#433), so it can be built and tested as an unused module ahead of #440 and swapped in there. Size and risk are in the scope document.

#### Applied filters

*(Amendment 5.)* Under the search bar, Browse and the card picker show what the user filters by, and let them remove it without opening the sheet.

![Applied filters under the search bar](assets/0006/11-applied-filters.svg)

**What gets a chip** *(A1)*. Every selection in `FilterUiState.applied` that gives a clause. These do not:

| Not a chip | Because |
|---|---|
| The search text | It is in the search field, which has its own clear button |
| The language | It has the scope switch |
| What the card picker fixes | It keeps its locked chip beside the switch (amendment 4, A20). It cannot be removed |
| Sort order, grid size | They are not filters. Browse has no sort order |

**Wording** *(A2)*. A chip reads "label: value". The label is the field's label in the sheet. There is one chip per selected value *(A3)*, and one for a range or a text.

| Selection | Pokémon fields | Chip |
|---|---|---|
| One value | Card type, Type, Subtype, Rarity, Weakness, Resistance | "Type: Fire", "Card type: Trainer", "Subtype: Stage 1", "Weakness: Water" |
| Several values of one field | The same, and Expansion | One chip each: "Type: Fire", "Type: Water" |
| Range with both ends | HP, Attack cost, Attack damage, Retreat cost | "HP: 60 to 120" |
| Range with no upper end | The same | "HP: 100 or more" |
| Range with no lower end | The same | "Retreat cost: 1 or less" |
| Range of one number | The same | "Attack cost: 2" |
| Text | Evolves from | "Evolves from: “char”" |
| Expansion | Expansion | "Expansion: Obsidian Flames", "Expansion: 黒炎の支配者" |

- **Values** are the schema's English values, as in the sheet.
- **Ranges** use the words that the sheet shows beside the slider. A range typed the wrong way round shows as typed, "HP: 200 to 100".
- **Text** is trimmed and in quotation marks, which show that it is what the user typed and may be part of a name.
- **An expansion** shows its printed name, tagged with its language (section 8). A Japanese one has its English name in the accessible name only: "Expansion: 黒炎の支配者, Ruler of the Black Flame". The name comes from the stored expansion list and is never fetched for a chip. Until that list is read the chip says "Expansion: …", and if it is not stored, the id, "Expansion: sv3".
- **Long text.** A chip is one line, at most as wide as the whole row. Then its end is cut with "…", so two long names can look alike on screen. Screen readers get all of it.
- **Yes or no.** The schema has no such kind. A game would declare a choice with the values Yes and No, and the label makes "Foil: Yes" readable.
- **Other games** need nothing new if their option values are readable words: the label comes from `FilterPresentation`. A game whose values are codes, such as Magic's `U` for blue, needs option labels first. A field the game does not present shows its id, as under "More".

Values of one field are alternatives. So removing one of several finds fewer cards, and removing the last finds more.

**The row** *(A4)*.

- **Place.** Its own row, under the language switch and the locked chip if they are there.
- **Order.** As in the sheet: by field, then in the order of the field's options, whatever was selected first. A value that the list does not have comes last in its field.
- **Overflow.** One row that scrolls sideways, at every width and text size. A chip cut off at the edge shows that there is more. On desktop the mouse wheel scrolls it while the pointer is over it.
- **Clear all** stays at the end of the row, outside the part that scrolls, from two chips up. With many chips it would otherwise be several screens away, just when it is most useful. On compact width above a font scale of about 1.3 it is an icon with the same name. It keeps the search text, the language and the locked chip.
- **No filters, no row,** and no space kept for it. The cards move down by its height when the first filter is applied. When the last is removed the space goes with the next results, so the cards move once.
- The filter button shows that a filter is on exactly when there is a chip.

**Removing** *(A5)*.

- **The pause.** The chip goes at once. The search runs when nothing was removed or typed for 500 ms, as typing waits now. **Any search that starts takes the latest text, filters and language, and ends the pause.** Clearing the search text and changing the language start one at once.
- **The sheet.** Opening it stops the pause, and nothing new is searched while it is open. Closing it in any way runs one search, or none if nothing changed.
- **During the pause,** also while typing, the previous results stay, with the texts that belong to them. Opening a card opens it in those results. They start no request, because it would pay for a search the user has left: scrolling loads no further page, and *Refresh* and *Retry* do nothing. A request already sent is not stopped by the pause.
- **The cost in direct mode.** A stored search shows at once and is free, however old it is. Any other costs 1 credit for its first page, and nothing says so first. Design 0005, section 4 allows it: the app sends a request on its own only for data it does not have. Design 0002 asks for the cost to be seen first only for a refresh.
- **Chips removed more than half a second apart are separate searches,** each up to 1 credit. Changing several filters in the sheet is always one.
- **Removing the last chip** with no search text shows all cards in the language, or all that the picker allows. That is a search like any other.
- **Putting a filter back** is free if its search was stored. If it was still loading when the chip was removed, it was not stored, and costs another credit.
- With no key, or at the daily limit, nothing is sent. The screen shows the stored result or the usual notice (design 0005, section 8).
- **One press removes one chip.** A held key removes one. After a removal the row ignores taps and clicks for the system's double-tap time, so a double tap does not remove the next chip.

**Undo** *(A6)*. *Clear all* in the row, not in the sheet, shows a snackbar, "Filters cleared", with *Undo*, for 10 seconds or longer if the system's accessibility settings ask for it. *Undo* puts the filters back at once. Within the pause that makes no request. Any other change of the filters or the language closes the snackbar. A single chip has no *Undo*.

**Accessibility** *(A7)*.

- **One button.** The whole chip removes the filter, and the "×" is only a picture. Its name is "Remove filter: Type: Fire", with the role of a button and no selected state. The row is a group named "Applied filters".
- **Touch target.** At least 48 by 48 dp, also for *Clear all*. The chip is drawn 32 dp high, more with large text.
- **Keyboard.** Focus goes from the search bar and the language switch to the chips, *Clear all*, and then the cards. Each chip is one stop, as in the sheet, and the row scrolls to it. Enter, Space, Delete and Backspace remove it. In the search field these keys only edit text.
- **Focus after a removal** by keyboard or screen reader, for both kinds of focus: the chip that takes its place, or else the one before it. When none is left, also after *Clear all*, the filter button, and not the search field, which would open the keyboard on a phone. Removing by touch or mouse moves no focus.
- **Announcements** are polite. A removed chip says "Filter removed", and the snackbar speaks for *Clear all*. When the results of that search are there, their number follows: "240 cards found", from the stored total, or "No cards found". Failures and notices announce themselves already.

**Alternatives.**

- *Wording:* the value alone, with a label only on fields that a game marks as unclear. It is shorter and matches figure 07, but every game would have to choose, and Pokémon's subtype "V" says little by itself.
- *Overflow:* chips that wrap. All of them show at once, but ten rarities would take several rows that do not scroll away.
- *Cost:* a price on the chip. Related rows on card detail are searches and do name theirs (amendment 4, A8), because the user opened a card and did not ask for a search. Here each chip leads to another search, so each would need its own check of what is stored.

**Out of scope:** the cards of one expansion, which have a filter sheet but no search bar; editing a filter by tapping its chip; game symbols on chips; saved filters; translated option values, and options that differ only in case, such as "EX" and "ex".

### 5. Theming, art and attribution

These are maintainer decisions and facts about the code. This document draws no legal conclusions.

- **Neutral identity.** One colour scheme (today's blue seed, or dynamic colour on Android) in every game.
- **One accent per game,** chosen by the project for contrast and not taken from a publisher's palette. It colours the glyph, the selected switcher row and the card-back placeholder. It never re-themes a screen.
- **A glyph, not a logo.** A project-drawn mark per game. Game names appear as plain text.
- **Removed before the first public release** (decided): the seven Pokémon character and prop illustrations, the two Poké Ball loaders, and the three bundled bitmaps of the real card back. They are replaced by a neutral loader, neutral empty-state art and one drawn card-back placeholder.
- **Kept** (decided): today's project-drawn energy symbols, which move to `:games:pokemon:ui`.
- **Each later game's symbols** are decided in that game's Phase 4 review. `GenericSymbol`, a disc with a short label, renders any token a game has no drawing for.
- **Beta games** (One Piece and Riftbound on Scrydex today) are listed like any other with a "Beta" label (decided).
- **Attribution** is a section of design 0005's About pane: each game's notice from `GameIdentity.notice`, and a credit to Scrydex by name as the source of card data and prices (decided). Design 0005 holds the draft wording, which the maintainer must approve before public release. The open-source licence list is a separate screen there. Both are required before the first public release, not at the switch-over.
- **Renames.** `PokemonCard`, `PokemonCardGrid` and `PokemonList` become `CardTile`, `CardGrid` and `CardList`.

### 6. Name and store listing

Decided: the app keeps the name DeckBox, with a game-neutral subtitle. The roadmap already records that it is a fresh app. The listing's description, screenshots and launcher icon are the maintainer's to review for Pokémon-only wording and imagery before a second game ships; this design changes nothing about them.

### 7. Navigation, layout and restoring state

- **Layout is unchanged in shape.** Compact width or height: bottom bar. Otherwise: rail, and the supporting pane for detail screens.

![Root at expanded width](assets/0006/06-root-expanded.svg)

- **Keys carry the game.** `DecksScreen(game)`, `BoosterPackScreen(game)`, `ExpansionsScreen(game)`, `BrowseScreen(game, ...)`, `FavoritesScreen(game)`. Card and expansion screens take `CardKey` and `ExpansionKey`. A deck screen takes the deck id; the deck knows its game.
- **This departs from Campfire,** whose root screens are objects and whose scope is ambient. Cards, expansions and decks carry a game through their keys regardless; the real decision is only the root keys, the pickers and the importer, about thirty construction sites. The benefit: presenters need no ambient state in tests, a restored stack is correct by construction, and `saveState`/`restoreState` can keep a stack per game because the root key differs per game.
- **One source of truth: the root key's game.** The tab row is built from it, not from the setting.
  - *First launch of a process.* A factory in the shared app module builds the first stack, replacing the three hand-written `listOf(DecksScreen())`. In Phase 3 it returns `DecksScreen(Game.Pokemon)`. In Phase 4 it reads the current game synchronously from settings, which design 0005's store allows.
  - *A restored stack wins.* If its root game differs from the stored current game, the setting is updated to match.
  - *The restored game is unavailable* (no longer in My games, in the build or in the backend's config): the root resets to Decks for the stored current game, or the first of My games, with a notice.
  - *Switching* writes the setting and resets the root together.

### 8. Accessibility

- **Moving a card between boards** never depends on long-press. Each card row has an overflow button with "Move to…"; long-press on touch and right-click on desktop open the same menu.
- **Japanese text is tagged as Japanese** (a locale on the text span) wherever a printed name or printed card text is shown, so screen readers pronounce it and the right glyphs are chosen. English names beside it are not tagged.
- **Descriptions.** The language badge reads "Japanese". The switcher button reads "Current game: Pokémon. Switch game". A Beta label reads "Beta" as part of its row. Every symbol has a text name; in the filter's symbol grid the name is the option's label.
- **The scope switch and the text switch** are single-choice groups: each segment has the selected state and a text label, and the group has a name ("Card language", "Card text").
- **The accent is never the only signal.** The selected switcher row also has a selection mark; a selected segment also has weight. The accent's contrast against its background is checked by a test for each game in light, dark and a set of dynamic-colour schemes, with a neutral fallback where it fails.
- **Unchecked cards** are marked with an outline and words, not colour.
- **Large text.** On compact width the switcher shows the glyph alone above a font scale of about 1.3, keeping its description. Two-segment switches grow to full width and then stack. Filter chips in the sheet wrap; the row of applied filters scrolls *(amendment 5, A4)*.
- **The filter sheet** is fully operable by keyboard on desktop; a range is also two number fields.
- **The chips of applied filters:** section 4, "Applied filters" *(amendment 5, A7)*.

### What the switch-over needs

[`switch-over-scope.md`](switch-over-scope.md) is the single list, shared with designs 0004 and 0005: each item with its owner, module, dependencies and size, what is not required, and what to cut if the maintainer decides to protect the target date. This document does not restate it.

**Before the first public release:** the art removals and replacements in section 5, and the attribution section. **With the second game (Phase 4):** My games, the switcher and first run, glyphs and accents, board frames, the capability flags, `:games:test`'s fake game in shared-screen tests.

### Amendments required to accepted designs

Made in the separate amendment PR (#471), accepted by the maintainer on 2026-12-29. None changes a database schema or a wire type.

| Design | Amendment |
|---|---|
| 0001 section 3, item 4 | A card with no English name is marked incomplete and is reported "could not be checked"; the duplicate rule does not fall back to the printed name. |
| 0002 "Query translation" (mapper) | The mapper sets the incomplete flag when the English name is missing. |
| 0001 section 9 | `Validation` carries structured issues (`DeckSize`, `CopyLimit`, `Unchecked`, `GameSpecific`). `FilterPresentation` carries a label key, group, order and control hint; icons resolve in the game's `ui`. `DeckBoard` has an id, a kind, limits and a picker id. `GameDefinition` gains the presentation data in section 3. |
| 0001 section 10, roadmap "Game modules" | `:games:pokemon` becomes `:games:pokemon:impl` and `:games:pokemon:ui`; `:games:public-ui` is added; `:games:api` depends on `:core` and `:backend:contract`. |

## Alternatives considered

**Mixed games with per-screen filters; per-section game tabs.** Section 1 and Appendix C.

**The current game as ambient state,** as Campfire does. Fewer constructor parameters. Not chosen, for the reasons in section 7.

**One module per game holding rules and UI.** The roadmap's original wording. Superseded by the maintainer's decision to group modules per game as features are grouped.

**Game modules contribute whole screens.** Complete freedom per game. Not chosen: pricing, collection, navigation and adaptive behaviour would be written once per game and drift.

**Everything as data, with no composables from a game.** Suits a game with thin data and fails Pokémon's attacks and Magic's card faces without growing into a layout language. Not chosen for the attributes block; chosen for everything else, which is why the `ui` module is small.

**Keep today's five filter specs, re-pointed at the new query,** and build the generic sheet in Phase 4. Smaller for the switch-over. The reviewer advised it; the maintainer chose the generic sheet now. It remains a fallback the maintainer can choose; it does not apply automatically (scope document).

**A full colour scheme per game.** Not chosen: it fights dynamic colour and multiplies every screenshot and test by the number of games.

**Per-board tabs in the deck builder.** Not chosen: a one-card leader board does not deserve a tab, and a sideboard is checked against the main deck.

## Open questions

**For the maintainer:** none. Rounds 6 to 8 answered this document's first questions and those in the scope document and design 0005. Rounds 14 and 15 answered amendment 3's.

**To verify with a live key** (#425). This design depends on items 1, 3, 4, 6 and 7 of design 0001's list, on design 0002's direct-mode checks for Japanese names, and on how complete Scrydex's translations are per field, which decides how often the fallback in section 2 shows. Amendment 3 adds:

- that `sve-1` to `sve-8` exist, that each is the basic Energy of the type listed in section 3, and that requesting cards by id in a batch returns them;
- the series names of the expansions, in English and Japanese: which have none, and whether one is named "Other", as in the public pokemon-tcg-data set.

*(Amendment 6, A8.)* Answered on 2027-01-02: all of these. One of 822 cards lacked a canonical value that it prints (evolves from); rules differed in length on 5 of 76 cards, and 131 of 208 flavour texts had none.

## Rollout

Nothing here starts before approval. Sizes, dependencies and order for the switch-over are in [`switch-over-scope.md`](switch-over-scope.md).

1. **Phase 3, ahead of #440, unused:** `:games:api` additions and `:games:pokemon:impl` data (with #433); `:games:public-ui` and `:games:pokemon:ui`; the rebuilt `:ui:filter`. Each is tested on its own.
2. **Phase 3, in #440:** the key changes and the root factory, the swap to the new filter sheet, the picker, language scope and text, Favorites, deck checks and tags, the export converters.
3. **Before the first public release:** art removals, the card-back placeholder, attribution.
4. **Phase 4, before the second game:** My games, the switcher, first run, glyphs and accents, board frames. Built and tested against Pokémon and the fake game.
5. **Each later game** adds its module group and goes through its own review. Needing a change to shared screens for a game means this design missed something, and the fix is a PR against this document.

**Backing out.** Step 1 is unused modules. Step 2 is part of #440 and is backed out with it. Step 4 sits behind "My games holds more than one game".

---

## Appendix A: Type sketches

Names and parameters are for implementation review.

```kotlin
// :games:api (no Compose)

// Amendment 3, A1. The arguments are values, in the order the key documents
data class Label(val key: String, val args: List<String> = emptyList())

data class DeckSection(
  val id: String,
  val label: Label,
  val symbol: String?,                       // token for the header icon
  val items: List<DeckItem>,
  val tip: DeckTip?,
  val exportName: String,                    // heading in deck text, not UI wording (amendment 3, A8)
) {
  val count: Int                             // copies in the section (amendment 3, E1)
}
sealed interface DeckItem {
  val cards: List<Stacked<Card>>             // in the order they are drawn (amendment 3, E1)
  data class Single(val card: Stacked<Card>) : DeckItem
  data class Group(val stages: List<List<Stacked<Card>>>) : DeckItem     // an evolution line (amendment 3, E1)
}
data class DeckTip(val label: Label, val pickerId: String?, val suggestion: CardSuggestion? = null)
data class CardSuggestion(                   // amendment 3, A3
  val label: Label,                          // "Add 12 Fire Energy"; always shown
  val count: Int,                            // at least 1
  val card: CardKey,                         // shown and added on tap only when it is already stored
)
data class DeckCounter(val label: Label, val symbol: String?, val count: Int)
data class ExpansionGroup(val label: Label, val expansions: List<Expansion>)     // amendment 3, A5
data class RelatedCards(val label: Label, val query: CardQuery)
data class Picker(val id: String, val label: Label, val clauses: List<Clause>)

sealed interface TextPart {                  // rules text split into text and symbol tokens
  data class Plain(val text: String) : TextPart
  data class Symbol(val token: String) : TextPart
}

sealed interface ValidationIssue {
  val cards: List<CardKey>
  data class DeckSize(val actual: Int, val min: Int?, val max: Int?, override val cards: List<CardKey> = emptyList()) : ValidationIssue
  data class CopyLimit(val name: String, val actual: Int, val limit: Int, override val cards: List<CardKey>) : ValidationIssue
  data class Unchecked(val reason: UncheckedReason, override val cards: List<CardKey>) : ValidationIssue   // NoEnglishName, Incomplete
  data class GameSpecific(val code: String, val args: List<String>, override val cards: List<CardKey>) : ValidationIssue
}

data class FilterPresentation(               // by field id; labelKey and group are plain keys (amendment 3, A1 and E3)
  val labelKey: String, val group: String, val order: Int, val control: ControlHint = ControlHint.Auto,
)
enum class ControlHint { Auto, Chips, List, Symbols, Range, Text, Expansion }

data class DeckBoard(                        // Phase 4 beyond Main
  val id: String,                            // stored in deck_cards.board
  val kind: Kind,                            // Main, Pinned, Section
  val min: Int?, val max: Int?,
  val pickerId: String? = null,
) { enum class Kind { Main, Pinned, Section } }

// added to GameDefinition
fun sections(board: DeckBoard, cards: List<Stacked<Card>>): List<DeckSection>
fun counters(contents: DeckContents): List<DeckCounter>
fun groupExpansions(expansions: List<Expansion>): List<ExpansionGroup>
fun related(card: Card): List<RelatedCards>
fun parseText(text: String): List<TextPart>
val pickers: List<Picker>
fun pickers(card: Card): List<Picker>        // amendment 3, E2
fun picker(id: String): Picker?
```

```kotlin
// :games:public-ui
@Immutable data class GameIdentity(
  val name: StringResource,
  val glyph: ImageVector,                    // project-drawn; not a publisher's logo
  val accent: Color,
  val notice: StringResource,                // shown in design 0005's About pane
)
```

`CardTextMode` is declared in `:core`, so a game's `ui` module can take it without depending on the settings feature.

```kotlin
// :ui:filter
data class SearchFilter(val selections: Map<String, FieldSelection> = emptyMap())
sealed interface FieldSelection {
  data class Values(val values: Set<String>) : FieldSelection
  data class Range(val min: Double?, val max: Double?) : FieldSelection
  data class Text(val text: String) : FieldSelection
}
fun SearchFilter.toClauses(schema: SearchSchema): List<Clause>
fun SearchFilter.matches(card: Card, schema: SearchSchema): Boolean
```

## Appendix B: Screens, state and composables

Screen keys live in feature `api` modules once Phase 1 moves them.

**New**

| Screen | Module | Phase |
|---|---|---|
| `FavoritesScreen(game)` | `:features:cards` | 3 |
| Switcher (a composable slot in `:ui:appbar`), `GamePickerScreen` overlay | `:ui:appbar`, `:features:mygames:ui` | 4 |
| `MyGamesScreen(firstRun)` | `:features:mygames:ui` | 4 |

`:features:mygames` has screens only. Its data is design 0005's `GameSettings`.

**Changed at the switch-over**

| Screen | Key | State and events |
|---|---|---|
| Decks | `DecksScreen(game)` | Deck tags from the computed check and the game's formats. |
| Deck builder | `DeckBuilderScreen(id)` | Sections from the game; `AddCards(board, pickerId)` replaces `AddCards(superType)`; the check gains an unchecked group. Value follows design 0004. `MoveCard` and several boards are Phase 4. |
| Deck picker, booster pack picker | add `game` | List only that game's decks or packs. |
| Booster packs, builder | `BoosterPackScreen(game)` | As decks, one board. |
| Expansions | `ExpansionsScreen(game)` | `languageScope: LanguageScope?`, `ChangeLanguage`. Groups from the game. |
| Expansion detail | `ExpansionDetailScreen(key: ExpansionKey)` | No Favorites handling. |
| Browse | `BrowseScreen(game, deckId, packId, board, pickerId)` | `languageScope`, `ChangeLanguage`, the locked picker chip, the applied filters *(amendment 5)*. |
| Filter | embedded | Section 4. |
| Card detail, pager | `CardDetailScreen(key: CardKey, deckId, packId)`, with the card's name and image. The source is in `CardDetailPagerScreen` *(amendment 4, A3)* | `textMode`, `canSwitchText`, `SwitchText`. "Evolves into" goes. Related rows from the game. |
| Collection editor | `CardCollectionEditorScreen(key: CardKey)` | Variants from the card (design 0004). |
| Deck text importer | add `game` | English lists, and DeckBox's own Japanese lines *(amendment 4, A1)*. |

**Shared composables in `:common:compose`**

| Today | Becomes | When |
|---|---|---|
| `PokemonCard`, `PokemonCardGrid`, `PokemonList` | `CardTile`, `CardGrid`, `CardList` | Switch-over |
| `CardUiModel` (`SectionHeader(superType)`, `EvolutionLine`, `Tip.Pokemon`…) | `SectionHeader(section)`, `Group`, `Single`, `Tip(DeckTip)`, with a symbol slot | Switch-over |
| `PokemonEvolution`, `icons/types/*`, `TiledTypeIcons`, `PokemonTypeColor` | Move to `:games:pokemon:ui` | Switch-over |
| (none) | `LanguageBadge`, `LanguageScopeSwitch`, `GenericSymbol` | Switch-over |
| `PokemonCardBack` and three bitmaps | `CardBackPlaceholder` | Before public release |
| Poké Ball loaders; empty views with character art | `LoadingIndicator`; the same views with neutral art | Before public release |

## Appendix C: The three models compared, and first run

| | (a) Current game scopes the app | (b) All games mixed, filter per screen | (c) Game tabs in each section |
|---|---|---|---|
| One-game user | Nothing extra on screen | Nothing extra if filters hide at one game | Nothing extra if the strip hides at one game |
| Several games | One switch changes everything; two taps | Decks of all games in one list; each screen keeps its own game | One tap, always visible |
| Decks belong to one game | Natural | "New deck" must ask for a game every time | Natural |
| Search and Expansions | One game per request, as the API works | One request per game; sort order across games is undefined | One game per request |
| State to keep consistent | One value | One per screen | One per section, unless synced, in which case it is (a) drawn as a strip |
| Cost on screen | One button | A filter row on four screens | A tab row on four screens; six games do not fit a phone |

**First run.** While only Pokémon ships there is no first-run screen. Once a second game ships, a new install asks "Which games do you play?", with at least one required; the first one picked becomes the current game. A user updating from the Pokémon-only release keeps Pokémon and sees a one-time card on Decks. Removing a game hides it; its decks and collection stay in the user database.

![First run](assets/0006/01-first-run.svg)

## Appendix D: Phase 4: boards, and games with gaps

**Boards** (Phase 4). A game's boards have one of three kinds, drawn in one scroll: the main list; a pinned slot above it (a leader or commander), which opens the picker; and a headed section below (a sideboard). A card moves between boards from its menu (section 8). Pokémon has one board and draws no board headers.

![Deck list with boards](assets/0006/05-deck-boards.svg)

**Games with gaps.**

The rule: hide what cannot work. Annotate what works in part. Never show a control that leads to an empty or wrong result. Root tabs never appear or disappear per game.

Illustrative, from the research note; each game's review decides, and nothing here was checked against live data. The flag named is added by that review.

| Gap | What the UI does | Flag |
|---|---|---|
| Magic has no legality data (decided in the roadmap) | The check covers construction rules and says "Construction rules only". Format tags and the legality filter are hidden. | Legality data |
| Pokémon's legality data has errors *(amendment 6, A6)* | Until #565, `hasLegalityData` is false and the check sheet shows the "Construction rules only" note. Then the rule uses the data, with basic Energy always legal and a note that bans may be missing ([Q2](0001-multi-game-card-model.md#amendment-7-q2)). | Legality data |
| Riftbound's documented card is thin | Card detail shows the image, header and rules text. Sections with no data are absent. | None |
| One Piece and Riftbound are in beta on Scrydex, whose terms allow withdrawal | A "Beta" label wherever games are listed. If the backend's config stops listing a game, its tabs say the catalog is unavailable and its decks still open from snapshots. Desktop direct mode has no config and learns of a withdrawal only from failed requests. | Maturity, `/v1/config` |
| Gundam has no documented expansions endpoint | It exists, with 28 expansions, so nothing is needed *(amendment 6, A7)*. | None |
| One Piece reprint sets | The expansion's list has the reprints, but its `total` counts only new cards: 1 of 111 for `PRB01` *(amendment 6, A7)*. Progress per expansion is hidden until its review settles how to count it. | Expansion progress |
| Only Pokémon has a second language | No language switch for other games. | `languages` (exists) |
| A game has no deck text format | Import and export entries are hidden. | Deck text formats |
| An expansion has no logo or symbol | The expansion card falls back to its code as text. | None |

How each game might use the extension points (symbols, sections, boards, grouping) is left to its review; the first draft's speculative table is removed.

## Appendix E: Responses to the review

**Should consider**

| Item | Response |
|---|---|
| Game in keys departs from Campfire | Said, and argued on the root keys alone (section 7). |
| Language scope is ambient while game is not | Said, with the reason, and that the setting is shared by three screens (section 2). |
| Switching resets state | Changed: `saveState` and `restoreState` keep a stack per game. |
| Where the switcher sits | Changed: a shared `:ui:appbar` slot, as Campfire does; the compact Browse arrangement is stated. Its wireframe is left for the Phase 4 implementation review. |
| `GameUi` designed from one implementation | Changed: frozen at what Pokémon uses, marked provisional; shared validation cases are typed; option labels are English values; labels are keys, so no resource class crosses modules. |
| Members with no Compose | Changed: they are data on the game's `impl`; the `ui` module is symbols, the attributes block and strings. |
| Static `hasLegalityData`, `maturity` | Changed: removed from Phase 3; Pokémon's legality is a runtime fact; direct mode's lack of config is noted. *(Amendment 3, A6: `hasLegalityData` stayed in design 0001 and is used.)* |
| Badge rule is noisy | Changed: mixed lists only. |
| Deep links | Dropped. |
| Collection | Clarified: no collection screen; counts are queries. |
| "As in Campfire" for attribution | Changed: card notices are a section of design 0005's About pane; licences are a separate screen. |
| Intellectual property wording | Changed: decisions and facts only. Accent colours are the project's own. Today's energy symbols are named in the decisions. |
| Glossary | Changed: "Booster packs" in every wireframe. |

**Conflicts with accepted designs**

| Conflict | Response |
|---|---|
| Two modules per game | Decided by the maintainer; amendment listed. |
| `Clause` in `:games:api` | `:games:api` depends on `:backend:contract`; amendment listed. |
| Labels and icons out of `filterPresentation` | A label key stays in it; icons resolve in the game's `ui`; amendment listed. |
| `GameCapabilities` changes | Withdrawn for Phase 3. |
| `Validation` changes shape | Amendment listed. |
| No amending PR scheduled | One is opened with this revision. |
| Missing `nameEn` outside the incomplete flag | Amendment listed. |
| New listing or an update | Removed; the roadmap already says fresh app. |

**Wireframe states the review found missing:** a mixed-language deck with badges and the unchecked group (figure 09), a card with printed text only and Expansions with the language switch (figure 10), the filter sheet (figure 08). The card picker's locked chip and "catalog unavailable" are described in text and not drawn. All figures still use a white background.

## Appendix F: Filter sheet detail

**Controls,** chosen from the field's kind and the hint:

| Control | For | Notes |
|---|---|---|
| Chips | A choice with few options | Single or multiple, from the operators the field allows |
| Searchable list | A choice with many options (rarity, subtype) | Opens from a row that shows the count selected |
| Symbol grid | A choice the presentation marks as symbols (type) | Symbols from the game's `ui`, each with a text name |
| Range | A numeric field (HP) | A slider with two number fields; bounds from the schema's `min` and `max` *(amendment 2, A1)* |
| Text | A text field (artist) | Contains-match: design 0002's `Contains` clause *(amendment 2, A2)* |
| Expansion picker | The expansion field | A searchable list of the current scope's expansions |

**Range bounds** *(amendment 2, A1)*. The bounds set the ends of the slider. They do not limit the query, and a number field accepts a value outside them. If the schema leaves either one out, the control shows the two number fields without a slider. A handle at the end of the track leaves that side of the range open (a null in the selection), and with both open there is no clause *(P1)*. Otherwise "up to 300 damage" at the end of the track would hide an attack that does more.

**Text** *(amendment 2, A2)*. The text is trimmed. If nothing is left, the field has no selection and produces no clause, so the sheet never sends the blank value that design 0002 rejects. Matching ignores letter case. The locked "evolves from this card" clauses of a picker use `Equals`, not `Contains`.

**State.** `SearchFilter` is a map from field id to a selection (values, a range or text). One function turns it into design 0002's query clauses using the schema; a second evaluates the same selection against a card, for filtering inside a deck, with the backend's semantics (design 0002, "Search") *(amendment 2, A2)*. `FilterUiState` carries the built field list, not per-concept members.

**Strings of the applied filters** *(amendment 5)*. The last two are in `:ui:browse`, the others in `:ui:filter`.

| Key | English | For translators |
|---|---|---|
| `applied_filter` | `%1$s: %2$s` | A filter on a small button. 1 is the name of the field, such as "Type". 2 is the value, such as "Fire", "100 or more" or an expansion's name |
| `applied_filter_text` | `“%1$s”` | Text that the user typed, as 2 in `applied_filter`. Use the quotation marks of the language |
| `applied_filter_remove` | `Remove filter: %1$s` | Read out for that button. 1 is its whole text, such as "Type: Fire" |
| `applied_filters` | `Applied filters` | Read out for the row of these buttons |
| `applied_filter_removed` | `Filter removed` | Read out after one of them was used |
| `applied_filters_cleared` | `Filters cleared` | Shown for a few seconds after *Clear all* |
| `applied_filters_undo` | `Undo` | Button beside it, which puts the filters back |
| `browse_results` (plural) | `%1$d card found` / `%1$d cards found` | Read out when a search has finished. 1 is the number of cards |
| `browse_results_none` | `No cards found` | Read out instead when there are none |

Reused as they are: `sheet_range_between` ("%1$s to %2$s"), `sheet_range_at_least` ("%1$s or more"), `sheet_range_at_most` ("%1$s or less") and `sheet_clear_all` ("Clear all"). The names of fields are the game's own labels.

**Tests.** Every schema field has presentation and a label. Every control kind renders and round-trips its selection. The clause builder is tested against the same fixtures as design 0002's query translation, so the sheet cannot produce a query the backend rejects.
