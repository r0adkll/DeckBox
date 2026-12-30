# Design 0007: Export file format

## Status

**Proposed (2026-12-30), awaiting maintainer approval.** Tracking issue: #502 (parent #388). PR: to be filled in when opened.

Design 0005 requires an export and a delete action before the first public release and leaves the export format to a follow-up. This is that follow-up. It is a document of its own because the format is a contract that outlives the settings pane.

## Context

- **What is decided.** Export writes a one-way file, delete removes everything the user has stored, both ship before the first public release, and import is left to design 0003 (design 0005, Appendix H; `docs/roadmap.md`).
- **Where the data is.** Decks, booster packs, collection entries and favorites are in the user database, with a snapshot of every card they use (design 0001, sections 5.2 and 5.3, Appendix B). Per-user settings are in the preferences store under a key that starts with the session id (design 0005, section 2). Prices are only in the catalog database.
- **What does not exist yet.** The user database, the settings modules and the Data and storage pane. Nothing here has been prototyped. Platform behaviour marked *(unverified)* is checked during implementation.
- **What is unknown.** Scrydex has not answered the questions about its terms (#424). Section 4 says what that touches.

## Goals and non-goals

**Goals**

1. A user can take away everything they made in DeckBox, in a file they can open and read without DeckBox.
2. The file has everything a later import needs, except data the catalog can supply again.
3. A file written by the first release can still be read by every later release.
4. No secret, and nothing that belongs to the device, can get into the file.

**Non-goals**

- Import and sync (design 0003). Section 9 only checks that the file does not get in their way.
- Deck text and image export (design 0006).
- A backup. The app cannot read the file back yet, and the pane says so.

## Proposal

### 1. The file

- **One JSON document,** UTF-8 without a byte order mark. Text is written as it is, so `リザードンex` is readable in the file. It is indented for people; whitespace is not part of the format.
- **Name:** `deckbox-export-2026-12-30.json`, with the device's local date in ASCII digits. It has no user name, device name or id. If the name is taken, the save dialog renames the file or asks.
- **MIME type:** `application/json`.
- **Not encrypted.** It holds no secrets, but it does hold whatever the user typed into deck names, descriptions and tags.

**Size.** An indented collection entry takes about 420 bytes. 10,000 entries make about 4 MB, and 100,000 about 42 MB. There is no limit, and the file is never split.

A complete example is [`assets/0007/deckbox-export-2026-12-30.json`](assets/0007/deckbox-export-2026-12-30.json). Its shape:

```json
{
  "format": "deckbox-export",
  "formatVersion": 1,
  "exportedAt": "2026-12-30T18:42:07.031Z",
  "appVersion": "1.0.0",
  "decks": [],
  "boosterPacks": [],
  "collection": [
    {
      "card": {
        "key": "pokemon:ja:sv3_ja-66",
        "name": "リザードンex",
        "nameEn": "Charizard ex",
        "number": "66",
        "expansionName": "黒炎の支配者"
      },
      "variant": "holofoil",
      "condition": "NM",
      "gradeCompany": null,
      "grade": null,
      "count": 1,
      "createdAt": "2026-12-12T16:45:09.600Z",
      "updatedAt": "2026-12-12T16:45:09.600Z"
    }
  ],
  "favorites": [],
  "settings": {},
  "unreadable": []
}
```

(The excerpt leaves `settings` empty for length. A real file never does.)

### 2. Fields

These types are the format. They are written for the file and are separate from the domain types, for the same reason the wire types are (design 0002): renaming a domain property must not change a file users already hold.

```kotlin
@Serializable data class ExportFile(
  val format: String,                 // always "deckbox-export"
  val formatVersion: Int,             // 1
  val exportedAt: Instant,
  val appVersion: String,             // for support; readers never branch on it
  val decks: List<ExportDeck>,
  val boosterPacks: List<ExportBoosterPack>,
  val collection: List<ExportCollectionEntry>,
  val favorites: List<ExportFavorite>,
  val settings: ExportSettings,
  val unreadable: List<ExportUnreadable>,   // section 7; empty when the file is complete
)
@Serializable data class ExportCard(
  val key: String,                    // CardKey: "game:language:id"
  val name: String?,                  // as printed
  val nameEn: String?,
  val number: String?,
  val expansionName: String?,
)
@Serializable data class ExportDeck(
  val id: String, val game: String, val name: String?, val description: String?,
  val tags: List<String>, val format: String?,
  val createdAt: Instant, val updatedAt: Instant,
  val cards: List<ExportDeckCard>,
)
@Serializable data class ExportDeckCard(val board: String, val count: Int, val card: ExportCard)
@Serializable data class ExportBoosterPack(
  val id: String, val game: String, val name: String?,
  val createdAt: Instant, val updatedAt: Instant,
  val cards: List<ExportPackCard>,
)
@Serializable data class ExportPackCard(val count: Int, val card: ExportCard)
@Serializable data class ExportCollectionEntry(
  val card: ExportCard, val variant: String,
  val condition: String?, val gradeCompany: String?, val grade: String?,
  val count: Int, val createdAt: Instant, val updatedAt: Instant,
)
@Serializable data class ExportFavorite(val card: ExportCard, val createdAt: Instant, val updatedAt: Instant)
@Serializable data class ExportUnreadable(val section: String, val id: String?, val field: String)
```

- **Every field is always written,** with `null` or `[]` where there is no value. A user with no data gets a valid file with empty lists.
- **Times** are ISO 8601 in UTC, ending in `Z`, with an optional fraction of a second.
- **Values are the stored ones.** `game` is the Scrydex slug. `board`, `format`, `variant`, `condition`, `gradeCompany` and `grade` are open strings, copied from the columns of the same name. A variant that Scrydex no longer lists is exported like any other.
- **Counts** are 1 or more. A row with a lower count holds no copies, so it is not data: it is not written and not reported.
- **Order.** Decks and packs are ordered by `createdAt`, then `id`. Entries are ordered by `createdAt`, card key, variant, condition, company, grade; favorites by `createdAt`, card key; the cards in a deck or pack by board, the time they were added, card key; tags by text. Text compares by code point, and null comes first. The order carries no meaning; it is fixed so that the same data gives the same file.
- **Ids.** A deck and a booster pack have their UUID, because two decks can share a name. The other rows are identified by what they hold, which the database already keeps unique: card, variant, condition, company and grade for an entry; card and board within a deck. Their row ids are not exported, nor are the row times of the cards in a deck or pack, which exist for sync and which no screen shows.
- **Boards are exported, deck sections are not.** A board is stored. A section (Pokémon, Trainer, Energy) is worked out by the game from the cards (design 0006). Legality, validation results, collection progress and totals are left out for the same reason.

**Settings.** Every per-user setting in design 0005, Appendix A, at its effective value: what the settings interface returns, which is the default if nothing is stored or the stored value cannot be read. The file can then be read without knowing the defaults.

```kotlin
@Serializable data class ExportSettings(
  val games: List<ExportGameSettings>,          // one for each game that has a GameDefinition in this build
  val cardTextMode: String,                     // english | printed
  val japaneseTipDone: Boolean,
  val browseCardGridStyle: String,              // large | small | compact
  val expansionCardGridStyle: String,           // the same
  val expansionCardStyle: String,               // the same
  val deckCardConfig: List<String>,             // see below
  val deckSortOrder: String,                    // updated-at | created-at | alphabetically | legality
  val boosterPackSortOrder: String,             // the same
  val imageExportConfig: ExportImageLayout,
)
@Serializable data class ExportGameSettings(val game: String, val enabledLanguages: List<String>, val searchLanguage: String)
@Serializable data class ExportImageLayout(
  val maxColumns: Int, val widthPx: Int, val horizontalSpacing: Int, val verticalSpacing: Int,
)
```

- `deckCardConfig` lists the deck card's parts in order: `header-export`, `header-thumbnail`, `images-fanned`, `images-grid`, `tags`, `description`, `actions-full`, `actions-compact`. The app stores this setting under Kotlin class names, which must not become part of a contract, so the exporter maps them.
- Today's getters for `deckCardConfig` and `imageExportConfig` throw on a stored value that does not decode. When they move to `DisplaySettings` they fall back to the default, as the other settings do.
- My games and the current game are added when they exist (Phase 4). That is an addition under section 3.
- Theme and dynamic colour are app-wide settings that belong to the device (design 0005, section 2) and are left out.

### 3. Versions and compatibility

`formatVersion` is one integer. It changes only when an existing reader would get something wrong.

| Change | Version |
|---|---|
| A new field or top-level section, with a stated default for files that lack it | Stays |
| A new value of an open string: a game, language, board, variant, condition, company, format or setting value | Stays |
| A new field that changes what another field means, or that is needed to tell two rows apart (for example, signed copies in the collection) | Goes up |
| A field removed, renamed, or given another type or meaning | Goes up |
| A change to the card key's `game:language:id` form | Goes up |

**What a reader does,** whoever writes it:

1. Checks `format` and `formatVersion` first. It refuses a version it does not know, and says the file comes from a newer DeckBox.
2. Ignores fields it does not know. It reports a top-level section it does not know, because that may be user data.
3. Can rely on every field in section 2 being present in a version 1 file. Only a field added later can be missing, and then its stated default applies. A row that lacks a field in section 2 has been edited by hand; it is skipped and reported.
4. Handles a value it does not know by what the value is:

| Unknown value | Reader |
|---|---|
| Game | Skips the row and reports it. Nothing in the build can show it |
| Variant, condition, grading company, grade, format, board | Keeps it as it is. Design 0001, section 5.3 keeps counts whatever Scrydex renames |
| Setting value | Keeps its own setting |

**What DeckBox does.** It writes only the newest version, and once it can import it reads every version it has ever written. This document keeps the definition of each version. An example file of each version is kept as a test fixture and never edited after that version is released.

### 4. Cards

Every row carries the card's key and four readable values. The **key identifies the card.** The rest is for people, and for finding the card by hand if its id ever stops working.

- **The values come from plain columns** of `user_cards` (`name`, `name_en`, `number`, `expansion_name`), never from the snapshot JSON. A card whose snapshot this build cannot decode therefore exports as completely as any other.
- **The card is repeated in each row** that uses it. That costs some size, and makes every row readable alone, with no reference that can dangle.
- **`game`, `card_key` and `tags` are read as text,** with export queries in `:data:db:user` that select, for example, `CAST(game AS TEXT)`. The columns' adapters refuse a game this build does not know. Rows left by a newer version of the app are therefore exported.
- **If a row has no `user_cards` match,** it is exported with its key and four nulls. Foreign keys should prevent this.

**Snapshots are not exported.** They are Scrydex's card text, not the user's data. They are stored in the shape of Kotlin classes, which would become part of the contract. They are several times larger than everything else in the file. The catalog supplies them again from the key. Image addresses are left out too. The cost: if Scrydex withdraws a card, the file still names it but cannot show it.

**No prices are exported.**

- They are not the user's data, and DeckBox records no price paid.
- They are in the catalog database, which can be cleared at any time, so two exports of one collection would differ by what happened to be downloaded. Fetching them for the export would spend a desktop user's credits, and nothing stored is refreshed without being asked (design 0005, section 4).
- A file of prices is a copy of Scrydex's data that leaves the app. Its terms forbid redistribution without authorization (design 0002, "Scrydex's terms"), and #424 has no answer yet. Leaving prices out means the export does not depend on that answer. A price could be added later as an optional field.

**What still touches Scrydex's terms.** The key, names, number and expansion name are Scrydex's data about cards the user chose. This is far less than a snapshot, and a list of cards without names is of little use to a person. The nine questions in design 0002 do not ask about it (question 5 covers data cached on devices), so a question is proposed below. If the answer is no, the four values are written as `null`; readers already accept that, so the version does not change.

### 5. Deleted rows

**Soft-deleted rows are not exported.** The user deleted them and should not find them in the file. They are also removed for good at the next app start (design 0001, section 5.5), so whether a file held one would depend on timing. A later sync needs them; an export does not.

A card row is written only if neither it nor its deck or pack is deleted. No field in the file mentions deletion.

### 6. What is never exported

| Never exported | Where it is |
|---|---|
| Scrydex team id and key | The operating system's credential store |
| Key hint, time and result of the last check | App-wide preferences |
| Daily credit limit, today's count | App-wide preferences |
| Session id | App-wide preferences, **the user database's file name and the prefix of every per-user preference key** |
| Theme, dynamic colour | App-wide preferences |
| App Check tokens | Firebase's own storage and memory |
| Backend address | Build configuration |
| `delete_pending` (section 8) | App-wide preferences |
| Row ids other than a deck's or pack's, `deleted_at`, `refreshed_at`, `snapshot_version`, image addresses | User database |
| Card snapshots, prices, search results, stored searches | Both databases |
| Device model, system version, file paths | Nowhere; not collected for the export |

**How this is kept true.** The exporter fills the types in section 2 from named queries and settings interfaces. It never copies a table or walks the preferences store. Two tests guard it: one fills every store with recognisable secrets and asserts that none is in the file; the other lists the per-user settings and the user database's columns, and fails when a new one is neither exported nor named as left out.

### 7. Saving, and what can go wrong

**The user chooses where the file goes,** with the system's save dialog on every platform. It reaches local folders and the user's cloud storage, and needs no permission.

| Platform | Dialog | Then |
|---|---|---|
| Android | `ACTION_CREATE_DOCUMENT` | The app copies the finished file to the chosen document, opened in mode `wt` so that a longer file already there is cut off |
| iOS | `UIDocumentPickerViewController(forExporting:asCopy:)`, as a copy | The system copies the finished file |
| Desktop | `java.awt.FileDialog` in save mode | The app writes `<name>.part` beside the target, then renames it over the target, so a file being replaced survives a failure |

**Order of work**

1. Read all rows in one database transaction, so that decks and cards agree, then the settings. Close the transaction before writing.
2. Write the file to an `exports` folder in the app's cache directory, streaming it so that a large collection is not held as one string.
3. Only when that file is complete, open the save dialog and copy it.
4. Delete the cache copy when the dialog finishes. Copies left by a crash are deleted at an app start once they are a day old. The cache directory is not part of device backups.

**Android may end the app while the dialog is open.** The path of the finished file is therefore kept in saved state, and the copy goes ahead when the result arrives. If the finished file is gone by then, that counts as a failed write. The day's wait in step 4 keeps the clean-up from deleting a file that is still needed.

**The export is whole or it is not there,** with one named exception. If reading or writing fails, the user gets no file. The exception is a deck's `tags`, the only exported column stored as JSON. If one does not decode, refusing would lock a user out of all their data because of one bad value. It is written as `[]` and listed in `unreadable`:

```json
{ "section": "decks", "id": "5b0c1f5e-3c0e-4a57-9f0b-8d1f4c2a7e61", "field": "tags" }
```

`section` is a top-level field name, and `id` is the row's id, or null if it has none. No row is left out for being unreadable: every other column is plain text or a number.

**What the user sees,** in the Data and storage pane:

| State | Text |
|---|---|
| Row | **Export my data.** Saves a readable file with your decks, booster packs, collection, favorites and settings. DeckBox cannot import this file yet. |
| Working | Preparing your export... (the row is disabled; leaving the pane cancels, rotating does not) |
| Saved | Your data was exported. |
| Saved, `unreadable` not empty | Your data was exported, except for {n} values that could not be read. The file lists them. |
| Dialog cancelled | Nothing |
| Reading failed | Your data could not be read, so no file was saved. *Try again* |
| No space, or writing failed | The file could not be saved. Check that there is enough space, or choose another place. *Try again* |
| Writing failed and the partial file is still there (Android) | The file could not be saved. An incomplete file may be left where you chose to save it. Delete it and try again. |

- **A failed copy on Android** leaves a document behind. The app deletes it if it was empty when the user chose it, that is, new. It never deletes a file that already had content, because that may be an earlier export; its old content may be lost. Some storage providers also refuse the delete. The last row covers all three.
- **iOS** reports that a place was picked or the dialog was cancelled, and not whether the system's own copy failed *(unverified)*. There "Saved" means handed over to the system, and the write errors cover only the cache file.
- **A `.part` file** can stay in the user's folder if desktop DeckBox is killed while copying. It is not cleaned up, because the app does not record where the user saves.
- **A cut-off file is not valid JSON,** so no reader can take it for a complete one.

### 8. Delete my data

Design 0005 says delete "removes everything the user has stored" in two steps with Cancel as the default. An implementation issue needs to know what that covers. `UserDataEraser` calls the module that owns each kind of data, in this order:

| # | Removed | Through |
|---|---|---|
| 1 | All rows in the user database, soft-deleted ones and card snapshots included | One transaction in `:data:db:user`, children first, with `secure_delete` on so that the old content is overwritten. A `VACUUM` afterwards shrinks the file; if that fails, it is ignored |
| 2 | Every per-user setting, and theme, dynamic colour and the daily credit limit | A `reset()` on each settings interface and on `DirectModeUsage`. It removes the stored keys, and observers receive the defaults. (Setting the limit to null would mean "no limit".) |
| 3 | Files in the cache folders `exports` and `deck_exports` (shared deck images) | The export and sharing modules |
| 4 | The catalog database, which holds past searches, and the image cache | Design 0005's two clear actions |
| 5 | On desktop, the Scrydex key, its hint and its last check, also when it is only held for this run | `ScrydexCredentialStore.remove()` |

**Kept:** the session id, which only names local storage; today's credit count, so that deleting does not reset the daily limit's counter; and Firebase's App Check token, which identifies the app and not the user.

**The database is emptied, not deleted.** Its file is open in `UserScope`, and deleting it would mean tearing that scope down and building it again while the app runs. Emptying it is one transaction, and every screen updates through the queries it already observes.

**In progress and afterwards.** The app first resets navigation to its start screen and drops saved back stacks, so no editor can write. A dialog that cannot be dismissed covers the app until the work is done.

**If it is interrupted.** An app-wide `delete_pending` flag is set before step 1 and cleared when the run ends, whether or not a step failed. If it is set at app start, the app was killed part way. The dialog is then shown at once and all five steps run again before the user can add anything. Every step can be repeated. Step 5 still runs after the first frame, as design 0005 requires.

**If a step fails.** If step 1 fails, nothing else runs and nothing has been removed. If a later step fails, the others still run, and the user is told what is left. Nothing is retried in the background, because by then the user may have added new data or a new key.

| State | Text |
|---|---|
| Row | **Delete my data.** Removes your decks, booster packs, collection, favorites and settings from this device. |
| Step 1 | **Delete your data?** This removes your decks, booster packs, collection, favorites and settings, and all downloaded card data. It does not reach files you exported, images you saved, or backups made by your device. *Export first* · *Cancel* · *Continue* |
| Step 1, added on desktop | Your saved Scrydex key is removed too. Downloading card data again uses your Scrydex credits. |
| Step 2 | **This cannot be undone.** *Cancel* · *Delete everything* |
| Working | Deleting your data... |
| Done | Your data was deleted. |
| Step 1 of the work failed | Your data could not be deleted. Nothing was removed. *Try again* |
| A later step failed | Your decks, booster packs, collection and favorites were deleted, but this could not be removed: {settings, temporary files, downloaded card data, Scrydex key}. *Try again* |

*Export first* closes the dialog and starts the export; the user opens Delete again afterwards. Cancel has the focus in both steps.

### 9. Check against a later import

Design 0003 is not written. These assumptions are about it, not decisions for it.

| Assumption | What the file gives it |
|---|---|
| Import may run in another install, under another session or account | Nothing in the file refers to a session or a device |
| It must create a card snapshot before any row that uses the card (design 0001, section 5.2) | The key, which the batch calls accept, 100 cards at a time. It needs the network, and on desktop it costs credits |
| Some keys will no longer resolve | The names, number and expansion let it tell the user which cards |
| It has to recognise a deck it already has | The deck and pack `id`, and `updatedAt` to compare. What to do then is its choice |
| Entries and favorites merge on the database's own unique keys | All parts of those keys are present |
| It may offer to leave out settings | Settings are one separate section |
| It may meet a game its build does not have | The game is on every deck and pack, and in every card key |
| Files can be edited by hand | It has to validate: counts, the grade and condition rule, repeated rows |

Nothing found would need a new format version.

### 10. Where the code goes

A new feature group, `:features:userdata:{api,impl,test}`. `api` has `UserDataExporter` and `UserDataEraser`, bound in `UserScope`. `impl` has the file types, the mapping from the user database and settings, and the save dialog per platform. It coordinates and owns no storage: the export queries and the emptying of the user database belong to `:data:db:user`, and the rest to the owners in section 8. The pane stays in `:features:settings:ui` and calls `api`. Design 0005 has the settings feature call the owning modules directly; one coordinator is added here because both actions span several of them.

### Amendments required to accepted documents

Made when this document is accepted.

| Document | Change |
|---|---|
| 0001, section 5, the table's "Wipe" row | The user database is wiped never, "except when the user asks to delete their data (0007, section 8)" |
| 0005, section 2 and Appendix B | `reset()` on the settings interfaces and on `DirectModeUsage` |
| 0005, Appendix H | "Export my data, delete my data" points here for the format, the save dialog, the wording and what delete removes. The coordinator module is named |
| `CONTEXT.md`, "User database" | "It is never deleted" gains the same exception |

## Alternatives considered

**A. CSV files in a ZIP.** Opens in a spreadsheet. Not chosen: decks with cards need several linked files, CSV has no types or nulls, and spreadsheets turn values such as card number `4/102` into dates. A CSV of the collection could be a separate feature.

**B. A copy of the user database.** No mapping to write. Not chosen: it would expose snapshots and deleted rows, make the schema a public contract, and be unreadable to most users.

**C. Compressed JSON.** Perhaps a tenth of the size. Not chosen: 4 MB for 10,000 entries is no problem, and a phone does not open a `.gz` file.

**D. One JSON object per line.** Easy to stream. Not chosen: a cut-off file looks complete, and it is harder to read.

**E. One `cards` table that rows refer to by key.** Smaller when cards repeat. Not chosen: a deck would read as a list of ids. Most size is in the collection, where cards seldom repeat.

**F. Reusing the domain types.** Less code. Not chosen: see section 2. A `Card` would also bring its whole snapshot.

**G. The share sheet instead of a save dialog.** The app already shares decks this way. Not chosen as the only way: on Android the app does not learn whether a file was saved, desktop has no share sheet, and it invites sending personal data to another app by mistake. A saved file can be shared from the system's file manager.

**H. Failing the export on any unreadable value,** or **leaving it out in silence.** The first keeps people from their data, the second makes the file lie.

## Open questions

### Questions for the maintainer

1. **Saving only, or a Share action too?** Save uses the system's dialog on all platforms (section 7). Adding Share on Android and iOS makes sending the file quicker, at the cost of a second path to build and test. *Recommendation: save only.*
2. **Should the file hold only per-user settings?** Theme and dynamic colour are app-wide, so they are left out (section 2). *Recommendation: yes, leave them out.*
3. **Are no prices in the export acceptable?** Users who want a valuation will not get one from the file (section 4). *Recommendation: yes, no prices; revisit with the Phase 5 pricing design.*
4. **Should Scrydex be asked about names in the file?** The question to add to #424: "May a user export a file listing their own cards with your card id, name, number and expansion name?" *Recommendation: ask it, and build the export without waiting. The public mobile release already waits for Scrydex.*
5. **Does delete remove the list in section 8?** The parts that go beyond decks and settings are the desktop Scrydex key and the downloaded catalog. *Recommendation: remove both. "Delete my data" that leaves a paid key or past searches behind would surprise people more than entering the key again.*

### To check during implementation

- That each platform's save dialog suggests the file name, handles a name that is taken and reports cancel as section 7 assumes, including `FileDialog` on Linux *(unverified)*.
- That Android's cloud storage providers allow the app to delete a document it just created *(unverified)*.
- That iOS and Android behave as section 7 says when the app is ended or a copy fails *(unverified)*.
- The variants, Japanese card ids and Japanese numbers in the example. They follow Scrydex's documented patterns and have not been checked with a live key.

## Rollout

Stage C of design 0005: after the switch-over (#440), before the first public release. It needs the user database (#435), the settings modules and the Data and storage pane.

1. **Export:** the types, the mapping and the tests, then the save dialogs and the pane's row.
2. **Delete:** `reset()` on the settings interfaces, the eraser with its flag, then the dialogs.

**Tests**

- The example file decodes into the types in section 2, and a database seeded with its content exports to the same JSON.
- An empty database gives a valid file with empty lists.
- Deleted decks, packs, entries, favorites and card rows are absent, as are live cards of a deleted deck.
- An undecodable snapshot, a game this build does not know and an unlisted variant export in full. Undecodable tags give a file with one `unreadable` item.
- Both guards in section 6.
- 100,000 entries export without holding the file in memory as one string.
- A failed read, a failed write and a cancelled dialog each show the right state and leave no file behind, or say that one is left.
- On Android, the copy completes after the app was ended behind the save dialog, and replacing a longer file leaves valid JSON.
- Delete: every store in section 8 is empty and what is kept is kept; stopping at each step and starting again finishes the work; a failure at each step gives the right text; no deleted text is left in the database file.
- By hand on each platform: save to a local folder and to cloud storage, cancel, and run out of space.

**Backing out.** Before the first public release the format can change freely. After it, version 1 stays readable for good; a mistake is fixed with version 2. The export row can be removed without touching stored data.
