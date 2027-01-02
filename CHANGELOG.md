# Change Log

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

TODO: Use https://github.com/ffurrer2/extract-release-notes when crafting a release

## [Unreleased]

### Added

- [Desktop] The daily credit limit in Settings is kept. It is 150 unless you change it. The credits of each day are counted against it, across restarts, once the app reads the catalog with your own key.
- [Desktop] With your own Scrydex key, the filters offer no attack damage range, which Scrydex cannot answer rightly
- [Desktop] The card catalog can be read straight from Scrydex with your own key. It counts the credits of each request before it is sent, and does not repeat one that failed and was charged. Nothing uses it yet.
- A deck list that is imported no longer takes the wrong card where several expansions share a set code, such as CEL: the name has to match too, and a line that matches none says so. Exported lines of the few cards whose printed number is not in their id now lead back to them.
- A client for the Scrydex API (`:backend:scrydex`), for the server and for your own key on desktop. Nothing uses it yet.
- Scrydex cards, prices and expansions are turned into the app's own format, with English values for Japanese cards. Nothing uses it yet.
- Searches can be written in Scrydex's query syntax, for your own key on desktop. One that Scrydex cannot answer is refused before it costs a credit. Nothing uses it yet.
- [Desktop] Settings lists the Scrydex connection. Your own Scrydex key is kept until you quit, and is checked for free when you save it. Nothing else uses it yet.
- Browse and the card picker show the filters that are on under the search bar. A tap removes one, and *Clear all*, which can be undone, removes them all.
- [Desktop] With your own Scrydex key, a card's related rows that are not downloaded have a button that loads them and says what it costs
- The expansion's name on a card's page opens that expansion
- The deck and booster pack builders say why prices cannot be fetched when none are downloaded. The tip about Japanese cards waits until cards can be browsed.
- A card that is not downloaded, and a deck text with such cards, say why the app cannot fetch them. Your own cards, decks and collection work all the same.
- Refreshing a card's prices shows that it is running
- Browse, the card picker, Expansions and an expansion's cards say why there are no cards when the app cannot fetch them: this build has no card catalog, no Scrydex key is connected, or today's credit limit is reached. Cards that are already downloaded stay. Any other failure can be retried, also when it was a later page that failed.
- [Desktop] With your own Scrydex key, every Retry says how many credits it costs, and a request that failed is sent again only when you press it. A search that cannot work says so and has no Retry. Nothing uses the key yet.
- [Desktop] Downloaded cards and expansions that are out of date show when they were downloaded and can be refreshed, with the cost in credits
- Sharing a deck on desktop copies its text or image to the clipboard
- A Games and languages pane in Settings, to switch on Japanese cards and choose the text shown on them
- The server's first routes, `/healthz` and `/v1/config`, with its configuration and error format. The app does not call it yet.
- The server's database schema, and a `migrate` command that updates it before a new version starts. No route uses it yet.
- An empty `:backend:server` module, and `-Pdeckbox.serverOnly=true` to build it without the app or an Android SDK
- `scripts/setup-desktop-signing`, a guided set-up for signing and notarising the macOS desktop app, and `-Pdeckbox.desktop.sign=true` to sign a build. Builds are unsigned without that flag.
- A database for downloaded card data of every game, which can be cleared at any time. The app does not use it yet.
- Pokémon's deck sections, counters, tips with suggested Energy, card pickers and related cards as plain data, for the coming multi-game screens. The app does not use them yet.
- Pokémon's symbols, card attributes and wording for those screens, with Japanese card text shown in English where it is translated. The app does not use them yet.
- The user database for the multi-game card model (`:data:db:user`): decks, booster packs, the collection and favorites, with a snapshot of every card in them. Nothing uses it yet.
- The logic of a filter sheet that is built from a game's search fields: selections kept in saved state, the search they make and filtering of loaded cards. The app does not use it yet.
- The filter sheet itself, with chips, symbols, number ranges, text and searchable lists. It works with the keyboard alone. The app does not use it yet.
- The mappers between the backend's card data, the downloaded card database and the multi-game card model (`:data:db:mapping`). Prices missing from a response never replace stored ones. The app does not use them yet.
- Repositories for expansions, cards, search results and prices of every game, on top of the downloaded card database. They show stored data at once and keep it when a request fails. The app does not use them yet.
- A price card and a deck value summary for the coming Scrydex prices (`:ui:pricing`). Every amount is shown in full with the date it was checked, currencies are never added together, and a missing price is never counted as zero. The app does not use them yet.
- Repositories for the collection and favorites of every game, kept in the user database. Copies can be split by condition or grade, and a variant that no longer exists keeps its copies. The app does not use them yet.
- Repositories for decks and booster packs of every game. A deck opens, is checked against its game's rules and can be filtered without a connection, and both have a value at the stored prices. The app does not use them yet.
- The prices of a whole deck or booster pack can be refreshed together, and only those that are missing or out of date. Where that would cost the user Scrydex credits it waits until they ask, and says about how many. The app does not use it yet.
- After a downgrade, decks, booster packs, favorites and collection entries of a game that only the newer version knows are kept and left out of the lists. Before, one of them stopped its whole list from loading. The app does not use these lists yet.
- Made-up card data in development builds, with drawn placeholder images, until the app can reach Scrydex. Release builds have no card data of the new kind yet. No screen shows it yet.
- The new user database is opened and tidied in the background each time the app starts. The app still keeps its decks and collection in the old one.
- The interfaces for the user's own Scrydex key and a daily credit limit on desktop, a store that keeps a key only until the app quits, and the estimated cost of each kind of request. Nothing can enter, check or use a key yet.
- [Desktop] A Scrydex connection pane for Settings: what the paid plan means, fields for your own Scrydex key, its status, a daily credit limit and what each action costs. Settings does not list it until the app can keep a key.
- The messages a catalog screen shows on desktop when there is no Scrydex key, when today's credit limit is reached, and when stored data can be refreshed for a number of credits. No screen shows them yet.
- One shared lookup for a game's rules, sections and labels, which screens and repositories use instead of their own. Nothing changes in the app.
- A card tile, grid and list for the cards of every game. They show a card back where an image is missing or fails to load, and name a card in its own language. No screen uses them yet.
- A deck check above the cards in the deck builder, with its details in a sheet. It counts English and Japanese prints of a card together. Cards that cannot be checked are marked and listed with what to check by hand, and a deck with such a card never reads as free of problems.
- When Browse is opened from a deck or booster pack for one kind of card, a locked chip under the search bar and in the filter sheet says which.
- With Japanese cards switched on, a switch between English and 日本語 on Browse, Expansions and the card picker. The choice is shared by the three. Changing it keeps the search and the filters, except the expansion filter, and says so.
- A tip on Browse that Japanese cards can be switched on. It is gone for good once it is dismissed or they are switched on.
- Japanese cards can be read without knowing Japanese. Card detail shows the English name under the printed one, and a switch between the printed and the English text wherever a card has a translation. It keeps the choice for every card, and says so when a card has no translation. Japanese cards have a "JA" badge in decks, booster packs and favorites, and screen readers read printed names in Japanese.
- A deck and booster pack builder that draws the sections, counters and tips its game supplies, for cards of every game. Its buttons have names for screen readers, and its header grows with large text. The deck builder uses it.
- Card detail shows prices by condition for each variant of a card, with the day they were checked. Prices older than two days are marked. On the phone apps old prices are updated when a card is opened. On desktop, where that costs Scrydex credits, a button says what it costs and nothing is updated until it is pressed.
- The deck and booster pack builders show what their cards are worth, in each currency, and say how many cards have no price and how old the prices are. On the phone apps old prices are updated when a builder is opened. On desktop, where that costs Scrydex credits, a button says about how many and nothing is updated until it is pressed.
- [Desktop] The packaged app writes amounts and dates in the format of the computer's language and region.

### Changed

- Android 12 (API 31) is now the minimum supported version, and the app targets Android 16 (API 36)
- Upgraded to Kotlin 2.5 with K2, Compose Multiplatform 1.13, Gradle 9.9, AGP 9.5 and JDK 21
- Dependency injection now uses Metro instead of kotlin-inject and KSP. Decks, booster packs, the collection and settings belong to a user session, of which there is one for now.
- Strings are now Compose Multiplatform resources, one file per module. No text changed.
- Images are loaded with Coil 3, and the image cache on disk is limited to 250 MB
- Upgraded to Ktor 3.6, OkHttp 5.5, Coil 3.7, SQLDelight 2.4 and kotlinx-datetime 0.9.1. The database format is unchanged.
- Upgraded to Circuit 0.40, Material 3 1.13 and AndroidX Paging 3.5. On iOS, going back is now a swipe from the edge of the screen instead of from anywhere on it.
- The app entry points moved to `app/android`, `app/desktop` and `app/ios`, with their shared code in `app/common`
- The iOS app now requires iOS 17.5 or newer
- Each feature's `api` module now holds its own screen keys, which extend `BaseScreen`. Saved navigation state from earlier builds cannot be restored.
- Sort orders, grid sizes and card layouts are now stored per user session, and theme settings stay app-wide. Sort orders, grid sizes and layouts chosen in earlier builds go back to their defaults once.
- Settings is a new screen, with the theme (system, light or dark) and, on Android, dynamic color as its first settings. The placeholder account and rows are gone. On a wide window, going back from settings returns to where you were, and on desktop it also opens from the application menu.
- Every screen now knows which game, card or expansion it is about, and the tabs follow the game of the screen they belong to. The Decks tab is shown as selected when the app starts.
- Card detail now reads the new card data and the new user database: it lists the variants a card really has, and a card in your decks or collection opens without a connection. Marketplace prices, buy links and "Evolves to" are gone from it.
- Favorites are a screen of their own, which lists the favorites in every language and opens without a connection. Favorites marked before this are not in it, and it has no filter or editing mode.
- Swiping between cards works from Browse too, where it goes through the search. The cards of an expansion or a search are those already loaded, and more are fetched only near the end.
- With your own Scrydex key, opening a card no longer searches for related cards, because each search costs a credit. Only related cards that are already stored are shown.
- The deck list and the deck picker show the decks of the new user database, and only those of their game. A deck's format tag comes from checking its cards against the game's rules, so Pokémon decks show none until there is legality data.
- The deck builder opens decks from the new user database and works without a connection. It draws the sections, counters and tips of the deck's game, with an "Other" section for cards whose kind is not known, and suggests basic Energy even when that card is not stored. A tip opens Browse with only the cards it is about. The format in the header shows only for a game with legality data, and the deck's prices are gone until Scrydex prices arrive. Opening a new deck that was never changed closes the builder if the app was ended in between.
- Booster packs are kept in the new user database: the list, the builder and the picker show the packs of their game, and cards added from Browse or card detail appear in them. The builder groups cards as the game does, with cards of no known kind under "Other", and opens without a connection. Its marketplace prices and the legality sort order are gone. Packs made in earlier development builds are not listed. Adding a pack to a new deck opens that deck with the cards of the pack.
- Expansions and their cards come from the new catalog, with progress from the new collection. They are grouped as the game groups them, with expansions of no series under "Other". A filter of an expansion is a search within it, made when the filter sheet closes, and the grid size button moved from the filter to the top bar. The legality of an expansion is gone from its card. A Japanese expansion shows its printed name with the English one under it. In development builds the list has the made-up expansions.
- Browse searches the cards of the new catalog and has the new filter sheet, whose selections apply when it closes. A search finds the text anywhere in a card's name, not only at its start. The grid size button moved from the filter to the search bar. In development builds Browse lists the made-up cards.
- Import and export of deck text use the new user database and the new card data. Exported text lists the cards by section, counts copies and has one card on each line in the form that the importer reads, so an exported deck can be imported again, also one with Japanese cards. Those are written with their expansion's id, with a warning first that other tools may not read them. The exported image has the cards in the same order, and a card of no known kind is no longer missing. The importer looks up a whole list at once when typing stops, instead of at each key press. With your own Scrydex key it looks up cards that are not stored only when you press Import, because that costs credits. Until then those lines are grey.
- The collection editor offers every variant that a card has, by name, whether or not it has a price. It opens a card that is already stored without a request, and keeps copies of a variant that the card no longer has, which can only be removed. Its copies are in the new user database.

### Deprecated

### Removed

- The old data layer: the client for the previous card API, its card and deck models, the old database `deckbox.db` with its repositories, and the marketplace prices. Decks, booster packs, favorites and the collection of earlier builds are not carried over. A `deckbox.db` from such a build stays on the device and is not opened.
- The unmaintained `insetsx`, `com.benasher44:uuid` and `dev.chrisbanes` window size class libraries, replaced by the Compose Multiplatform and Kotlin standard library equivalents.

- The iOS simulator build for Intel Macs (`iosX64`)
- The download button on expansions, which did nothing
- The switch "Only show cards in collection" in the deck builder, which did nothing

### Fixed

- A Japanese card with prices in yen and in dollars counts once in the value of a deck or booster pack, in yen. An English card counts in dollars. Card detail shows both prices, with the card's own currency first.
- A deck whose only Basic Pokémon are babies no longer counts as having none, and a Pokémon with no subtypes is reported as not checked. Names that differ only in case, such as "Ho-Oh" and "Ho-oh", count together towards the copy limit.
- The booster pack list and picker, the collection editor, the deck picker and the deck and booster pack builders say when something could not be read, and offer to try again. The deck picker no longer looks as if there were no decks.
- [Desktop] Credits are no longer spent without being asked: when the day's credit count starts again, screens that waited for it now wait for a tap, and swiping through the cards of a deck, a booster pack or your favorites shows "Prices not loaded." with the cost instead of fetching the prices of every card. The card that you open still loads its prices.
- A price request goes on when you leave the screen, so one tap never sends it twice
- [Desktop] Refreshing old cards fetches every downloaded page again, says what all of them cost, and keeps each page until its new one is there. Before, "Refresh · 1 credit" on a long search removed the later pages, and scrolling to them cost more.
- [Desktop] A refresh of cards or expansions that fails says so next to the button
- [Desktop] Importing a deck text says about, or at least, how many credits it costs, on the Import button and on Retry, when cards or the list of expansions have to be fetched
- Where a price or a value cannot be fetched, the message speaks of prices instead of browsing cards
- Dialogs, sheets, menus and bars have the neutral colours of the app's theme, not the purple ones that Material has by default
- Card detail says when a card was not found on Scrydex. Before, it said that the prices could not be loaded and to check the connection.
- At today's credit limit, the message no longer says to raise it in Settings where Settings has no page for it
- Favorites can be opened from Expansions while the expansions load or after they failed to
- An expansion, its cards or the list of expansions that fail to load can be loaded again with a Retry button. Before, an expansion kept loading forever.
- On Android, going back while editing the collection of an expansion leaves the editing mode first
- The booster pack list no longer calls a pack without a name, or its buttons, a deck. The buttons for a new deck or pack and for adding cards to a pack, and the way back from picking cards have names for screen readers, and the deck builder's warning icon no longer says that a deck has problems when its cards are only unchecked.
- A new booster pack no longer stays on the loading screen, and shows changes to it at once. A list, picker or pack that cannot be loaded says so.
- The Import button of the text importer is no longer covered by the on-screen keyboard and has a name for screen readers, and the example in its instructions starts on its own line
- Exporting a deck with a name of one or two letters as an image no longer fails on Android
- [Android] The status and navigation bar icons stay readable when the app's theme differs from the system's
- Text on the Import Text screen and dropdown menu headers is readable in dark theme
- The Android app no longer crashes on the first successful API response
- The iOS app no longer crashes at launch
- The desktop app keeps its data between launches, in a database in the application-data directory
- The desktop app no longer crashes when opening Browse
- The query that removes a card from a booster pack deleted from the deck cards table instead.
- HP, retreat cost, attack cost and attack damage filters no longer corrupt the card search query
- Card details show an error instead of loading forever when similar cards or evolutions fail to load
- Expansions, Browse and the newest expansion no longer fail when pokemontcg.io omits or garbles a field. A card or expansion that still cannot be read is skipped instead of failing the whole list.
- On Android, Back closes the Browse filter instead of leaving the screen
- On Android, Back closes the filter on an expansion instead of leaving the screen
- The app no longer crashes when a pokemontcg.io request fails. Saved cards and expansions are shown if there are any, the Expansions list shows an error instead of loading forever, and Browse retries filter options that failed to load the next time the filter is opened.
- The id of the user session is saved before the app first uses it, so closing the app during its first run cannot leave decks and settings under an id that is forgotten.
- A list or search that returns older prices for a card no longer replaces newer prices that are already stored.

### Other Notes & Contributions


## [2.0.0] - 2023-10-01

### Changed

- Everything. _TBD_
