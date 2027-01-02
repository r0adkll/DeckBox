# Search query fixtures

`resources/search/pokemon-queries.json` has the searches that everything which builds or answers one is tested against (design 0002, "Search", and design 0006, Appendix F). A module reads it in its JVM tests after it adds `resources` to its test resources: see the build file of `:backend:scrydex`.

They are written by hand. Nothing that Scrydex sent may be in them.

| Key | What it is |
|---|---|
| `name` | Unique. Tests name a fixture by it |
| `query` | The `CardQuery` as the app sends it. The server accepts every one. A query that it answers with a `400` belongs in the tests of whoever refuses it |
| `scrydex.q`, `scrydex.orderBy` | What direct mode sends instead, before URL encoding |
| `scrydex.refused` | Direct mode sends nothing. `character`: a value has a `"`, `*` or `\`. `query`: Scrydex cannot answer it. These are the two texts in design 0005, Appendix E |
| `scrydex.note` | For readers: how the cards found differ from the backend's |

## Where direct mode differs

The rows of the table "Direct mode differs, by accepted decision" in design 0002:

| Row | Fixture |
|---|---|
| Every value | `name with a quotation mark`, `name with an asterisk`, `name with a backslash` |
| Name match | `name contains`, `name prefix`, `name exact` |
| Japanese cards | No fixture of its own: the language is in the path, and `q` is the same. Noted on `name contains` |
| Choices | `one type`, `several types`, `values with spaces and accents`, `expansions` |
| Subtypes that the mapper adds | `subtype that the mapper adds` |
| Values with two spellings | `subtype with two spellings`, `rarity with two spellings` |
| Ranges | `hp …`, `retreat cost …`, `attack cost …`, `attack damage …` |
| Pokémon TCG Pocket | `everything`, and the end of every `q` |
| `Contains` | `evolves from contains`, `evolves from equals` |
| `Not` | `not`, `not one value`, `not several values`, `not evolves from contains` |
| Sort by price | `sorted by price` |
| Direction | `sorted by …` |
| Tie order, totals | None: they are in the answer and not in the query |
