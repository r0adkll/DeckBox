#!/usr/bin/env python3
"""Cuts samples for tests from the recorded responses. Sends nothing.

    fixtures.py --work <directory> [--out <directory>]

The output is not committed: Scrydex has not confirmed that sample responses may be published. So it goes to `fixtures`
in the work directory, or to --out, and never inside this repository.

A fixture is a response body as received, except that lists are cut to the entries named here. The counts beside a cut
list stay as received. Where PICKS gives a number of variants, the rest of them are cut too.
"""

import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# fixture: (recorded response, ids to keep or None for the whole body, how many variants to keep or None for all)
PICKS = {
    "pokemon/en/expansions": ("en-expansions-p1", ["me6", "tcgp-B4b", "me55", "me55c"], None),
    "pokemon/en/expansions-last-page": ("en-expansions-p3", ["wb1", "base1"], None),
    "pokemon/en/expansion-cards-priced": ("en-sv3-p1", ["sv3-1", "sv3-73", LOW_MISSING := "low-missing"], None),
    "pokemon/en/expansion-cards-past-end": ("en-past-end", None, None),
    "pokemon/en/card-base1-4": ("en-base1-4", None, None),
    "pokemon/en/babies": ("babies", ["neo1-12", "cel25c-20_A"], None),
    "pokemon/en/basic-energies": ("batch-sve", [f"sve-{n}" for n in range(1, 9)], 1),
    "pokemon/en/pocket-cards": ("sort-release", ["tcgp-C1-18", "tcgp-B4b-31"], None),
    "pokemon/en/camel-case": ("free-retreat", ["me6-2", "tcgp-C1-14"], None),
    "pokemon/ja/expansions": ("ja-expansions-p1", ["m7_ja", "svp_ja"], None),
    "pokemon/ja/expansion-cards-priced": ("ja-sv3", ["sv3_ja-2", "sv3_ja-42", "sv3_ja-100"], None),
    "pokemon/ja/flavor-text-translated": ("ja-first-page", ["m7_ja-2"], None),
    "pokemon/ja/rules-not-translated": ("ja-deep-page", ["swshp_ja-83"], None),
    "pokemon/ja/number-is-pokedex": ("ja-name-in-english", ["base1_ja-21"], None),
    "pokemon/ja/almost-no-data": ("ja-oldest-page", ["miscp_ja-159"], None),
    "errors/400-bad-query": ("error-bad-query", None, None),
    "errors/401-invalid-credentials": ("no-credentials", None, None),
    "errors/404-card-not-found": ("error-404", None, None),
    "errors/500-grouped-ids": ("batch-grouped-ids", None, None),
    "lorcana/cards-priced": ("lorcana-cards", ["HYPC-1"], None),
    "magicthegathering/cards-priced": ("magicthegathering-cards", ["ATRC-1"], None),
    "gundam/cards-priced": ("gundam-cards", ["GD06-001"], None),
    "gundam/expansions": ("gundam-expansions", ["GD06"], None),
    "onepiece/reprints": ("onepiece-printings", ["OP01-016"], None),
    "riftbound/cards-priced": ("riftbound-cards", ["RAD-1"], None),
}

# The numbers and the dates are made up; the field names and types are those received.
USAGE = {
    "data": {
        "total_credits_consumed": 1200, "overage_credits_consumed": 0, "credits_remaining": 3800,
        "allocated_credits": 5000, "granted_credits": 0, "credit_cap": 5000, "overage_cost": 0.006,
        "vision_credit_cost": 5, "subscription_status": "REDACTED", "unlimited": False, "beta_features": [],
        "plan": {"name": "REDACTED", "api_credits": 5000, "overage_cost_per_request": 0.006, "unlimited": False},
        "period_start": "REDACTED", "period_end": "REDACTED",
        "daily_usage": [{"date": "REDACTED", "credits_consumed": 40}],
    },
}


def low_missing(cards):
    """The first card with a raw price that has a market value and no low one."""
    return next(card["id"] for card in cards for variant in card["variants"] for price in variant["prices"]
                if price["low"] is None and price["market"] is not None)


def cut(body, ids, variants):
    if ids is None:
        return body
    ids = [low_missing(body["data"]) if card == LOW_MISSING else card for card in ids]
    by_id = {entry["id"]: entry for entry in body["data"]}
    kept = [by_id[card] for card in dict.fromkeys(ids)]
    if variants:
        kept = [{**entry, "variants": entry["variants"][:variants]} for entry in kept]
    return {**body, "data": kept}


def text(body):
    """JSON with one entry of a list to a line, so that a change of one card is a change of one line."""
    if not isinstance(body.get("data"), list) or not body["data"]:
        return json.dumps(body, ensure_ascii=False, indent=2) + "\n"
    entries = ",\n".join("    " + json.dumps(entry, ensure_ascii=False) for entry in body["data"])
    rest = "".join(f",\n  {json.dumps(key)}: {json.dumps(value)}" for key, value in body.items() if key != "data")
    return f'{{\n  "data": [\n{entries}\n  ]{rest}\n}}\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--work", required=True, type=Path)
    parser.add_argument("--out", type=Path, help="outside the repository; `fixtures` in the work directory if left out")
    options = parser.parse_args()
    out = (options.out or options.work / "fixtures").resolve()
    if ROOT in [out, *out.parents]:
        sys.exit("--out must be outside the repository: the samples may not be published")
    bodies = {"account/usage": USAGE}
    for name, (recorded, ids, variants) in PICKS.items():
        response = json.loads((options.work / "responses" / f"{recorded}.json").read_text())
        bodies[name] = cut(response["body"], ids, variants)
    for name, body in bodies.items():
        file = out / f"{name}.json"
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text(body))
        print(f"{file.stat().st_size:>8}  {name}")


if __name__ == "__main__":
    main()
