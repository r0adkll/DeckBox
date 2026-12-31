# DeckBox server

The Ktor server of [design 0002](../../docs/design/0002-scrydex-access-and-proxy.md). So far it answers `GET /healthz` and `GET /v1/config`. It has a database schema, but no route reads it yet, and it does not call Scrydex yet.

```bash
./gradlew -Pdeckbox.serverOnly=true :backend:server:run     # http://127.0.0.1:8080
./gradlew -Pdeckbox.serverOnly=true :backend:server:build   # builds and tests
```

## Configuration

The server is configured by environment variables only. A blank variable counts as unset. A local run needs none of them. In production, a start without a required one fails and names it.

| Variable | Default | Required in production | Secret |
|---|---|---|---|
| `DECKBOX_ENVIRONMENT` | `local` (or `production`) | set it to `production` | |
| `DECKBOX_HOST` | `127.0.0.1`, or `0.0.0.0` in production | | |
| `DECKBOX_PORT` | `8080` | | |
| `DECKBOX_DATABASE_URL`, a JDBC URL (`jdbc:postgresql://host:5432/name`) | | yes | yes |
| `DECKBOX_DATABASE_USER` | | | yes |
| `DECKBOX_DATABASE_PASSWORD` | | | yes |
| `DECKBOX_SCRYDEX_API_KEY` | | yes | yes |
| `DECKBOX_SCRYDEX_TEAM_ID` | | yes | yes |
| `DECKBOX_ORIGIN_SECRET` | | yes | yes |
| `DECKBOX_ALERT_DISCORD_WEBHOOK_URL` | | | yes |
| `DECKBOX_ALERT_EMAIL` | | | yes |
| `DECKBOX_MIN_APP_VERSION_ANDROID` | none | | |
| `DECKBOX_MIN_APP_VERSION_IOS` | none | | |

Only the `migrate` command uses the database values so far. The Scrydex, origin secret and alert values are read but not used yet. Secrets are never committed, logged or sent in a response.

## Database

Postgres, with the `pg_trgm` extension. The tests run on Postgres 17.

The schema is the Flyway migrations in `src/main/sqldelight/app/deckbox/backend/server/db/migrations`. SQLDelight reads the same files to check and generate the queries in the `.sq` files beside them. Name a new one `V<next number>__<what_it_does>.sqm`.

```bash
DECKBOX_DATABASE_URL=jdbc:postgresql://localhost:5432/deckbox \
  ./gradlew -Pdeckbox.serverOnly=true :backend:server:run --args=migrate
```

`migrate` applies what is missing and exits, with a non-zero status if the database is not at the newest schema. It reads the same variables as the server, so in production it needs all of the required ones. It is the release step: run it before a new version starts. The server itself never migrates.

**Rules for a migration**

- **Additive first, destructive only in a later release.** The previous version keeps running on the new schema during a release and after a rollback. Add a table, a nullable column or a column with a default. Drop, rename or tighten something only in a release after the last version that used it.
- **Never edit a migration that is merged.** `migrate` refuses a database whose applied migrations differ from the files, comments included.
- A rollback does not undo migrations. The older version's `migrate` accepts a newer schema and changes nothing.

## Errors

Every failure has the body `{"code":"not_found","message":"Not Found"}` (`ErrorDto` in `:backend:contract`). `code` is the HTTP status in snake case. A route fails with `ApiException`.

## Tests

`serverTest { }` runs the whole server in memory, and `captureLogs { }` returns what was logged. Both are in `ServerHarness.kt`.

`databaseTest { database -> }` gives a test an empty database on the newest schema. It runs a real Postgres server from binaries that are a test dependency (`embedded-postgres`), so it needs no Docker. The binaries are unpacked into `build/embedded-postgres`. Postgres refuses to run as root.
