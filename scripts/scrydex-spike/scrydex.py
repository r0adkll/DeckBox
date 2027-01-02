"""The guarded client of the Scrydex verification spike (#425): credentials, credit ledger, recorder, scrubbing.

Nothing in this file prints or writes a credential. Standard library only.
"""

import fcntl
import http.client
import json
import os
import re
import ssl
import sys
import time
import urllib.parse
from datetime import datetime, timezone
from pathlib import Path

HOST = "api.scrydex.com"  # https://scrydex.com/docs/getting-started/authentication
USAGE_PATH = "/account/v1/usage"
# Credits for the whole spike, raised from 100 for the one request of the third round. This is the only limit: assume
# none is set in Scrydex's dashboard.
BUDGET = 101
DELAY_SECONDS = 1.0
TIMEOUT_SECONDS = 60
MAX_ATTEMPTS = 2  # the first try and one retry, for transport failures only

PROPERTIES = Path.home() / ".gradle" / "gradle.properties"
KEY_PROPERTY = "deckbox.scrydex.apiKey"
TEAM_PROPERTY = "deckbox.scrydex.teamId"

# What is kept of a response's headers. Everything else is dropped, and only its name is recorded.
KEPT_HEADERS = re.compile(r"^(content-type|date|retry-after|.*rate-?limit.*|.*credit.*)$", re.IGNORECASE)
# What is kept of the usage endpoint's values. Everything else is replaced.
KEPT_USAGE_FIELDS = re.compile(r"credit|overage|cap|limit|^plan$|^status$|^code$|^message$", re.IGNORECASE)
REDACTED = "REDACTED"
# Of these usage values only the format is kept.
DATED_USAGE_FIELDS = re.compile(r"^(date|period_start|period_end)$")


class Stop(Exception):
    """A rule of the spike says not to go on. Its message never holds a credential."""


class Credentials:
    def __init__(self, key, team):
        self._key, self._team = key, team

    def __repr__(self):
        return "Credentials(redacted)"

    def headers(self, wrong=None):
        """`wrong` is 'key', 'team' or 'none': which credential to falsify, or to leave both out."""
        if wrong == "none":
            return {}
        return {
            "X-Api-Key": "not-a-real-key" if wrong == "key" else self._key,
            "X-Team-ID": "not-a-real-team" if wrong == "team" else self._team,
        }

    def secrets(self):
        """Every form in which a credential could turn up in text. For scrubbing and scanning only."""
        forms = set()
        for value in (self._key, self._team):
            forms |= {value, urllib.parse.quote(value, safe=""), json.dumps(value)[1:-1]}
        return sorted(forms, key=len, reverse=True)

    def scrub(self, text):
        for secret in self.secrets():
            text = text.replace(secret, REDACTED)
        return text


def load_credentials():
    values = {KEY_PROPERTY: os.environ.get("SCRYDEX_API_KEY"), TEAM_PROPERTY: os.environ.get("SCRYDEX_TEAM_ID")}
    if not all(values.values()) and PROPERTIES.exists():
        for line in PROPERTIES.read_text(encoding="utf-8").splitlines():
            match = re.match(r"\s*([^#!=:\s]+)\s*[=:]\s*(.*?)\s*$", line)
            if match and match.group(1) in values and not values[match.group(1)]:
                values[match.group(1)] = match.group(2)
    missing = [name for name, value in values.items() if not value]
    if missing:
        raise Stop(f"not set: {', '.join(missing)}")
    return Credentials(values[KEY_PROPERTY], values[TEAM_PROPERTY])


def shape(value):
    """The format of a value without the value: "9999-99-99T99:99:99Z" for a date-time, or the type of a non-string."""
    if not isinstance(value, str):
        return type(value).__name__
    return re.sub(r"[^\W\d_]", lambda m: m.group() if m.group() in "TZ" else "a", re.sub(r"\d", "9", value))


def scrub_usage(node, key=""):
    """The usage body without anything that could identify the account or its billing."""
    if isinstance(node, dict):
        return {k: scrub_usage(v, k) for k, v in node.items()}
    if isinstance(node, list):
        return [scrub_usage(v, key) for v in node]
    if node is None or isinstance(node, bool) or KEPT_USAGE_FIELDS.search(key):
        return node
    return f"{REDACTED} {shape(node)}" if DATED_USAGE_FIELDS.match(key) else REDACTED


class Spike:
    """Sends requests, once each, under the budget. `work` holds the ledger and the recorded responses."""

    def __init__(self, work):
        self.work = Path(work)
        self.responses = self.work / "responses"
        self.responses.mkdir(parents=True, exist_ok=True)
        self.ledger_file = self.work / "ledger.jsonl"
        if not self.ledger_file.exists() and any(self.responses.iterdir()):
            raise Stop("there are recorded responses but no ledger, so what was spent is unknown")
        self._credentials = None
        self._lock = (self.work / "lock").open("w")
        try:
            fcntl.flock(self._lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            raise Stop("another run is using this work directory") from None

    @property
    def credentials(self):
        if self._credentials is None:
            self._credentials = load_credentials()
        return self._credentials

    def ledger(self):
        if not self.ledger_file.exists():
            return []
        return [json.loads(line) for line in self.ledger_file.read_text().splitlines()]

    def spent(self):
        """What the limit is held against: the higher of the expected and the measured cost of every request."""
        return sum(max(line["expected"], line.get("measured") or 0) for line in self.ledger())

    def measured(self):
        """What Scrydex says it charged, in each answer's `x-credits-cost` header."""
        return sum(line.get("measured") or 0 for line in self.ledger())

    def _log_answer(self, status, measured):
        """Completes the last line, which `_log` wrote before the request was sent."""
        *lines, last = self.ledger()
        last |= {"status": status, "measured": measured}
        new = self.ledger_file.with_suffix(".new")
        new.write_text("".join(json.dumps(line, ensure_ascii=False) + "\n" for line in [*lines, last]))
        new.replace(self.ledger_file)

    def _log(self, entry):
        with self.ledger_file.open("a") as out:
            out.write(json.dumps(entry, ensure_ascii=False) + "\n")

    def recorded(self, name):
        file = self.responses / f"{name}.json"
        return json.loads(file.read_text()) if file.exists() else None

    def body(self, name):
        response = self.recorded(name)
        if response is None:
            raise Stop(f"{name} is not recorded yet")
        return response["body"]

    def get(self, name, path, params=None, cost=1, wrong=None):
        """The recorded response called `name`, sending the request only if there is none."""
        if cost < 1:
            raise Stop(f"{name}: every request counts as at least 1 credit")
        done = self.recorded(name)
        if done:
            print(f"  {name}: already recorded, status {done['status']}")
            return done
        if sum(1 for line in self.ledger() if line["name"] == name) >= MAX_ATTEMPTS:
            raise Stop(f"{name} failed {MAX_ATTEMPTS} times")
        before = self.spent()
        if before + cost > BUDGET:
            raise Stop(f"{name} would take the ledger to {before + cost}, past {BUDGET}")

        query = urllib.parse.urlencode(params or {}, quote_via=urllib.parse.quote)
        target = path + ("?" + query if query else "")
        print(f"  {name}: expected cost {cost}, ledger {before} -> {before + cost}. GET {path} {params or ''}"[:400])
        headers = {"Accept": "application/json", "User-Agent": "api-verification/1.0", **self.credentials.headers(wrong)}
        # Counted before it is sent, so a request that dies half way is still counted.
        self._log({
            "time": datetime.now(timezone.utc).isoformat(timespec="seconds"), "name": name,
            "request": f"GET {urllib.parse.unquote(target)}", "expected": cost, "total": before + cost,
        })
        time.sleep(DELAY_SECONDS)
        connection = http.client.HTTPSConnection(HOST, timeout=TIMEOUT_SECONDS, context=ssl.create_default_context())
        started = time.monotonic()
        try:
            # http.client follows no redirects, so the headers cannot reach another host.
            connection.request("GET", target, headers=headers)
            response = connection.getresponse()
            raw = response.read()
            status, response_headers = response.status, response.getheaders()
        except (OSError, http.client.HTTPException) as error:
            raise Stop(f"{name}: no answer ({type(error).__name__})") from None
        finally:
            connection.close()
        elapsed = round((time.monotonic() - started) * 1000)

        text = self.credentials.scrub(raw.decode("utf-8", errors="replace"))
        try:
            body = json.loads(text)
        except ValueError:
            body = text
        if path == USAGE_PATH:
            body = scrub_usage(body)
        result = {
            "request": {"method": "GET", "path": path, "params": params or {}, "credentials": wrong or "valid"},
            "status": status,
            "headers": {k: self.credentials.scrub(v) for k, v in response_headers if KEPT_HEADERS.match(k)},
            "droppedHeaderNames": sorted({k.lower() for k, _ in response_headers if not KEPT_HEADERS.match(k)}),
            "bytes": len(raw), "millis": elapsed, "body": body,
        }
        charged = next((v for k, v in response_headers if k.lower() == "x-credits-cost"), "")
        self._log_answer(status, int(charged) if charged.isdigit() else None)
        print(f"    status {status}, charged {charged or 'unknown'}, {len(raw)} bytes, {elapsed} ms")
        # An error answer is an answer, and is charged like any other. It is recorded and never sent again.
        file = self.responses / f"{name}.json"
        file.write_text(json.dumps(result, ensure_ascii=False, indent=1))
        if status in (401, 403) and wrong is None:
            raise Stop(f"{name}: status {status} with the real credentials. See {file}")
        if status == 429:
            raise Stop(f"{name}: 429, recorded. Wait before going on.")
        return result
