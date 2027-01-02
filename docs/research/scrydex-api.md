# Scrydex API reference summary

Researched 2026-12-29 from the public documentation at <https://scrydex.com/docs>.

**How to read this.** Everything here comes from Scrydex's docs pages, read through a summarising fetch tool: not raw HTML, and not a live API call. Field lists and example JSON are as the docs show them, but exact wording was not confirmed and no endpoint was tested. Markings:

- **[not found]**: absent from the docs.
- **[inferred]**: a reading of the docs, not something they state.
- **[doc inconsistency]**: the docs contradict themselves; needs a live check.

**Checked against the live API on 2027-01-02:** [`scrydex-live-verification.md`](scrydex-live-verification.md). Where the two differ, that document is right.

Before relying on any detail in a design or in code, check it against a live call. The list of open items is at the end.

The three findings that most affect design:

- **No free tier is listed.** The cheapest plan is $29/month for 5,000 credits, and overage is billed automatically, not blocked.
- **Keys must not ship in client code.** The auth docs say so explicitly.
- **No official pokemontcg.io migration guide exists.** Card and expansion ids appear to carry over (`base1-4`, `xy1-1`, `sm1`), but that is inferred from examples.

## 1. Supported games

Path pattern: `https://api.scrydex.com/<game>/v1/...`

| Game | Slug | Status | Documented resources | Raw prices | Graded prices |
|---|---|---|---|---|---|
| Pokémon | `pokemon` | GA | cards, expansions, sealed, listings, price history, webhooks; EN + JA | yes | yes |
| Lorcana | `lorcana` | GA | cards, expansions, price history, webhooks | yes | yes |
| Magic: The Gathering | `magicthegathering` | GA | cards, expansions, price history, webhooks | yes | "coming soon" |
| Gundam | `gundam` | GA | cards, price history, webhooks | yes | "coming soon" |
| One Piece | `onepiece` | Beta | cards, expansions, sealed, price history, webhooks | yes | "in beta" |
| Riftbound | `riftbound` | Beta | cards, expansions, sealed, price history, webhooks | yes | "coming soon" |

- **Pokémon is the most mature.** It is the only game with listings (sold eBay sales), population reports (PSA, English only), documented Japanese support and language-scoped paths.
- **Gundam has no documented expansions endpoint.** `/docs/gundam/expansions` returns 404; expansion data appears only nested on cards. Whether `GET /gundam/v1/expansions` works is unknown.
- **Listings are Pokémon-only in the docs.** `/docs/magicthegathering/listings` returns 404.
- **Sealed products are not documented for Lorcana, MTG or Gundam.**
- **Vision (image identification)** accepts all six slugs in its `games` parameter.
- **Beta terms.** The terms of service say beta features may be discontinued without notice.

Sources: <https://scrydex.com/docs>, <https://scrydex.com/docs/getting-started/prices>, <https://scrydex.com/docs/getting-started/pop-reports>

## 2. Authentication, base URLs, versioning

Source: <https://scrydex.com/docs/getting-started/authentication>

- **Headers:** `X-Api-Key` and `X-Team-ID` on every call. One page writes `X-API-Key`; HTTP headers are case-insensitive.
- **Prerequisites:** an account, a team (required even for individuals), an API key and a paid plan.
- **Base URL:** `https://api.scrydex.com/<game>/v1/<resource>`. The version segment `v1` comes after the game slug.
- **Other roots:** `https://api.scrydex.com/account/v1/usage` and `https://api.scrydex.com/vision/v1/cards/identify`.
- **HTTPS only.**
- **Unauthenticated requests:** the docs say they "still proceed, but with heavily reduced rate limits". The limits are not quantified; do not rely on this.
- **Key handling:** the docs say not to expose the key "in public places like GitHub or client-side code", and to rotate it in the Account Hub if compromised.
- **Pokémon language scoping:** `/pokemon/v1/en/cards`, `/pokemon/v1/ja/cards`, `/pokemon/v1/en/expansions`, `/pokemon/v1/ja/expansions`. Without a language segment, results are not language-filtered (source: <https://scrydex.com/docs/pokemon/api-reference>).
- **Other games:** no language-scoped paths are documented. **[not found]**

Example from the docs:

```
curl -X GET 'https://api.scrydex.com/pokemon/v1/cards' -H 'X-Api-Key: YOUR_API_KEY' -H 'X-Team-ID: YOUR_TEAM_ID'
```

## 3. Plans, limits and terms

Source: <https://scrydex.com/pricing>

| Plan | Price | Credits per month | Overage per credit |
|---|---|---|---|
| Starter | $29/mo | 5,000 | $0.006 |
| Growth | $99/mo | 50,000 | $0.002 |
| Professional | $399/mo | 250,000 | $0.0016 |
| Enterprise | custom | 1,000,000+ | custom |

- **No feature gating by tier.** All plans list all games, raw prices, graded prices, population reports, price trends, price history and Vision. Enterprise adds custom webhooks, dedicated support, whitelabeling and volume discounts.
- **Webhooks:** which plans include standard webhooks is not stated. **[not found]**
- **Free tier or trial:** none shown on the pricing page or docs. A third-party blog claims one exists; treat that as unverified.
- **Credit costs:** most requests cost 1 credit, price history costs 3, Vision costs 5. Image fetches cost none. The cost of listings is not stated (presumably 1). **[inferred]**
- **Overage:** access is not cut off when credits run out. Overage accrues and is billed at the start of the next cycle. A leaked key or runaway client therefore costs real money.
- **Rate limit:** 100 requests per second for all plans; exceeding it returns HTTP `429`. No rate-limit headers or retry guidance are documented.
- **Usage endpoint:** `GET https://api.scrydex.com/account/v1/usage` returns `total_credits`, `remaining_credits`, `used_credits` and `overage_credit_rate`. Data refreshes every 20–30 minutes. **[doc inconsistency]** the Ruby sample reads `credits_remaining`.
- **Abuse policy:** suspension for abusive volume without payment, or for failed payments.

Sources: <https://scrydex.com/docs/getting-started/api-credits>, <https://scrydex.com/docs/getting-started/rate-limits>

### Terms relevant to a mobile client

- **No explicit requirement for a backend.** The terms do not mention mobile or client apps. The practical case for putting a backend between the apps and Scrydex rests on three things: the auth-page warning against client-side keys, auto-billed overage, and one key shared per team.
- **Resale and proxying.** Section 4 of the terms prohibits reselling or redistributing the services, or using them as a "substitute backend, proxy, or wholesale data source" for a competing product, without written permission. A private backend for our own app is not obviously covered by this, but the wording deserves a read by the maintainer.
- **Caching is encouraged.** Prices: at least 24 hours ("changes at most once per day"). Card and expansion metadata: long-lived. Listings: shorter. A local database is recommended for high traffic.
- **Images.** Use is allowed. Scrydex recommends downloading and self-hosting or caching them, and using its URLs directly only as a fallback. The docs warn: "Never assume the urls -> they generally follow a specific pattern, but that is not guaranteed." Always use the URLs from the payload.
- **Copyright and attribution.** Scrydex claims no ownership of images. Attribution to copyright holders is "recommended". No attribution to Scrydex is required. **[not found]**

Sources: <https://scrydex.com/docs/getting-started/best-practices>, <https://scrydex.com/terms>

## 4. Endpoints

Substitute `<game>` with a slug from section 1.

| Resource | Path | Games documented |
|---|---|---|
| Search cards | `GET /<game>/v1/cards` | all |
| Get a card | `GET /<game>/v1/cards/<id>` | all |
| Cards in an expansion | `GET /<game>/v1/expansions/<id>/cards` | pokemon (example `/expansions/me1/cards`), magicthegathering, onepiece, riftbound; not shown for lorcana or gundam |
| Search expansions | `GET /<game>/v1/expansions` | pokemon, lorcana, magicthegathering, onepiece, riftbound |
| Get an expansion | `GET /<game>/v1/expansions/<id>` | same |
| Search sealed | `GET /<game>/v1/sealed` | pokemon, onepiece, riftbound |
| Get a sealed product | `GET /<game>/v1/sealed/<id>` | same |
| Sealed in an expansion | `GET /<game>/v1/expansions/<id>/sealed` | same |
| Price history | `GET /<game>/v1/cards/<id>/price_history` | all |
| Listings for a card | `GET /pokemon/v1/cards/<id>/listings` | pokemon only |
| Get a listing | `GET /pokemon/v1/listings/<id>` | pokemon only |
| Pokémon language scope | `/pokemon/v1/{en\|ja}/cards`, `/pokemon/v1/{en\|ja}/expansions` | pokemon |
| Vision identify | `POST /vision/v1/cards/identify` | all six via `games` |
| Usage | `GET /account/v1/usage` | account |

For Lorcana and Gundam card search, and One Piece and Riftbound expansion search, the docs show only SDK calls or parameters. The plain `/cards` and `/expansions` paths there are **[inferred]** from the uniform pattern.

### Query parameters for search endpoints

- **`q`:** Lucene-like query string.
- **`page`:** default 1.
- **`page_size`:** default 100, maximum 100. One Piece and Riftbound cards document a maximum of 250.
- **`select`:** comma-separated field list, for example `select=id,name`.
- **`include`:** comma-separated. Documented values are `prices` and `pop_reports` (Pokémon cards only). Omit when not needed.
- **`orderBy`:** comma-separated; a `-` prefix means descending, for example `orderBy=name,-number`. It is used in examples but missing from the parameter tables.
- **`casing`:** `camel` or `snake`. It is documented on the get-by-id endpoints; Lorcana and Gundam state the default is `snake`. Whether it works on search is not stated.
- **Parameter name casing:** both snake and camel are accepted (`page_size` or `pageSize`).

### Response envelope

- Search: `{ "status": "success", "data": [...], "page", "pageSize", "totalCount" }`. `status` appears only in the Pokémon cards example.
- Get by id: `{ "data": { ... } }`.
- Price history and Vision use snake_case paging keys instead: `page`, `page_size`, `count`, `total_count`.
- **[doc inconsistency]** Search paging keys are camelCase while object fields are snake_case. Decode leniently, or pin `casing` and verify against the live API.
- Error body format is **[not found]**.

### `q` syntax

Source: <https://scrydex.com/docs/pokemon/cards> (other games mirror it)

| Feature | Example |
|---|---|
| Keyword | `name:charizard` |
| Phrase | `name:"venusaur v"` |
| Implicit AND | `name:charizard subtypes:mega` |
| OR with grouping | `name:charizard (subtypes:mega OR subtypes:vmax)` |
| Negation | `subtypes:mega -types:water` |
| Wildcard | `name:char*`, `name:char*der` |
| Exact match | `!name:charizard` |
| Inclusive range | `national_pokedex_numbers:[1 TO 151]`, `hp:[* TO 100]`, `hp:[150 TO *]` |
| Exclusive range | `{ }` braces (no example given) |
| Nested field | `expansion.id:sm1`, `attacks.name:Hypnosis`, `legalities.standard:banned` |

Per-game examples:

- MTG: `mana_value:[1 TO 3]`, `(colors:U OR colors:W)`, `expansion.id:BLB`
- Lorcana: `keywords.name:rush`, `-ink_types:amber`
- Gundam: `effects.timings:deploy`, `level:[1 TO 3]`
- One Piece: `printings:PRB01`, `rarity_code:SR`, `cost:[1 TO 5]`
- Expansions: `series:XY language:japanese`, `total:[200 TO *]`, `type:core`
- Sealed: `type:"Booster Pack"`. Range searches are not supported on sealed.

### Listings

Source: <https://scrydex.com/docs/pokemon/listings>

- These are sold sales, not active listings, with `source: "ebay"`.
- Query parameters: `days`, `source`, `variant`, `grade`, `company`, `condition`, `is_perfect`, `is_error`, `is_signed`, `page`, `page_size`, `select`, `include`.
- Fields: `id` (uuid), `source`, `card_id`, `title`, `variant`, `company`, `grade`, `is_perfect`, `is_error`, `is_signed`, `url`, `price`, `currency`, `sold_at` (`YYYY/MM/DD`).

### Vision

Source: <https://scrydex.com/docs/vision/overview>

- Request: JSON `{ "image_url", "games": ["pokemon"] }`, or multipart with `image` (file) and `games` (comma-separated string).
- Response: `data.analysis { type: raw|graded, game, language_code, graded_details { company, grade_code, grade_label, grade_number, year, cert } }`, plus `data.matches[] { score, variant?, card }` where `card` is the standard card object.
- Limits: 20 MB maximum; JPEG, PNG or WebP.

## 5. Data model

### Common to all games (cards)

- `id`, `name`, `number`, `rarity`
- `images[]`: `{ type, small, medium, large }`
- `expansion {}`: nested summary
- `language` (for example "English"), `language_code` (for example "EN", "JA")
- `expansion_sort_order` (int)
- `variants[]`: `{ name, images[], prices[] }`

Near-common fields:

- `printed_number`: pokemon, gundam, onepiece, riftbound
- `rarity_code`: pokemon, gundam, onepiece
- `artist`: pokemon, mtg, lorcana, riftbound
- `rules[]`: pokemon, mtg, onepiece, riftbound

### Id schemes

| Game | Example id | Notes |
|---|---|---|
| Pokémon (EN) | `base1-4`, `zsv10pt5-105` | `<expansionId>-<number>` |
| Pokémon (JA) | `sv10_ja-1`; expansion `m1s_ja` | `_ja` suffix on the expansion id |
| MTG | `KTK-214` | set code + collector number; no Scryfall or oracle id documented **[not found]** |
| Lorcana | `ROJ-6` | |
| Gundam | `ST02-002` | |
| One Piece | `OP13-118` | |
| Riftbound | `OGN-296` | |
| Sealed | `me1-s1`, `OP01-s1` | |

**Numeric stats are mostly strings.** `hp`, `power`, `toughness`, `cost`, `strength`, `level` and even Pokémon `converted_retreat_cost` are strings. Numeric exceptions: `mana_value`, `converted_cost` (Gundam), `attacks[].converted_energy_cost`, totals and `expansion_sort_order`.

**Dates.** Expansion `release_date` and listing `sold_at` use `YYYY/MM/DD` with slashes. Price history `date` uses `YYYY-MM-DD`.

### Game-specific card fields

**Pokémon** (source: <https://scrydex.com/docs/pokemon/cards>)

- `supertype`, `subtypes[]`, `types[]`, `hp`, `level`, `evolves_from[]`, `rules[]`
- `ancient_trait { name, text }`
- `abilities[] { type, name, text }`
- `attacks[] { cost[], converted_energy_cost, name, text, damage }`
- `weaknesses[] { type, value }`, `resistances[] { type, value }`
- `retreat_cost[]`, `converted_retreat_cost`
- `national_pokedex_numbers[]` (ints), `flavor_text`, `regulation_mark`
- `variants[].pop_reports[]`
- For Japanese cards, `translation.en { name, supertype, subtypes, types, attacks, weaknesses, retreat_cost, rarity, ... }`. Native fields are in Japanese and fall back to English when missing; translation coverage is described as a work in progress.
- `legalities` is not in the documented field list, though `legalities.standard:banned` is a documented query. It probably exists; verify live. **[inferred]**

**MTG** (source: <https://scrydex.com/docs/magicthegathering/cards>)

- `flavor_name`, `flavor_text`, `supertypes[]`, `subtypes[]`, `types[]`, `type` (full type line)
- `color_identity[]`, `color_indicator[]`, `colors[]`, `mana_cost` (`{2}{B}`), `mana_value`
- `power`, `toughness`, `loyalty`, `rules[]`, `keywords[]`
- `layout` (normal, transform, split, saga, token, ...), `is_online_only`
- `faces[]`: the per-face subset of the above
- `rulings[] { date, text }`
- `variants[].border_color` appears in the example but not the field list.
- Legalities are **[not found]**. This is a gap for deck validation.

**Lorcana** (source: <https://scrydex.com/docs/lorcana/cards>)

- `version` (subtitle), `supertype`, `subtypes[]`, `ink_types[]`
- `keywords[] { name, text }`, `abilities[] { name, text }`
- `strength`, `willpower`, `lore_value`, `source`
- The example also shows `ink_type` and `cost`, which are not in the field list.
- Inkable flag is **[not found]**.

**Gundam** (source: <https://scrydex.com/docs/gundam/cards>)

- `type`, `level`, `cost`, `converted_cost`, `colors[]`
- `effects[] { timings[], text }`, `zones[]`, `traits[]`, `link`
- `attack_points`, `hit_points`
- The example also shows `block`, `release_date` and `source_title`.

**One Piece** (source: <https://scrydex.com/docs/onepiece/cards>)

- `cost`, `power`, `attribute`, `type`, `colors[]`, `subtypes[]`, `tags[]`, `rules[]`
- `printings[]`: expansion codes, on both the card and each variant
- `life` and `counter` are **[not found]**.

**Riftbound** (source: <https://scrydex.com/docs/riftbound/cards>)

- `domain`, `type`, `artist`, `rules[]`
- This is a notably thin model: no cost, might or energy stats are documented.

### Expansions

Common fields: `id`, `name`, `code`, `total`, `language`, `language_code`, `release_date`, `logo`.

| Game | Extra fields | Example |
|---|---|---|
| Pokémon | `series`, `printed_total`, `is_online_only` (Pocket sets), `symbol`, `translation.en.name` (non-English) | `zsv10pt5`, code `BLK` |
| MTG | `type`, `block`, `parent_id`, `symbol`, `is_foreign_only`, `is_foil_only`, `is_non_foil_only`, `is_online_only`, `is_paper_only`, `is_partial_preview` | `NPH` |
| Lorcana | `type` (Main/Promo), `printed_total`; no symbol | `ROJ`, code `"8"` |
| One Piece | `type` (for example "Booster Pack"); `total_unique_variants` appears on the nested sealed-expansion object | `OP13` |
| Riftbound | `type`, `printed_total` | `OGN` |
| Gundam | nested only: `id, name, code, type, total, language, language_code, release_date, logo, symbol` | n/a |

Expansion image URL examples:

- `https://images.scrydex.com/pokemon/zsv10pt5-logo/logo`
- `https://images.scrydex.com/pokemon/zsv10pt5-symbol/symbol`

Sources: `/docs/<game>/expansions` for each game.

### Variants

- **A card is one row per expansion + number.** Finishes and printings are `variants[]` on that card, not separate cards.
- **Variant names are camelCase strings:**
  - Pokémon: `unlimitedHolofoil`, `firstEditionShadowlessHolofoil`, `unlimitedShadowlessHolofoil`, `normal`, `reverseHolofoil`, `holofoil`
  - MTG: `normal`, `foil`
  - Lorcana: `normal`, `coldFoil`
  - Gundam: `normal`, `altArt`, `beta`
  - One Piece: `foil`, `altArt`, `mangaAltArt`, `redMangaAltArt`
  - Riftbound: `normal`, `foil`
- **No enumerated list of variant names exists.** Model the name as an open string.
- **Prices and population reports attach to variants**, not the card root.
- **Variants can carry their own images.** Gundam alt art uses `.../gundam/ST02-002A/small` and beta uses `.../gundam/BETA-ST02-002/small`.
- **One Piece is the exception on reprints.** Alt arts and reprints are variants of the original card. `expansion` is the original expansion, and `printings` lists every expansion it appeared in (query with `q=printings:PRB01`).

### Images

- **Shape:** `images[]` entries of `{ "type": "front"|"back", "small", "medium", "large" }`.
- **URL example:** `https://images.scrydex.com/pokemon/base1-4/large`.
- **Format:** URLs have no extension. The docs say WebP is returned.
- **Pixel dimensions:** **[not found]**.
- **Cost:** no auth or credits for image fetches, per the best-practices page.

### Sealed products

`id, name, description (pokemon), type, images[], expansion{}, language, language_code, expansion_sort_order, variants[{name, images?, prices}]`.

## 6. Pricing

Source: <https://scrydex.com/docs/getting-started/prices>

- **Opt in with `include=prices`** on cards and sealed, for both get and search. Prices then appear in `variants[].prices[]`; without the parameter the array is empty or omitted.
- **Batch refresh:** prices come back on search results, so one page of up to 100 cards costs 1 credit.
- **Each entry is one (variant × condition) or (variant × company × grade) row,** discriminated by `type`.

Raw entry:

```json
{"condition":"NM","is_perfect":false,"is_signed":false,"is_error":false,"type":"raw","low":868.0,"market":915.43,"currency":"USD","trends":{"days_1":{"price_change":0.0,"percent_change":0.0},"days_7":{"price_change":-16.59,"percent_change":-1.78},"days_14":{...},"days_30":{...},"days_90":{...},"days_180":{...}}}
```

Graded entry:

```json
{"grade":"10","company":"PSA","is_perfect":false,"is_signed":false,"is_error":false,"type":"graded","low":2350.0,"mid":2566.0,"high":2650.0,"market":2567.88,"currency":"USD","trends":{...same keys...}}
```

- **Conditions:** NM, LP, MP, HP, DM.
- **Grading companies:** PSA, CGC, BGS, plus TAG, SGC and others where available.
- **`is_perfect`:** marks grades such as CGC Pristine 10.
- **`low` may be absent** on some entries. Make every numeric nullable.
- **Currency:** USD for the US market, JPY for the Japanese market. Raw prices for Japanese cards are in JPY. EUR is "planned".
- **Sources:** not named. The market price is "calculated across various sources". No TCGPlayer or Cardmarket ids or URLs are in the card payload. eBay appears only as the listings `source`. **[not found]**
- **Update frequency:** at most once per day, per the best-practices page; the prices page states none.

### Price history

Source: <https://scrydex.com/docs/pokemon/price-history> (identical shape for MTG and Lorcana)

- Path: `GET /<game>/v1/cards/<id>/price_history`, 3 credits.
- Parameters: `days`, `start_date`, `end_date` (`YYYY-MM-DD`), `variant`, `condition`, `grade`, `company`, `is_perfect`, `is_error`, `is_signed`, `page`, `page_size`.
- The examples show `page_size` 30. Defaults, maximums and the maximum lookback are **[not found]**.
- Granularity is daily.
- The documented price rows do not include `grade` or `company`, even though you can filter by them. Verify the graded history shape live.

```json
{"data":[{"date":"2026-03-24","prices":[{"variant":"normal","condition":"NM","is_perfect":false,"is_signed":false,"is_error":false,"type":"raw","low":0.01,"market":0.08,"currency":"USD"}]}],"page":1,"page_size":30,"count":1,"total_count":1}
```

### Population reports

Source: <https://scrydex.com/docs/getting-started/pop-reports>

- Opt in with `include=pop_reports`; Pokémon, PSA, English only.
- Shape: `variants[].pop_reports[] { company, total, grade_total, qualified_grade_total, half_grade_total, grades[{grade, count}] }`.

## 7. Migration from pokemontcg.io

- **No official guide.** The docs only describe Scrydex as "the natural evolution of the Pokémon TCG API (previously hosted at pokemontcg.io)".
- **Shutdown date.** docs.pokemontcg.io carries a deprecation banner: sign-ups are closed and existing keys work until **March 1, 2027**. The pokemon-tcg-data GitHub README says the same and calls that repository legacy, with no routine updates.
- **Id compatibility is inferred, not stated.** Scrydex examples use legacy-looking ids (`base1-4`, `xy1-1`, `xy7-54`, `sm3-20`, `sm1`, `sm10`, `sm11`, `sv1`). Newer ids follow the same style (`zsv10pt5`, `me1`). Verify against a sample of real card ids before relying on it.

Differences observed by comparing docs. All **[inferred]**; the pokemontcg.io side is from prior knowledge of v2, not re-read.

| Area | pokemontcg.io v2 | Scrydex |
|---|---|---|
| Sets | `/v2/sets`, `card.set` | `/pokemon/v1/expansions`, `card.expansion` |
| Field casing | camelCase (`evolvesFrom`, `convertedRetreatCost`, `nationalPokedexNumbers`, `flavorText`, `regulationMark`, `printedTotal`, `releaseDate`) | snake_case by default; `casing=camel` may ease migration |
| Evolution | `evolvesFrom` string | `evolves_from` array |
| Card images | `images: { small, large }` object with `.png` URLs on images.pokemontcg.io | `images[]` array of `{ type, small, medium, large }` on images.scrydex.com, WebP |
| Set images | `set.images.symbol`, `set.images.logo` | `expansion.symbol`, `expansion.logo` |
| Set code | `ptcgoCode` | `code` |
| Prices | `tcgplayer.prices.<variant>` and `cardmarket.prices` blocks | `variants[].prices[]` via `include=prices`; variant names look like the old TCGPlayer keys but are extended (`unlimitedHolofoil`) |
| Marketplace URLs | present | not documented |
| Legalities | documented | not documented in the field list (queryable) |
| Paging | `pageSize` up to 250 | `page_size` up to 100 |
| Auth | optional `X-Api-Key` | `X-Api-Key` + `X-Team-ID`, paid |
| New in Scrydex | n/a | `printed_number`, `rarity_code`, `expansion_sort_order`, `language`, `language_code`, Japanese cards, sealed, `is_online_only` |

The query syntax is essentially the same Lucene-like dialect.

Sources: <https://scrydex.com/docs>, <https://docs.pokemontcg.io/>, <https://github.com/PokemonTCG/pokemon-tcg-data>

## 8. SDKs, OpenAPI, webhooks, bulk data

- **SDKs.** The docs sidebar shows "Developer SDKs — LOCKED". Samples use a Ruby client (`require "scrydex"`, `Scrydex::Client.new(api_key:, team_id:)`, `client.pokemon.cards.list`). One page says SDKs are "coming soon".
- **Kotlin or Java SDK:** none found. github.com/scrydex has no public repositories. Plan on a hand-written Ktor client.
- **OpenAPI or Swagger spec:** **[not found]**.
- **Bulk data dumps:** **[not found]**. Bulk sync has to be paginated search (100 per page, 1 credit per page) plus webhooks.

### Webhooks

Sources: <https://scrydex.com/docs/getting-started/webhooks>, <https://scrydex.com/docs/pokemon/webhooks>

- Events: `<game>.expansions.prices.raw_updated`, `<game>.expansions.prices.graded_updated`, `<game>.expansions.pop_reports.updated`.
- Payload: `{ "id", "name", "data": { "expansion_ids": ["base1", ...] } }`. You then re-query cards for those expansions.
- Signature: header `X-Scrydex-Signature: t=<unix>,v1=<HMAC-SHA256 of "<t>.<raw body>">`, with a `whsec_...` secret and a 5-minute tolerance.
- Delivery: up to 4 retries with backoff, 10-second timeout.
- They need a server endpoint.
- How to subscribe and which plans qualify are **[not found]**. The best-practices page still calls webhooks "in development", and Enterprise lists "custom webhooks".
- **[doc inconsistency]** One sample payload is named `magicthegathering.expansions.prices_updated`, which does not match the documented event names.

## Open items to verify with a real key

1. Whether any free or dev tier exists, and what the unauthenticated limits are.
2. Envelope casing (`pageSize`/`totalCount` versus snake_case) and the effect of `casing` on search.
3. Presence and shape of `legalities` for Pokémon and MTG.
4. Legacy id parity against real stored deck data.
5. Whether Gundam `/expansions` and Lorcana/MTG/Gundam `/sealed` work despite being undocumented.
6. Language scoping and filtering for non-Pokémon games.
7. Image pixel sizes.
8. Price history default and maximum `page_size`, lookback, and graded row shape.
9. Error response format and 429 headers.
10. Full variant-name vocabulary per game.
11. Whether the clause in the terms about a "substitute backend, proxy, or wholesale data source" affects a first-party caching backend.

When an item is settled, record the answer here with the date and how it was checked.
