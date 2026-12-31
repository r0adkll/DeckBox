# DeckBox server

The Ktor server of [design 0002](../../docs/design/0002-scrydex-access-and-proxy.md). So far it answers `GET /healthz` and `GET /v1/config`. It does not use a database or call Scrydex yet.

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
| `DECKBOX_DATABASE_URL` | | yes | yes |
| `DECKBOX_DATABASE_USER` | | | yes |
| `DECKBOX_DATABASE_PASSWORD` | | | yes |
| `DECKBOX_SCRYDEX_API_KEY` | | yes | yes |
| `DECKBOX_SCRYDEX_TEAM_ID` | | yes | yes |
| `DECKBOX_ORIGIN_SECRET` | | yes | yes |
| `DECKBOX_ALERT_DISCORD_WEBHOOK_URL` | | | yes |
| `DECKBOX_ALERT_EMAIL` | | | yes |
| `DECKBOX_MIN_APP_VERSION_ANDROID` | none | | |
| `DECKBOX_MIN_APP_VERSION_IOS` | none | | |

The database, Scrydex, origin secret and alert values are read but not used yet. Secrets are never committed, logged or sent in a response.

## Errors

Every failure has the body `{"code":"not_found","message":"Not Found"}` (`ErrorDto` in `:backend:contract`). `code` is the HTTP status in snake case. A route fails with `ApiException`.

## Tests

`serverTest { }` runs the whole server in memory, and `captureLogs { }` returns what was logged. Both are in `ServerHarness.kt`.
