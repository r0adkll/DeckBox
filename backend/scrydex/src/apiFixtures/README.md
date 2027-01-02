# Scrydex API fixtures

Response bodies recorded from the live Scrydex API on 2027-01-02 (UTC) by `scripts/scrydex-spike`, for the tests of #427, #428, #431 and #439. `:backend:scrydex` does not exist yet; its tests can add `src/apiFixtures/resources` as a resource directory, as `:backend:contract` does with `src/queryFixtures/resources`, and so can other modules.

- **Lists are cut** to the entries a test needs. `page`, `count` and `total_count` are as received, so they do not match the number of entries.
- `pokemon/en/basic-energies.json` also keeps only the first variant of each card, of up to 25.
- `pokemon/en/pocket-cards.json` and `pokemon/ja/number-is-pokedex.json` were requested with `select`, so their cards lack most fields.
- `account/usage.json` has the real field names and types with made-up numbers. `REDACTED` stands for a string.
- No request headers, keys, team ids or account details are stored, and no images.
- `scripts/scrydex-spike/fixtures.py` lists the recorded response and the entries behind each file.

| Fixture | Shows |
|---|---|
| `pokemon/en/expansion-cards-priced` | A priced page. A free retreat cost that is null (`sv3-73`); a raw price with no `low` (the last card) |
| `pokemon/en/expansion-cards-past-end` | A page past the end |
| `pokemon/en/card-base1-4` | One card, six variants, one of them with an empty `prices` list |
| `pokemon/en/babies` | Babies without the `Basic` subtype; an id that is not expansion and number (`cel25c-20_A`) |
| `pokemon/en/basic-energies` | `sve-1` to `sve-8` from one request by id |
| `pokemon/en/pocket-cards` | `number` null; `evolves_from` as a string and not a list |
| `pokemon/en/camel-case` | `casing=camel`; a free retreat cost that is 0 (`tcgp-C1-14`) |
| `pokemon/en/expansions`, `expansions-last-page` | Two expansions with one code; no code; the series "Other" |
| `pokemon/ja/expansion-cards-priced` | Full translation; near-mint prices in JPY and USD; free retreat as 0 (`sv3_ja-42`); a translated `rules` list of another length (`sv3_ja-100`) |
| `pokemon/ja/flavor-text-translated` | A translated flavour text, and attack texts that are null and not blank |
| `pokemon/ja/rules-not-translated` | A `rules` list with no translation |
| `pokemon/ja/number-is-pokedex` | An old card whose `number` is the Pokédex number, with an id that ends in the sort order. Requested with `select` |
| `pokemon/ja/almost-no-data` | A promo with a name, a supertype and little else |
| `errors/*` | The four error bodies seen. The 401 has another shape than the rest |
| `onepiece/reprints` | A card reprinted in other expansions, as variants with `printings` |
| `gundam`, `lorcana`, `magicthegathering`, `riftbound` | One priced card each |

Not recorded, because they did not occur: a graded price, a `429`, `403 CREDIT_CAP_HIT`, and a Japanese card with no `translation.en`.
