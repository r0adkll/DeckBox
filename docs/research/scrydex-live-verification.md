# Scrydex live verification

The answers of the live Scrydex API to the questions that the designs left open (#425). Measured on **2027-01-02, 02:20 to 02:27 UTC**, in a second round of 11 requests at 03:14 UTC, and in a third round of one request at 17:41 UTC, with `scripts/scrydex-spike`.

**No sample responses are in this repository.** The maintainer keeps the recordings outside it until Scrydex confirms in writing that sample responses may be published (question 11 of the email to Scrydex). The "Recording" columns below name the samples that `scripts/scrydex-spike/fixtures.py` cuts from those recordings, so they cannot be opened from here. #428 also needs three cards from the recordings: `sv5a_ja-53`, `swsh12a_ja-15` and `clv-33`. All three were recorded with `select`, so they have only some of their fields and no prices.

**Credits spent: 93** (81 in the first round, 11 in the second, 1 in the third), by the sum of the `x-credits-cost` headers. The usage endpoint said 0 before the first round and 92 after the second. It was not read again after the third, whose answer had `x-credits-remaining: 4907` of 5,000. The spike's own ledger says 101, because it counts the free requests as 1 too. 101 requests were sent. The limit was 100, and was raised to 101 for the third round. It is used up again, so the script sends nothing more.

**Plan.** The usage endpoint reports 5,000 allocated credits and $0.006 per overage credit, which is Starter on the pricing page. It reports `credit_cap: 5000`. The docs do not define that field. Whether an overage cap is set (#424) is **not confirmed by the maintainer**, so nothing here relies on one.

**How to read this.** Facts about values come from a sample, in the first round: 2,338 of about 48,600 Pokémon cards and about 100 cards of each other game, One Piece 211. "None seen" means none in that sample.

## The main findings

1. **Failed requests are charged.** A 400, a 404 and a 500 cost 1 credit each, and so does a page past the end. A 401 and the usage endpoint are free.
2. **`q=id:(a OR b)` fails with a 500** (sent once, not repeated). `q=id:a OR id:b` works, with 100 ids in two languages in one request, for 1 credit.
3. **A Japanese card has near-mint prices in two currencies**, JPY and USD, on the same variant. The designs and the code expect one near-mint row.
4. **Starter returns neither graded prices nor trends.** The FAQ is right and the pricing page is not.
5. **Babies have the subtype `Baby` and not `Basic`.**
6. **`legalities` exists, but cannot be searched, calls basic Energy "Not Legal" in Standard, and showed no ban.**
7. **Japanese cards can be searched in English**, by name and by every filter tried.
8. **A range on attack damage compares text, not numbers**, and a negated range finds nothing.
9. **Sorting by price does not work.**
10. **A card's id is not always expansion and number.** Old Japanese expansions give the Pokédex number as `number`, so it is not unique there, and some cards have no number.
11. **`!field:"x"` is exact, also in letter case**, and works on lists such as `subtypes`.
12. **A search can leave out Pocket** with `-expansion.is_online_only:true`, also beside another clause and an `orderBy`.
13. **A value with a `"` cannot be sent with a backslash before it:** that is a 400, and costs a credit. `\*` does not find a literal asterisk.

## Design 0002, Appendix C

| # | Request | Answer | Recording | Effect |
|---|---|---|---|---|
| 1 | `/pokemon/v1/en/expansions/sv3/cards?include=prices&page_size=100`, and the usage endpoint before and after | **Answered.** 1 credit for 100 cards with prices (370 kB, 1.3 s). 400, 404 and 500: 1 each. A page past the end: 1. Usage endpoint: 0. 401: 0. Every charged answer says so in `x-credits-cost`, and has `x-credits-remaining`. Usage was up to date within a second, not after 20 to 30 minutes | `expansion-cards-priced`, `errors/*` | The ledger can count real costs. Failed requests must be counted |
| 2 | The priced pages of all six games | **Answered.** No graded row and no `trends` in 4,813 price rows. Every row is `type: raw` and has `grade` and `company` as null | all priced ones | Raw only on Starter, as assumed |
| 3 | none | **Not answerable.** The minimum cap is only in the dashboard. `403 CREDIT_CAP_HIT` was not provoked | none | Still open |
| 4 | The expansion lists and the card totals | **Answered.** See "Counts" below | `expansions` | Appendix A's figures change |
| 5 | The first and last page by release date (see "Second round"), and `/pokemon/v1/en/cards?page=150`, `/pokemon/v1/ja/cards?page=100` and `?page=225`, with prices | **Answered.** Allowed: full pages for 1 credit each, about as fast as the first page | `ja/almost-no-data` (page 225) | Whole-language paging works: 487 pages instead of 742 |
| 6 | none | **Not answerable.** Webhooks are set up in the dashboard | none | Question 9 to Scrydex stays |
| 7 | `/pokemon/v1/en/cards/sv3-125`, `/pokemon/v1/cards/base1-4` and the same card in a search; 100 cards by id against their expansion pages | **Answered.** The same fields. 100 cards were equal in both lists. For `base1-4` two market prices differed slightly between two requests minutes apart (178.61 and 180.48), so answers come from caches of different age | `card-base1-4` | One fetch fills both, as designed |
| 8 | Any list; the four errors | **Answered.** `page`, `page_size`, `count`, `total_count`. With `casing=camel` both the paging keys and the fields are camelCase, on search too. Error bodies: `{"error": "<text or code>", "message"?, "_cache_metadata"}`, but a 401 is `{"error": {"message", "code"}}` | `camel-case`, `errors/*` | `error` is a string or an object |
| 9 | `/onepiece/v1/ja/cards`, and the lists of five games | **Answered.** The path is accepted but finds nothing. All cards and expansions read of the five games are English (Magic: 100 of 827 expansions). So whether an id is shared by two languages cannot be seen | the other games | `languages = [en]` stays |
| 10 | Four full Japanese pages, and 422 more cards in searches | **Answered.** See "Translations" below | `ja/*` | The fallback table can be small |
| 11 | `q=id:(sve-1 OR …)`, `q=id:sve-1 OR id:sve-2 …`, and the same with 100 ids | **Answered.** The first is a 500. The second works, also for 100 ids and English and Japanese mixed on the path without a language (1,428 characters, 2.8 s). No limit was reached; more than 100 would need a second page | `errors/500-grouped-ids`, `basic-energies` | The request form changes. No fallback needed |
| 12 | `orderBy=-hp`, `hp`, `-expansion.release_date,expansion_sort_order`, `-variants.prices.market`; `hp:[300 TO *]`, `attacks.damage:[200 TO *]` | **Answered.** `-` works, several keys work, a nested key works. `hp` is sorted and compared as a number. Cards with no value come first ascending and last descending. Sorting by price is accepted, but the order is not by price. Damage is compared as text: 87 of the first 100 hits had no attack of 200 | none | No price sort. No damage range in direct mode |
| 13 | `/account/v1/usage` | **Answered.** Neither spelling in the docs: `total_credits_consumed`, `credits_remaining`, `allocated_credits`, `overage_credits_consumed`, `credit_cap`, under `data`. `period_start` and `period_end` are ISO 8601 date-times in UTC with milliseconds (`9999-99-99T99:99:99.999Z`, with each digit shown as 9); `daily_usage[].date` is a date only (`9999-99-99`). **`credits_remaining` agrees with `x-credits-remaining`** of the request before it, in all four reads that followed a charged request (4999, 4997, 4919, 4908). The usage answer itself has no `x-credits-remaining` | `account/usage` | |
| 14 | none | **Open.** Needs the server's database | none | |
| 15 | The recorded pages | **Partly answered.** A page of 100 cards with prices is 330 to 390 kB and about 30 kB with gzip, so the raw pages of both Pokémon languages are about 15 to 22 MB. Mapped cards and snapshots need the server | none | Open for the rest |
| 16, 17 | none | **Open.** Need hosting and a released app | none | |
| 18 | `evolves_from:*HARMELE*`; `"*rk Charme*"` with quotes; `*rk\ Charme*`; `name:"*r. mim*"`; `name:*\**` | **Answered.** Wildcards work at both ends, in any case. A value with spaces works only in quotes. A backslash before the space finds nothing. `\*` does not find a literal asterisk, with or without quotes: see "Second round" | none | Always quote |
| 19 | Searches that exclude or name values | **Answered** as far as the sample goes. See "Subtypes and rarities" below | none | #523 |

Kept for design 0001: see the next table. Images: small 245 × 342, medium 367 × 512, large 733 × 1024, as PNG when the request names no format (`sv3-1`, fetched without the key, free).

## Design 0001, "To verify with a live Scrydex key"

| # | Answer | Recording | Effect |
|---|---|---|---|
| 1 | **Answered.** See "Legality" below. Pokémon: a list of `{format, status}`. Lorcana: the same. Magic: a list of `{format, legality}`. Gundam, One Piece, Riftbound: none | any card | The wire type keeps its map. The mapper builds it |
| 2 | **Answered.** All snake_case, also the paging keys. See C8 | | The docs' `pageSize` is wrong |
| 3 | **Not answerable.** Only English data was found. See C9 | | The language stays in the key |
| 4 | **Answered.** Coverage: see "Translations". English values match Japanese cards in the plain fields: `name:charizard`, `types:Fire`, `subtypes:"Stage 2"`, `rarity:"Double Rare"`, `evolves_from:Charmeleon` on `/ja/cards`. The printed name matches too. `translation.en.*` finds nothing. Currency of graded prices: **not answerable** on Starter | | Direct mode renders one query for both languages |
| 5 | **Answered.** C11 | | |
| 6 | **Answered.** `/gundam/v1/expansions` works: 28 expansions | `gundam/expansions` | |
| 7 | **Answered.** `/expansions/PRB01/cards` and `q=printings:PRB01` both find 111 cards, most of them from other expansions. Each variant has a `printings` list with the expansion it came from. `expansion.total` counts only the cards that are new in it (1 for PRB01); `total_unique_variants` is 309 | `onepiece/reprints` | No override is needed for One Piece |
| 8 | **Answered for the sample.** An open list, as assumed: 41 kinds in Pokémon, such as `armarougeStamp31` and `magnusPedersen`, and 74 in One Piece. One name ends with a space (`playPokemonStampHolofoil `) | `basic-energies` | Keep the name as received: it is a key |
| 9 | **Answered.** `hp` is a string or null, always digits. `converted_retreat_cost` is a number or null, not a string. Damage: a string or null, such as `90×`, `60+`, `50x`. Gundam `+2`, One Piece counter `+1000`. Riftbound's stats are numbers | `expansion-cards-priced` | Accept a number or a string for every stat |
| 10 | **Answered.** C12 | | |
| 11 | **Answered.** Lorcana has `ink_types`, `inkwell` and `cost`, and `artists` as a list; no `ink_type`. Gundam has `block`, `source_title`, `origin`. Magic has no `border_color` on any of 200 variants. One Piece has `life` and `counter`. Riftbound has `energy`, `might`, `power`, `domains` | the other games | For Phase 4 |
| 12 | **Answered.** 100 for every game. 250 is accepted and cut to 100, also for expansions | | |
| 13 | **Answered.** NM, LP, MP, HP, DM. No grading company, since Starter has no graded rows | | |
| 14 | **Answered.** Names, attacks and abilities always lined up. `rules` differed in length on 5 of 76 cards, because one English rule holds two printed ones. A missing attack text is `""` or null, in the same way in both languages; a missing list is null | `ja/expansion-cards-priced` | |
| 15 | **Answered.** `abilities`, `rules`, `flavor_text`, `resistances` and `evolves_from` exist. No card in the sample had an `ancient_trait`, and the field was not sent | | |
| 16 | **Answered for the sample.** None for name, supertype, subtypes, types, weaknesses, resistances, retreat cost and rarity. One for evolves from (`ecard5_ja-89`) | | |
| 17 | **Answered.** Both. The expansion in a card has `code`, `series`, `logo` and `symbol`, and for Japanese cards `translation.en.name` | | The mapper can fill `code` and `nameEn` |
| 18 | **Not answerable.** No trends on Starter | | |
| 19 | **Answered.** Every variant had `prices`, empty when there are none | `card-base1-4` | An absent list is still to be read as empty |

## Design 0004, Appendix E

| # | Answer | Effect |
|---|---|---|
| 1 | **Answered.** No documented order, but the same one in every answer for a card. Mostly `normal` before `reverseHolofoil`, and stamps and jumbo cards last. Lorcana puts `coldFoil` before `normal`, and `base1-4` starts with its rarest variant | The first variant is not always the common one |
| 2 | **Not answerable.** None of the 4,813 rows had a flag | |
| 3 | **Answered for the sample.** No row lacked `market`. 99 of 3,254 Pokémon rows lacked `low` | |
| 4 | **Answered: no.** 248 of the 300 Japanese variants with prices have a near-mint row in JPY and another in USD. Their other conditions are in USD only. JPY came first each time | See "Changes the designs need" |
| 5 | **Answered.** 1 credit for up to 100 different cards, whatever their expansions and languages | |
| 6 | **Answered.** No graded rows, no trends, no price sort | |

Rows also have `high`, `mid` (only on JPY rows) and `source_currency`. Variants also have `origin` and `marketplaces`, with a TCGplayer product id and a purchase link through scrydex.com.

**Many Japanese prices are exactly ¥50.** Of the 300 Japanese variants with prices, 126 have a near-mint JPY row with ¥50 as `low`, `mid`, `high` and `market`. No JPY price was lower.

| Request | Priced variants | At ¥50 |
|---|---|---|
| `/pokemon/v1/ja/expansions/sv3_ja/cards?include=prices&page_size=100` | 100 | 87 |
| `/pokemon/v1/ja/cards?include=prices&page_size=100` (all `m7_ja`) | 100 | 39 |
| `/pokemon/v1/ja/cards?page=100&include=prices&page_size=100` (`swshp_ja` promos, lowest ¥100) | 100 | 0 |

All 126 also have a near-mint USD row, with a `market` of $0.06 to $0.76 and a median of $0.175. So ¥50 looks like a lowest price at the source and not a measured value. That is an inference: nothing in the answers says so.

**Price rows per page.** One row is one condition in one currency of one variant. One page each:

| Request | Cards | Variants | Price rows | Most on one card |
|---|---|---|---|---|
| `/pokemon/v1/en/expansions/sv3/cards?include=prices&page_size=100` | 100 | 215 | 752 | 16 |
| `/pokemon/v1/en/cards?page=150&include=prices&page_size=100` | 100 | 189 | 839 | 25 |
| `/pokemon/v1/ja/expansions/sv3_ja/cards?include=prices&page_size=100` | 100 | 100 | 328 | 5 |
| `/pokemon/v1/ja/cards?include=prices&page_size=100` | 100 | 100 | 270 | 4 |
| `/pokemon/v1/ja/cards?page=100&include=prices&page_size=100` | 100 | 100 | 205 | 6 |
| `/pokemon/v1/ja/cards?page=225&include=prices&page_size=100` (`miscp_ja`) | 100 | 195 | 0 | 0 |

So about 750 to 840 rows for an English page and 0 to 330 for a Japanese one, from two and four pages: enough for an estimate, not for an average.

## Design 0005, Appendix J, item 6

| Question | Answer |
|---|---|
| Cost of the usage endpoint | 0 credits |
| Field names | C13 |
| A wrong key | `401`. The spike's own scrubbing removed the body, but it has the same 72 bytes as the next one |
| A wrong team id | `401`, the same. A wrong key and a wrong team id cannot be told apart |
| No key at all, on card search | `401 {"error": {"message": "Invalid credentials", "code": "INVALID_CREDENTIALS"}}`. The docs say such a request would proceed |
| A valid key whose plan lacks a game | **Not answerable.** This plan can read all six games |

## Design 0006 and the additions to #425

| Item | Answer | Recording |
|---|---|---|
| `sve-1` to `sve-8` | **Answered.** All exist, in the assumed order of types, as "Basic Grass Energy" and so on, `Energy` with subtype `Basic`. One request finds all eight. `types` is empty | `basic-energies` |
| Series names | **Answered.** Every expansion has one, in English in both languages. Both have one named "Other" (English 23, Japanese 10) | `expansions` |
| Language tags | **Answered.** `language: "Japanese"`, `language_code: "JA"`. Every Japanese expansion has an id ending in `_ja` and an English name; no English id has the suffix | `ja/expansions` |
| Baby Pokémon | **Answered.** All 20 have `["Baby"]` alone | `babies` |
| Free retreat | **Answered.** Mostly null, sometimes 0. English cards of `sv3`: null. Japanese cards of `sv3_ja`: 0. `[* TO 1]` finds the cards with 0 and not those with null, and no query tried finds the others, `-converted_retreat_cost:*` included | `expansion-cards-priced`, `camel-case` |
| A single-card answer with an unpriced variant (#428) | **Answered.** The list is there and empty | `card-base1-4` |
| Card ids in deck text (`DecklistIds.kt`) | **Confirmed for English and for Japanese cards from about 2002 on; wrong for older Japanese ones.** 1,183 of 1,191 cards with a number have the id `<expansion>-<number>`, and numbers such as `TG03`, `SWSH066` and `10a` are part of it. The eight others: two in Celebrations' Classic Collection (`cel25c-20_A`, `cel25c-4_A`), and six Charizards in old Japanese expansions, such as `base1_ja-21`, `base4_ja-17`, `gym2_ja-32` and `neo4_ja-25`. Those all have `number: "6"`, the Pokédex number, and an id that ends in `expansion_sort_order` (but `topsun_ja-6pr`). Only one or two cards of each such expansion were seen. Some Pocket cards and old promos have no number | `babies`, `pocket-cards`, `ja/number-is-pokedex` |

Series in English: Base, Black & White, Diamond & Pearl, E-Card, EX, Gym, HeartGold & SoulSilver, Mega Evolution, Neo, NP, Other, Platinum, Pokémon TCG Pocket, POP, Scarlet & Violet, Sun & Moon, Sword & Shield, XY. In Japanese: ADV, Black & White, Diamond & Pearl, E-Card, Gym, LEGEND, Mega Evolution, Neo, Original, Other, PCG, Platinum, Scarlet & Violet, Sun & Moon, Sword & Shield, Vending, VS, Web, XY.

Expansion codes are not unique. In English 45 of 229 expansions have none, and nine codes are shared, mostly by an expansion and its gallery subset (`CRZ`, `SIT`, `LOR`, `ASR`, `BRS`, `SHF`, `CEL`, `30C`), but also by two unrelated ones (`B2`: Base Set 2 and a Pocket expansion). In Japanese 57 of 239 have none, and 14 are shared.

### Counts

| | Cards | Expansions | Pages by expansion | Pages by language |
|---|---|---|---|---|
| Pokémon, English | 26,027 | 229 | 408 | 261 |
| of which Pocket, online only | about 4,450 | 26 | 63 | |
| Pokémon, Japanese | 22,541 | 239 | 334 | 226 |
| Magic | 107,102 | 827 | not read | 1,072 |
| Lorcana | 3,463 | 27 | 55 | 35 |
| One Piece | 3,096 | 62 | 81 or more, with reprints | 31 |
| Gundam | 1,151 | 28 | 34 | 12 |
| Riftbound | 1,406 | 6 | 17 | 15 |

Design 0002 assumed 280 pages for each Pokémon language. The expansion list is 3 pages for each.

**Recent pages: 10 on 2027-01-02, not 60.** These are the pages of the expansions released in the last 90 days, from 2026-10-04. Design 0002 wants them refreshed daily. Sample: all 229 English and 239 Japanese expansions, from `/pokemon/v1/en/expansions?page_size=100` and `/pokemon/v1/ja/expansions?page_size=100`, pages 1 to 3 of each. An expansion's pages are its `total` ÷ 100, rounded up.

| `release_date` | Expansion | Cards | Pages |
|---|---|---|---|
| 2026-11-27 | `m7_ja` | 114 | 2 |
| 2026-11-13 | `mg_ja` | 38 | 1 |
| 2026-11-06 | `me6` | 141 | 2 |
| 2026-11-03 | `mcd26` | 15 | 1 |
| 2026-10-29 | `tcgp-C1`, online only | 217 | 3 |
| 2026-10-29 | `tcgp-PC`, online only | 13 | 1 |

That day is a quiet one. The same sum for each of the 730 days of 2025 and 2026, from the same lists:

| | Average | Least | Most | On 2027-01-02 |
|---|---|---|---|---|
| English and Japanese | 17.5 | 9 | 32 | 10 |
| The same without online-only expansions | 10.3 | 4 | 21 | 6 |
| English only | 11.4 | 4 | 18 | 7 |

The sizes are today's, so the figures for past days are right only if an expansion was listed in full from its release.

### Translations

822 Japanese cards, 400 of them complete. None lacked `translation.en`.

| Field | Cards with it | Not translated | Other length |
|---|---|---|---|
| name | 822 | 0 | |
| supertype, subtypes, types, rarity, weaknesses, resistances, retreat cost | 58 to 724 | 0 | 0 |
| attacks and abilities, with names and texts | 249, 44 | 0 | 0 |
| rules | 76 | 1 | 5 |
| evolves from | 231 | 1 | 0 |
| flavour text | 208 | 131 | |

- **Flavour text depends on age.** All of the newest expansion had it, none of `sv3_ja` or the Sword & Shield promos.
- **Old promos have almost no data.** The last page, all from `miscp_ja`, has a name, a supertype and a rarity, and no HP, subtypes, attacks or prices. Nothing is untranslated there, because nothing is there.
- **One printed value can have two English ones:** `メガ` is `MEGA` or `Mega`, `ex` is `EX` or `ex`, and `シークレットレア` is `Rare Secret` or `Secret Rare`.
- **Printed texts are not clean.** One has `&amp;`, and one has the word "Electric" where the card has a symbol.
- The translated `damage` is `""` where the printed one is null.

### Legality

- **Formats:** `Standard`, `Expanded`, `Unlimited`, `Gym Leader Challenge`, on all 739 complete cards. **Values:** `Legal` and `Not Legal`. Magic has `Banned` once in the sample.
- **Basic Energy is `Not Legal` in Standard**, all eight of `sve-1` to `sve-8`, although it has no regulation mark and may always be used.
- **No ban shows.** Lysandre's Trump Card, Forest of Giant Plants, Hex Maniac and Archeops have all been banned in Expanded. All are `Legal` there. Today's official list could not be read by the spike (pokemon.com refuses automated requests), so check it before calling this an error.
- **The languages differ.** A card with mark G is `Not Legal` in Standard in English and `Legal` in Japanese. Old Japanese promos are `Legal` in Standard and `Not Legal` in Expanded, which cannot be right.
- **Not searchable.** `legalities.standard:banned`, the docs' own example, finds nothing. Nor do `legalities.standard:legal` and `legalities.status:Banned`.

### Subtypes and rarities

For #523. All 42 bundled subtypes exist. Missing from the list: `Delta Species` and `Tool` (Pocket), and on Japanese cards `Mega` and `Z`.

Bundled rarities that no card had: `MEGA_ATTACK_RARE` (Scrydex says `Mega Attack Rare`), `Rare Holo ex` and `Rare Shining`. They were asked for by name, but more cards matched than fit on the page (436), so the last two are likely and not certain to be absent. Missing from the list: `Mega Attack Rare`, `RGB Rare`, and for Pocket `1 Diamond` to `4 Diamond`, `1 Star` to `3 Star` and `Crown`. Japanese cards add `ACE SPEC`, `Art Rare`, `Character Rare`, `Mega Ultra Rare`, `Rare Holo ☆`, `Secret Rare`, `Shiny Super Rare`, `Special Art Rare`, `Super Rare`, `Triple Rare`, and the text `None`. Many promos have no rarity.

A card with an unlisted subtype beside a common one would not have been found.

**Japanese basic Energy has no subtype.** `/pokemon/v1/ja/cards?include=prices&page_size=100` with `page=100` and `page=225` returned 30 Energy cards, 19 from `swshp_ja` and 11 from `miscp_ja`. 29 have empty `subtypes`, in the translation too. 28 of those are basic Energy by their printed name, which starts with `基本` (18 and 10). The 29th is `悪エネルギー`, "Stamped Darkness Energy". The only one with a subtype is a Special Energy, `swshp_ja-49`. The English names do not say "Basic" either: they read "Darkness Energy". The English `sve-1` to `sve-8` do have `Basic`. All 30 are promos, so basic Energy from ordinary Japanese expansions is not covered.

27 of the 29 Pokémon on that page 225 have no subtypes either. None of the 249 Pokémon on the other three full Japanese pages lacks them.

### How `q` behaves

| Form | Result |
|---|---|
| `name:*char*`, `name:*ザード*` | Substring, in any case |
| `name:"*r. mim*"` | Substring with a space |
| `!name:"Mr. Mime"` | Exact: 27 cards, all of that name |
| `rarity:"Rare"` | Any value that **contains** "Rare", so also "Shiny Rare" |
| `rarity:"Rare BREAK" OR rarity:"Rare Holo ex" OR …` | Any case: finds `Rare Holo EX`. See below |
| `(types:Fire OR types:Water) (subtypes:"Stage 2" OR subtypes:ex)` | Works |
| `field:(a OR b)` | 500 (tried on `id`) |
| `-evolves_from:*char*` | Works, and keeps cards with no value |
| `-converted_retreat_cost:[1 TO 9]` | Finds nothing |
| `-!rarity:"Common"` | 400 |
| `!rarity:"Rare"`, `!subtypes:"ex"` | Exact, in the case given. On a list, one entry has to match |
| `name:"char*"` | The start of **any word** of the name |
| `name:"*hariz*"` on `/ja/cards` | Part of an English word finds Japanese cards |
| `-expansion.is_online_only:true` | Right: no Pocket cards. Accepted beside another clause and an `orderBy` |
| `!expansion.id:"sv3"` | Exact: `!` works on a nested field |
| `-converted_retreat_cost:*` | Leaves nothing out |
| `name:"*\"Gang\"*"` | 400 |
| `name:"*\**"`, `name:"*\\*"` | Accepted, finds nothing |
| `attacks.converted_energy_cost:[5 TO *]` | Right: any attack |
| `attacks.damage:[200 TO *]` | Wrong: compared as text |

**A choice clause ignores letter case.** `/pokemon/v1/en/cards?q=rarity:"Rare BREAK" OR rarity:"Rare ACE" OR rarity:"Rare Holo LV.X" OR rarity:"Rare Holo ex" OR rarity:"Rare Shining" OR rarity:"MEGA_ATTACK_RARE"&page_size=100&orderBy=rarity` (also with a `select`) matched 436 cards. Of the 100 on the page read, 59 are `Rare Holo EX`, 28 `Rare BREAK` and 13 `Rare ACE`. `Rare Holo EX` was asked for only as "Rare Holo ex". So a clause without `!` cannot tell two rarities apart that differ only in case; `!` can (see "Second round"). Seen in this one request and on `rarity` only; quoted values on other fields were not compared by case.

### Second round

These answer the list "Still to be tried" in Appendix C of design 0002, as amended in #648. One request each, 1 credit each, `page_size=100`. The last column is the number on that list, with the item of Appendix C.

| Request | Answer | Sample | Item |
|---|---|---|---|
| `/pokemon/v1/en/cards?q=!rarity:"Rare" expansion.id:sv3` | **Exact.** Only `Rare`. The expansion also has `Double Rare`, and none came | All 10 hits. The first 100 cards of `sv3` have 7 `Rare` and 9 `Double Rare` | 1 (C19) |
| `/pokemon/v1/en/cards?q=!subtypes:"ex" (expansion.id:bw10 OR expansion.id:sv3)&orderBy=expansion.release_date` | **Exact, and `ex` is not `EX`.** Every hit is from `sv3` and has `ex` among its subtypes, beside `Stage 2` or `Tera`. None is from `bw10`, which has cards with `EX` | All 34 hits. Six `EX` cards of `bw10` are known from the first round | 2 (C19) |
| `/pokemon/v1/ja/cards?q=name:"*hariz*"` | **Yes.** Part of an English word finds Japanese cards | All 98 hits are Charizards, as many as `name:charizard` found | 3 (C10, C18) |
| `/pokemon/v1/en/cards?q=name:"char*"&orderBy=-name` | **The start of any word**, not of the name: "Dark Charizard", "Energy Charge", "Hard Charm". The designs' `Prefix` match is narrower | 100 of 310 hits | 4 (C18) |
| `/pokemon/v1/en/cards?q=supertype:"Pokémon" -converted_retreat_cost:*` | **No.** Accepted, but cards with a cost come too | 100 of 22,058 hits: 94 have a cost, 6 have none | 5 (C12) |
| `/pokemon/v1/en/cards?q=-expansion.is_online_only:true` | **Yes.** 21,580 cards are left of 26,027, exactly the sum of `total` over the 203 expansions that are not online only | `total_count`, and 100 cards, all of `me6` | 6 (Q3 of design 0001) |
| `/onepiece/v1/cards?q=name:"*\"Gang\"*"` | **400 `bad_query`**, charged. A backslash does not escape a quotation mark. Same error shape as before | One request. `Capone"Gang"Bege` exists, so a working form would have found it | 7 (C18) |
| `/pokemon/v1/ja/cards?q=name:"*\**"` | **0 hits.** `\*` in quotes does not find an asterisk. It is not read as a wildcard either, or it would find everything | One request. `ecard1_ja-103` is `リザードン*キラ`, so a working form would have found it | added (C18) |
| `/pokemon/v1/en/cards?q=name:"*\\*"` (two backslashes) | **Accepted, 0 hits.** No card with a backslash in its name is known, so this shows only that it is not an error | One request | added (C18) |
| `/pokemon/v1/en/cards?orderBy=expansion.release_date,expansion_sort_order`, `page=1` | **Sorted by both keys.** Expansions of the same day are mixed: `base1-1`, `miscp-1`, `base1-2` | 100 cards, 1999-01-09 | 8 (C5) |
| The same, `page=261` | **The last page is reachable** and holds the newest cards: `me6-115` to `me6-141` | 27 cards. 260 full pages and 27 are the 26,027 of `total_count` | 8 (C5) |

What follows from it:

- **Choices can be exact** with `!field:"x"`. Without `!`, a clause finds longer values and other letter case.
- **Hiding Pocket costs nothing extra in direct mode.** In a sync by language it leaves 216 English pages of 261, if the clause works together with that `orderBy`. The third round shows that it works with `orderBy=expansion_sort_order`. It was not tried with `expansion.release_date`.
- **Do not send a `"`.** No form that works was found. Replacing it with a wildcard (`name:"*Capone*Gang*"`) is likely to work, since wildcards work at both ends, but one in the middle of a value was not tried. A literal `*` and a backslash cannot be searched for, though they cause no error in the forms above. A single backslash right before the closing quotation mark was not tried and may be a 400, so remove backslashes too.
- **The order by release date has ties.** In English, 70 of 229 expansions share their date with another, and two cards can have the same date and sort order. Nothing shows that ties keep their order between requests. A third key such as `id` would settle it, and was not tried.

Not tried: the alternative to item 6, by series name, because the first form works.

### Third round

One request, 1 credit. It combines forms that the query renderer (#429) writes and that had not been measured. Every search depends on the Pocket clause.

`/pokemon/v1/en/cards?q=!expansion.id:"sv3" -expansion.is_online_only:true&orderBy=expansion_sort_order&page_size=100&select=id,name,number,expansion`

| Question | Answer | Sample |
|---|---|---|
| Does the Pocket clause work beside another clause? | **Yes.** Status 200, and the cards are those of `sv3` | 100 of 230 hits |
| Is `!` exact on the nested field `expansion.id`? | **Yes.** Every card is from `sv3`, none from `sv3pt5`. `total_count` is 230, the same as for `/expansions/sv3/cards` and as the expansion's `total`. `sv3pt5` has 207 cards, so they are not among the hits | `total_count`, and 100 cards |
| Is `expansion_sort_order` accepted as the only sort key? | **Yes.** The cards came in ascending order, `sv3-1` to `sv3-100` | 100 cards, against their `expansion_sort_order` from the first round |
| What did it cost? | `x-credits-cost: 1`, `x-credits-remaining: 4907` | |

What it does not show:

- **That the Pocket clause removes cards in a combined query.** `sv3` has no Pocket cards, so there was nothing to remove. That it removes them was seen in the second round, where it stood alone.
- **That the order comes from `orderBy`.** `/expansions/sv3/cards` gave the same 100 cards in the same order without it.
- **That `!` is needed here.** `expansion.id:sv3` without it was never seen to find another expansion either.

## Research document, open items

Answered above: 2, 3, 5 (expansions for Gundam; `sealed` was not tried), 6, 7, 9 and 10. Item 1: requests without a key are refused, and no free tier was seen. Item 4: ids match pokemontcg.io's in all cases tried. Item 8, price history, was left out: no design needs it before Phase 5 and it costs 3 credits. Item 11 is a question to Scrydex. No 429 occurred; the headers `x-ratelimit-limit: 100`, `-remaining` and `-reset` are on every charged answer.

## Changes the designs need

Nothing below is applied. Each needs the reviewed amendment that `docs/design/README.md` asks for.

| # | Design and section | It says | The API does | Proposed text | Issues |
|---|---|---|---|---|---|
| 1 | 0001 section 3 "Currency"; 0002 "Prices on the wire"; 0004 section 4 and E4 | Japanese cards are priced in JPY. A variant's raw rows are keyed by condition | JPY and USD rows for the same variant and condition | "A variant's raw rows are keyed by condition **and currency**. Japanese cards have a near-mint row in JPY, in USD, or both, and other conditions in USD." **Decision for the maintainer:** which one a total uses. Recommended: the currency of the card's own market (JPY for `ja`, USD for `en`), else the other, never both. Card detail shows both. Today's `nearMint()` takes the first row, which was JPY in the sample | #428, #438, #439, B20, server sync and price tables |
| 2 | 0002 "Direct mode", cards batch; C11 | `q=id:(a OR b ...)`, unverified, with a fallback | That form is a 500; `id:a OR id:b` works for 100 | "`GET /{game}/v1/cards?q=id:a OR id:b ...`, at most 100 ids, languages mixed." Delete the fallback | #427, #429, #431, #500 |
| 3 | 0002 "Direct mode" and "Credit ledger"; 0005 section 4 | Failed requests are counted until shown otherwise. Costs come from a table | Failures other than 401 cost 1. Every charged answer has `x-credits-cost` | "An answer's `x-credits-cost` is what is counted. The table is for estimates, and for an answer without the header. Only a 401 is free." | #427, #431, #500, #446 |
| 4 | 0005 Appendix E and J6 | Checking a key costs 1 credit. Scrydex's figure lags 20 to 30 minutes | It is free, and the figure was current | "Check this key: free." Drop the sentence on the lag, or keep it as the docs' statement. A key check should then not be refused at the daily limit | #496, #500, #501 |
| 5 | 0005 Appendix B, `KeyCheck` | Cases fixed after the spike | 401 for a wrong key, team id or both | Keep the cases. `NotAccepted` reads "Scrydex did not accept this key and team ID", and names neither as the wrong one. `used` is `total_credits_consumed`, `total` is `allocated_credits` | #496, #501 |
| 6 | 0001 section 9, `BasicRule` | A Basic has the subtype `Basic` | Babies have only `Baby` | "A Pokémon counts as a Basic if its subtypes have `Basic` or `Baby`." A Pokémon with no subtypes at all is unchecked | `BasicRule`, #428 |
| 7 | 0006 section 3 (format legality); 0001 section 9 | `hasLegalityData` is false until known | `{format, status}` with capital format names. Basic Energy "Not Legal", no bans, languages differ | "The mapper turns the list into the map and lower-cases the format name, so it matches `DeckFormat.id`. Basic Energy is legal in every format, whatever its status. A `Not Legal` from Scrydex counts; a `Legal` does not rule out a ban, and the check sheet says so." **Decision for the maintainer:** whether that is good enough, or a bundled ban list is needed, and whether a Japanese card uses its English print's status | #565, #428, #484 |
| 8 | 0002 "Direct mode differs", Japanese names; 0006 section 2 "Search" | Direct mode matches the printed name only | English and printed values both match | "As on the backend, a Japanese search matches the printed or the English name, and filters use English values." | #429, #431 |
| 9 | 0002 "Direct mode differs", string ranges and `Not` | Scrydex's own handling | HP, retreat and attack cost: right. Damage: as text. `Not` of a range: finds nothing | "Direct mode does not offer `attackDamage` and rejects it before any request. `Not(Range)` is rendered as the ranges on either side, and so leaves out cards with no value." | #429, #431, #479 |
| 10 | 0002 "Direct mode differs", `Contains` and choices | Unverified | See "How `q` behaves" | "Every value is in quotes. `Contains` is `field:\"*x*\"`. A text that must be exact is `!field:\"x\"`. A choice is `!field:"x"` as well, joined with `OR` for several: without `!` it also finds longer values ("Rare" finds "Shiny Rare") and other letter case. A `"`, `*` or `\` in the user's text is never sent as it is." Several `!` clauses joined with `OR` were not tried. `Prefix` matches the start of any word | #429, #523 |
| 11 | 0002 C12, sort | Price sort only if supported. Nulls unknown | No price sort. Nulls first ascending | "Direct mode does not offer the price sort. Cards with no value come first in an ascending sort." | #429, #431 |
| 12 | 0001 Appendix A; 0002 Appendix F (`number`, `evolvesFrom`, `convertedRetreatCost`) | `number` is never null. Retreat cost is a string | `number` null and `evolves_from` a string on some Pocket cards. `number` is the Pokédex number in old Japanese expansions. Retreat cost is a number, and null on most free-retreat cards | "`evolves_from` is read as a list or a string. `number` is not unique in an expansion: order by `sortOrder`, and never look a card up by it. A missing `number` is taken from the id, after the expansion's id. A Pokémon with HP, an empty `retreat_cost` and no converted cost has a converted cost of 0." In direct mode "at most n" still misses those cards | #427, #428, #429, #479 |
| 13 | 0002 amendment 2, A3; 0001 section 8 | Direct mode leaves `code` and `nameEn` null on a card's expansion | Both are sent | "The mapper fills both from the card. Filling from the stored expansion stays for an expansion without them." | #428 |
| 14 | 0002 Appendix A and "How sync works" | 280 pages per language; 560 for both; 4 usage polls and about 7 list polls a day | 742 by expansion, 487 by language; 0 and 6 | New arithmetic. A day has 150 − 6 = 144 credits for pages. The recent pages are 17.5 a day on average and 32 at most, not 60 (see "Counts"). By expansion, 17 recent pages leave 127 a day for the other 725: 5.7 days a cycle; 32 leave 112 for 710: 6.3 days. **By language, all 487 pages take 3.8 days beside 17 recent ones and 4.3 beside 32.** Page by language. Leaving out Pocket saves 45 pages by language: `-expansion.is_online_only:true` leaves 21,580 cards, 216 pages | Backend sync issues, #446 |
| 15 | 0001, scope of Pokémon | Nothing on Pocket | 26 English expansions are `is_online_only`, with about 4,450 cards, own rarities and the series "Pokémon TCG Pocket" | **Decision for the maintainer:** hide them in browse, search and deck building, or keep them apart. They cannot be used in a real deck. Hiding them in a search is one clause and no extra credit | #428, #523, sync |
| 16 | 0006 amendment 4, A1; `DecklistIds.kt` | `<expansion>-<number>` is provisional | True for English and newer Japanese cards. Wrong for cards such as `cel25c-20_A` and for Japanese expansions before about 2002 | "The form is confirmed for English and for Japanese cards from about 2002. An export writes the part of the id after the expansion's id, and not `number`, so a line always leads back to its card. The importer does the same in reverse." Other tools write the printed number for `cel25c`, so such a line from elsewhere stays not found. An English code can name two expansions: the importer already tries each, and should try the one that is not a subset or online only first | #485, importer |
| 17 | 0002 "Search", bundled options | Provisional lists | See "Subtypes and rarities" | The lists of #523, with Japanese-only rarities decided there. `Mega` is mapped to `MEGA` and `Secret Rare` to `Rare Secret` | #523, #428 |
| 18 | 0002 Appendix F, error shape | Unknown | Two shapes | "`error` is a string, or an object with `code`. Only the status and the code are read." | #427 |
| 19 | 0001 section 4; One Piece's spec | An override may be needed for reprints | `/expansions/{id}/cards` returns them | "No override is needed." | Phase 4 |

**No change:** 0006's energy keys, its "Other" group (which also merges a series of that name, as built), the graded and trends assumptions for Starter, and the order of variants.

### Costs in design 0005 and in `CreditCosts`

- `KEY_CHECK` is 0, not 1. This is the one figure in the cost table of design 0005 and in `CreditCosts` that changes (#500).
- `CARD_BATCH` is 1 as assumed, and one batch can hold cards of both languages.
- The rest is confirmed: 1 credit per page of 100, prices included, and `CARDS_PER_PAGE` is 100 for the expansion list too. "Load or refresh the expansion list" is 3 credits for each language today.
- The table needs one more line: a request that fails usually costs a credit too.

### The ten questions to Scrydex

- **7 (graded prices and trends on Starter): answered by measurement.** They are not returned. Ask only if the pricing page is meant as a promise.
- **8 (costs): answered by measurement.** 1 for 100 cards with prices, 1 for a failed request, 0 for the usage endpoint. It is worth asking whether a 500 is meant to be charged.
- **9 (webhooks): not answered.** Nothing in the API shows it.
- **1 to 6 and 10** are about permission, and measurements do not bear on them.
- **A new question:** may a public repository hold a few sample responses as test fixtures? It is question 11 of the email. Section 4 of the terms forbids to "redistribute" or "mirror" the services without written authorization and names no exception. Until Scrydex says yes in writing, none are published here.
