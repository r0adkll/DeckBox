# Design 0007: Export file format

## Status

**Accepted (2026-12-30).** Tracking issue: #502 (parent #388). PR: #533. The maintainer answered this document's five questions and approved it in round 13; the answers are under [Open questions](#open-questions).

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
- **Name:** `deckbox-export-2026-12-30.json`, with the device's local date in ASCII digits. It has no user name, device name or id. If the name is taken, the save dialog renames the file or asks. A shared file has the same name.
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
- **Order.** Decks and packs are ordered by `createdAt`, then `id`. Entries are ordered by `createdAt`, card key, variant, condition, company, grade; favorites by `createdAt`, card key; the cards in a deck or pack by board, the time they were added, card key; tags by text; `settings.games` by slug; `enabledLanguages` by code. `deckCardConfig` keeps its own order, which has a meaning. Text compares by code point, and null comes first. The order of the rest carries no meaning; it is fixed so that the same data gives the same file.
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
| A field removed, renamed, or given another type or meaning, outside `settings` | Goes up |
| A setting removed because the app no longer has it | Stays |
| A setting given another type or meaning | Gets a new name, and the old one is removed. Stays |
| A change to the card key's `game:language:id` form | Goes up |

**What a reader does,** whoever writes it:

1. Checks `format` first. If it is missing or not `deckbox-export`, the reader says that this is not a DeckBox export. Then it checks `formatVersion`, refuses a version above the ones it knows, and says that the file comes from a newer DeckBox.
2. Ignores fields it does not know. It reports a top-level section it does not know, because that may be user data.
3. Can rely on every field in section 2 being present in a version 1 file, except inside `settings`. A field added later can be missing, and then its stated default applies.
4. Treats a field listed in `unreadable` as unknown and not as empty. It must never replace a value the reader already has. A deck listed there with `tags` has `[]` in the file, but its tags are not known to be empty.
5. Handles what is missing or unknown as follows. "Reports" means that the user is told; nothing is dropped in silence.

| Missing, damaged or unknown | Reader |
|---|---|
| A whole section, such as `decks` or `unreadable` | Treats it as empty and reports it. Without `settings` it keeps all its own settings |
| `exportedAt` or `appVersion` | Carries on; neither is needed |
| A field of a row | The file was edited by hand. Skips the row and reports it |
| A card key that is not `game:language:id`, or a card of another game than its deck or pack | Skips that card's row, keeps the deck or pack, and reports it |
| Game | Skips the deck, pack or row and reports it. Nothing in the build can show it |
| Language in a card key | Keeps the row. Whether the card can be found is a question for the catalog, as for any key |
| Variant, condition, grading company, grade, format, board | Keeps it as it is. Design 0001, section 5.3 keeps counts whatever Scrydex renames |
| A setting, missing or with an unknown value | Keeps its own setting |
| An entry in a list setting (`enabledLanguages`, `deckCardConfig`) | Leaves out that entry and uses the rest, as design 0005 does for stored language codes. If nothing is left, keeps its own setting |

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
- A file of prices is a copy of Scrydex's data that leaves the app. Its terms forbid redistribution without authorization (design 0002, "Scrydex's terms"), and #424 has no answer yet. Leaving prices out means the export does not depend on that answer. A price could be added later as an optional field; the Phase 5 pricing design looks at that again (round 13).

**What still touches Scrydex's terms.** The key, names, number and expansion name are Scrydex's data about cards the user chose. This is far less than a snapshot, and a list of cards without names is of little use to a person. The nine questions in design 0002 do not ask about it (question 5 covers data cached on devices), so it is put to Scrydex as a tenth (maintainer decision, round 13; #424). The export is built without waiting for the answer. If the answer is no, the four values are written as `null`; readers already accept that, so the version does not change.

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
| The `pending_erase` marker (section 8) | User database |
| Row ids other than a deck's or pack's, `deleted_at`, `refreshed_at`, `snapshot_version`, image addresses | User database |
| Card snapshots, prices, search results, stored searches | Both databases |
| Device model, system version, file paths | Nowhere; not collected for the export |

**How this is kept true.** The exporter fills the types in section 2 from named queries and settings interfaces. It never copies a table or walks the preferences store. Two tests guard it: one fills every store with recognisable secrets and asserts that none is in the file; the other lists the per-user settings and the user database's columns, and fails when a new one is neither exported nor named as left out.

### 7. Saving and sharing, and what can go wrong

**Android and iOS offer Save and Share; desktop offers Save** (maintainer decision, round 13). On mobile, tapping the row asks which one. On desktop it goes straight to saving. Both start from the same finished file.

**Save** uses the system's save dialog on every platform. It reaches local folders and the user's cloud storage, and needs no permission.

| Platform | Dialog | Then |
|---|---|---|
| Android | `ACTION_CREATE_DOCUMENT` | The app copies the finished file to the chosen document, opened in mode `wt` so that a longer file already there is cut off |
| iOS | `UIDocumentPickerViewController(forExporting:asCopy:)`, as a copy | The system copies the finished file |
| Desktop | `java.awt.FileDialog` in save mode | The app writes `<name>.part` beside the target, then renames it over the target, so a file being replaced survives a failure |

**Share** hands the finished file to the system's share sheet.

| Platform | Sheet | What is handed over |
|---|---|---|
| Android | `ACTION_SEND` in the system chooser, type `application/json` | A `content://` address from the app's existing `FileProvider`, in `EXTRA_STREAM` and in the intent's `ClipData`, with read permission only. The provider's path list gains `exports/`, beside `deck_exports/` |
| iOS | `UIActivityViewController` | The address of the file in the cache directory. On iPad the sheet needs an anchor, which is the row |

- **The receiving app may read the file after the sheet has closed,** for example a mail app that uploads later. A shared file therefore stays in the cache for a day.
- **The app learns little about the result.** Android does not say whether anything was sent. iOS says whether an action completed, was cancelled or failed *(unverified)*. So DeckBox never says that a file was shared, and reports only a failure it was told about.
- **If no app can take the file,** the system's sheet says so.

**Order of work**

1. Read all rows in one database transaction, so that decks and cards agree, then the settings. Close the transaction before writing.
2. Write the file into a new folder with a random name under `exports` in the app's cache directory, streaming it so that a large collection is not held as one string. The folder of its own means that a second export on the same day does not change a file that another app is still reading.
3. Only when that file is complete, open the save dialog or the share sheet.
4. Clean up. After Save, the cache copy is deleted when the dialog finishes. After Share, it is deleted at once if iOS reports a cancel, and otherwise kept. Whatever is left is deleted at an app start once it is a day old. The cache directory is not part of device backups.

**Android may end the app while the dialog or sheet is open.** For Save, the path of the finished file is kept in saved state, and the copy goes ahead when the result arrives. If the finished file is gone by then, that counts as a failed write. For Share there is nothing left to do. The day's wait in step 4 keeps the clean-up from deleting a file that is still needed.

**An export is running** from the tap until the save dialog's copy has finished, or until the share sheet has closed: the app is in front again on Android, or the sheet's completion handler has run on iOS. *Delete my data* is disabled until then, and an export cannot start during a delete (section 8). A delete started afterwards removes a shared file at once, even within its day. An app that has not read it by then gets nothing, which is what a user who asked for deletion should expect.

**The export is whole or it is not there,** with one named exception. If reading or writing fails, the user gets no file. The exception is a deck's `tags`, the only exported column stored as JSON. If one does not decode, refusing would lock a user out of all their data because of one bad value. It is written as `[]` and listed in `unreadable`:

```json
{ "section": "decks", "id": "5b0c1f5e-3c0e-4a57-9f0b-8d1f4c2a7e61", "field": "tags" }
```

`section` is a top-level field name, and `id` is the row's id, or null if it has none. No row is left out for being unreadable: every other column is plain text or a number.

**What the user sees,** in the Data and storage pane:

| State | Text |
|---|---|
| Row | **Export my data.** A readable file with your decks, booster packs, collection, favorites and settings. DeckBox cannot import this file yet. |
| Choice, Android and iOS | **Export my data.** The file is not encrypted. Anyone you share it with can read it. *Save* · *Share* · *Cancel* |
| Working | Preparing your export... (the row and *Delete my data* are disabled while an export runs; leaving the pane while the file is prepared cancels, rotating does not) |
| Saved | Your data was exported. |
| Saved, `unreadable` not empty | Your data was exported, except for {n} values that could not be read. The file lists them. |
| Shared, or the sheet closed | Nothing |
| The same, `unreadable` not empty | The export leaves out {n} values that could not be read. The file lists them. |
| Save dialog cancelled | Nothing |
| Reading failed | Your data could not be read, so no file was made. *Try again* |
| Writing the cache file failed | The export could not be prepared. Check that this device has enough free space. *Try again* |
| Saving to the chosen place failed | The file could not be saved. Check that there is enough space, or choose another place. *Try again* |
| Sharing failed, or the sheet could not be opened | The file could not be shared. *Try again* |
| Writing failed and the partial file is still there (Android) | The file could not be saved. An incomplete file may be left where you chose to save it. Delete it and try again. |

- **A failed copy on Android** leaves a document behind. The app deletes it if it was empty when the user chose it, that is, new. It never deletes a file that already had content, because that may be an earlier export; its old content may be lost. Some storage providers also refuse the delete. The last row covers all three.
- **iOS** reports that a place was picked or the dialog was cancelled, and not whether the system's own copy failed *(unverified)*. There "Saved" means handed over to the system, and only the failure to write the cache file is reported.
- **A `.part` file** can stay in the user's folder if desktop DeckBox is killed while copying. It is not cleaned up, because the app does not record where the user saves.
- **A cut-off file is not valid JSON,** so no reader can take it for a complete one.

### 8. Delete my data

Design 0005 says delete "removes everything the user has stored" in two steps with Cancel as the default. An implementation issue needs to know what that covers and how it runs.

**Scope.** This section covers an install without an account, which is all that exists. With sync, design 0001, section 5.5 makes hard deletes wait for the server's acknowledgement, and other devices hold copies. Design 0003 must define account-wide delete before sync ships.

**What is removed,** in this order:

| # | Removed | Through |
|---|---|---|
| 1 | All rows in the user database, soft-deleted ones and card snapshots included, and unsaved drafts | `:data:db:user` and the repositories (below) |
| 2 | On desktop, the Scrydex key, its hint and its last check, also when it is only held for this run | `ScrydexCredentialStore.remove()` |
| 3 | The catalog database, which holds past searches, and the image cache | Design 0005's two clear actions, after catalog requests are cancelled |
| 4 | Files in the cache folders `exports` (exports, shared ones included) and `deck_exports` (shared deck images) | The export and sharing modules |
| 5 | Every per-user setting, and theme, dynamic colour and the daily credit limit | `reset()` on the settings (below) |

The key goes before the catalog and the credit limit, so that direct mode cannot download again or spend credits at the default limit.

**Kept:** the session id, which only names local storage; today's credit count, so that deleting does not reset the daily limit's counter; and Firebase's App Check token, which identifies the app and not the user.

#### Who runs it

- **The confirmations** belong to the Data and storage pane. The row is disabled while an export runs, and the export row while a delete runs, so neither touches the other's files.
- **The work** runs in `UserDataEraser`, in a coroutine scope that lives as long as `UserScope` and not in a presenter's. It exposes `state: StateFlow<EraseState>`: idle, working, done, or failed with the list of what is left. The pane only calls `erase()`.
- **The root composable** in the app module observes that state. While it is not idle, the root draws the erase screen **in place of** the app's content, and leaves the content out of the composition. No screen, presenter or editor is then alive, whichever window or pane it was in. When the user closes the erase screen, the root creates its main and detail back stacks anew, with no saved state, and the app opens as on first launch.

#### Step 1: the user database

**The database is emptied, and its file is kept.** Its driver is open in `UserScope`; deleting the file would mean tearing that scope down and building it again while the app runs. (The catalog's clear does replace its file. Its owner has to close and reopen the driver for that, which matters most on Windows, where an open file cannot be deleted.)

1. **Stop writers.** All writes to the user database go through one writer. The erase waits for the writes already queued, for at most 30 seconds, and then runs as the next one. Writes that arrive later are refused until the erase ends. This is a requirement on the new repositories: today's deck builder repository writes from its own scope and keeps drafts in memory.
2. **One transaction** deletes every row, children first, and inserts a marker into a new table:

   ```sql
   CREATE TABLE pending_erase (
     id INTEGER NOT NULL PRIMARY KEY CHECK (id = 1),
     resumed INTEGER AS Boolean NOT NULL DEFAULT 0
   );
   ```

   The transaction has no time limit. It either commits or changes nothing.
3. **Drafts** held in memory by the deck and booster pack repositories are cleared.
4. **Remove the old text from the files.** Deleting rows does not do that. The drivers use a write-ahead log on Android and desktop, and in a test with SQLite 3.53.4 the deleted text stayed in the `-wal` file after `secure_delete` and `VACUUM`. So: `secure_delete` is set on every connection when it opens, because it applies to one connection; after the transaction come `VACUUM`, which cannot run inside one, and `PRAGMA wal_checkpoint(TRUNCATE)`. The checkpoint returns "busy" while anything is reading. Its result is checked, and it is tried again after step 5, when no observer is left. If it is still busy, the next app start runs it before the first query; every app start does so. A failure here is logged and not shown, since the user's data is gone from the app. *(To verify on the app's own drivers, and the journal mode on iOS.)*

**If the user database cannot be opened,** there is nothing to run a transaction on, and deleting its file and journal files is the only way to do what the user asked. The eraser does that after the same two confirmations, runs the later steps, and asks the user to restart the app, because `UserScope` still holds the failed driver. There is no marker in this case, so if the app is killed during the later steps they are not resumed; the user can run Delete again.

#### The later steps

- Each step can be repeated without harm. Each catches every error, has a limit of 30 seconds, and counts as failed when it is reached; the next step still runs. The credential store handles its calls one at a time, so a removal that finishes late cannot remove a key saved after it.
- **Settings.** The per-user store removes every key under `user:<sessionId>:`, including ones this build does not know, such as a language setting of a newer version's game. The app-wide keys are removed by name. Each settings object then emits its defaults to its observers. The writes are flushed to disk before the marker is cleared.
- **The credit limit** returns to its default of 150. `DirectModeUsage` is implemented in `:data:network:direct`, which iOS and release Android builds do not link, so `:data:network:api` gains a `NoDirectModeUsage` object that does nothing, bound the way design 0005 binds `NoScrydexCredentials`.

#### Interruption and failure

**The marker means "step 1 is done; repeat the later steps".** It is in the same transaction as the deletion, so the two cannot disagree. **Step 1 never runs without a fresh confirmation.** A flag in the preferences would not be safe: a lost write could wipe data added later, or a device backup taken during a delete could wipe the data it restores.

- **At app start** the marker is read before anything else uses the user database, ahead of the purge of soft-deleted rows and the clean-up of snapshots (design 0001, sections 5.2 and 5.5), which then have nothing to do. If it is there, the eraser starts in "working", the root draws the erase screen first, and steps 2 to 5 run after that first frame, as design 0005 requires for the credential store.
- **It resumes once.** `resumed` is set before the steps run again. If it is already set at a start, a step may be what ends the app, so nothing runs: the user sees the failure text with all later items listed.
- **The marker is cleared before the erase screen can be closed,** and a checkpoint follows at once so that the change is on disk. This holds when steps failed too. Nothing is retried after the user closes the screen, because by then there may be new data or a new key.
- **If step 1 fails,** the transaction never started or has rolled back, and nothing else runs.

| State | Text |
|---|---|
| Row | **Delete my data.** Removes your decks, booster packs, collection, favorites and settings from this device. |
| Confirmation 1 | **Delete your data?** This removes your decks, booster packs, collection, favorites and settings, and all downloaded card data. It does not reach files you exported or shared, images you saved or shared, or backups made by your device. *Export first* · *Cancel* · *Continue* |
| Confirmation 1, added on desktop | Your saved Scrydex key is removed too. Downloading card data again uses your Scrydex credits. |
| Confirmation 2 | **This cannot be undone.** *Cancel* · *Delete everything* |
| Working | Deleting your data... |
| Done | Your data was deleted. *Close* |
| Done, database could not be opened | Your data was deleted. Quit DeckBox and open it again. |
| Step 1 failed | Your data could not be deleted. Nothing was removed. *Try again* · *Close* |
| A later step failed | Your decks, booster packs, collection and favorites were deleted, but this could not be removed: {Scrydex key, downloaded card data, temporary files, settings}. *Try again* · *Close* |

- *Export first* closes the dialog and starts the export; the user opens Delete again afterwards. Cancel has the focus in both confirmations.
- *Try again* runs only what failed; after an interrupted resume, all the later steps. After step 1 failed that is the whole delete, under the confirmation just given. It is not offered for step 1 once the screen is closed.
- *Close* after a failed step 1 returns to the app with all data in place.
- "Images you shared" is there because on Android sharing a deck image saves a file named after the deck in Pictures.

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

A new feature group, `:features:userdata:{api,impl,test}`. `api` has `UserDataExporter` and `UserDataEraser`, bound in `UserScope`, and `EraseState`. The app module's root observes that state (section 8). `impl` has the file types, the mapping from the user database and settings, and the save dialog per platform. Sharing goes through `ShareManager` in `:features:sharing`, which gains an action for a file: its path, name and MIME type. Its desktop implementation is never asked for one. The pane learns whether to offer Share from `SettingsCapabilities`, as for other platform differences (design 0005, Appendix I). `impl` coordinates and owns no storage: the export queries and the emptying of the user database belong to `:data:db:user`, and the rest to the owners in section 8. The pane stays in `:features:settings:ui` and calls `api`. Design 0005 has the settings feature call the owning modules directly; one coordinator is added here because both actions span several of them.

### Amendments to accepted documents

Made with this document's acceptance, in the same PR.

| Document | Amendment |
|---|---|
| 0001 | Amendment 5: the one exception to "never wiped", the `pending_erase` table, connection settings and the single writer, the start-up order, and what 0003 has to define |
| 0002 | Amendment 5: `NoDirectModeUsage`, and a tenth question to Scrydex |
| 0005 | Amendment 2: `reset()`, the no-op binding, the Share capability, the catalog clear's driver, and pointers to this document |
| `CONTEXT.md`, "User database" | The same exception |

## Alternatives considered

**A. CSV files in a ZIP.** Opens in a spreadsheet. Not chosen: decks with cards need several linked files, CSV has no types or nulls, and spreadsheets turn values such as card number `4/102` into dates. A CSV of the collection could be a separate feature.

**B. A copy of the user database.** No mapping to write. Not chosen: it would expose snapshots and deleted rows, make the schema a public contract, and be unreadable to most users.

**C. Compressed JSON.** Perhaps a tenth of the size. Not chosen: 4 MB for 10,000 entries is no problem, and a phone does not open a `.gz` file.

**D. One JSON object per line.** Easy to stream. Not chosen: a cut-off file looks complete, and it is harder to read.

**E. One `cards` table that rows refer to by key.** Smaller when cards repeat. Not chosen: a deck would read as a list of ids. Most size is in the collection, where cards seldom repeat.

**F. Reusing the domain types.** Less code. Not chosen: see section 2. A `Card` would also bring its whole snapshot.

**G. Only the share sheet, or only the save dialog.** With only the sheet, Android never learns whether a file was saved, and desktop has no sheet. This document first proposed only the save dialog, because Share is a second path to build and test and makes it easier to send personal data by mistake. The maintainer chose both on mobile (round 13); the choice dialog carries the warning.

**H. Failing the export on any unreadable value,** or **leaving it out in silence.** The first keeps people from their data, the second makes the file lie.

**I. Deleting the user database file.** Leaves nothing behind in the file. Not chosen while the database opens: the scope that holds it would have to be rebuilt in a running app.

**J. A `delete_pending` flag in the preferences.** No new table. Not chosen: see "Interruption and failure".

## Open questions

**For the maintainer:** none. Decided on 2026-12-30 (round 13):

| # | Question | Decision |
|---|---|---|
| 1 | Save only, or Share too? | Save and Share on Android and iOS; Save on desktop (section 7) |
| 2 | Which settings go in the file? | Per-user settings only. Theme and dynamic colour stay out (section 2) |
| 3 | Prices in the file? | None. Looked at again with the Phase 5 pricing design (section 4) |
| 4 | Ask Scrydex about card names in the file? | Ask, and build without waiting. A "no" turns the names, number and expansion name into `null`, with no version change (section 4) |
| 5 | What does "Delete my data" remove? | Everything listed in section 8, including the downloaded catalog, the image cache and the desktop Scrydex key |

### To check during implementation

- That each platform's save dialog suggests the file name, handles a name that is taken and reports cancel as section 7 assumes, including `FileDialog` on Linux *(unverified)*.
- That Android's cloud storage providers allow the app to delete a document it just created *(unverified)*.
- Sharing *(unverified)*: that receiving apps on Android read a `FileProvider` address of type `application/json` and still can after the chooser closes; what iOS's completion handler reports for cancel, success and failure; the iPad anchor.
- That iOS and Android behave as section 7 says when the app is ended or a copy fails *(unverified)*.
- What `secure_delete`, `VACUUM` and the checkpoint leave in the `.db`, `-wal` and `-journal` files on the Android, iOS and desktop drivers, and which journal mode iOS uses *(unverified)*. The test quoted in section 8 did not use the app's drivers.
- The variants, Japanese card ids and Japanese numbers in the example. They follow Scrydex's documented patterns and have not been checked with a live key.

## Rollout

Stage C of design 0005: after the switch-over (#440), before the first public release. It needs the user database (#435), the settings modules and the Data and storage pane.

1. **Export:** the types, the mapping and the tests, then the save dialogs, sharing on Android and iOS, and the pane's row.
2. **Delete:** `reset()` on the settings interfaces, the eraser with its marker, the root's erase screen, then the confirmations. The `pending_erase` table and the single writer are part of the user database and its repositories (#435, #438).

**Tests**

- The example file decodes into the types in section 2, and a database seeded with its content exports to the same JSON.
- An empty database gives a valid file with empty lists.
- Deleted decks, packs, entries, favorites and card rows are absent, as are live cards of a deleted deck.
- An undecodable snapshot, a game this build does not know and an unlisted variant export in full. Undecodable tags give a file with one `unreadable` item.
- Both guards in section 6.
- 100,000 entries export without holding the file in memory as one string.
- A failed read, a failed write and a cancelled dialog each show the right state and leave no file behind, or say that one is left.
- On Android, the copy completes after the app was ended behind the save dialog, and replacing a longer file leaves valid JSON.
- Sharing: the sheet opens only for a complete file; the file is still there after the sheet closes, gone after a day and gone after a delete; two exports on one day do not touch each other's file; the address given out on Android allows reading only. Desktop offers no Share.
- An export, a delete and a second export give the empty file. Neither action can start while the other runs.
- Delete, all steps: every store in section 8 is empty, what is kept is kept, and a per-user key this build does not know is gone.
- Delete, interruption: ending the app after the transaction and after each later step, then starting it again, finishes the later steps. Rows added while no marker exists are never deleted at a start. A second interrupted resume runs nothing and shows the failure text. The start-up purge does not run before the marker is handled.
- Delete, failure: each step failing, throwing and running past its limit gives the right text, and Close always works. A database that cannot be opened is replaced.
- Delete, writers: a write queued before is gone and a write during is refused. Drafts are gone. A catalog request in flight does not refill the catalog.
- Delete, files: after it, a known text from a deck name is in none of the `.db`, `-wal` and `-journal` files, on each of the three drivers.
- Delete, root: the main and detail back stacks are new, and the erase finishes though the settings pane is gone.
- By hand on each platform: save to a local folder and to cloud storage, cancel, and run out of space. On Android and iOS: share to a mail app and a messaging app, and cancel.

**Backing out.** Before the first public release the format can change freely. After it, version 1 stays readable for good; a mistake is fixed with version 2. The export row can be removed without touching stored data.
