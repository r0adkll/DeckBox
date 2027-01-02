#!/usr/bin/env python3
"""The Scrydex verification spike (#425). See README.md.

    spike.py plan [<group> ...]   list the requests and their expected cost. Sends nothing.
    spike.py run <group> [...]    send the requests of these groups that are not recorded yet
    spike.py sweep <field> <language> <most>
                                  find every value of rarity or subtypes, in at most <most> requests (6 at most)
    spike.py usage <label>        read the usage endpoint once more, as its own request
    spike.py ledger               what was spent, by the ledger
"""

import argparse
import sys
from pathlib import Path

from scrydex import BUDGET, USAGE_PATH, Spike, Stop

PRICED = {"include": "prices", "page_size": 100}


OPTIONS = "id,name,rarity,rarity_code,subtypes,translation"
RETREAT = "id,name,retreat_cost,converted_retreat_cost,rules"
SUMMARY = "id,name,supertype,subtypes,types,hp,evolves_from,number,expansion,expansion_sort_order,rarity,translation"
# Older cards, several of them once banned in Expanded, to see whether any legality says so.
BANNED_IN_EXPANDED = ["xy4-99", "xy4-118", "bw3-67", "xy7-74", "xy7-75", "xy8-109", "xy10-98", "sm6-83", "sm10-165"]
# The bundled options of PokemonSearchSchema that no recorded card had before this group was sent.
UNSEEN_SUBTYPES = ["Eternamax", "Future", "Pokémon Tool F", "Prime", "Prism Star", "Star", "Team Plasma", "V-UNION"]
UNSEEN_RARITIES = ["Rare BREAK", "Rare ACE", "Rare Holo LV.X", "Rare Holo ex", "Rare Shining", "MEGA_ATTACK_RARE"]
RARE_SUBTYPES = ["Eternamax", "Pokémon Tool F", "Prime", "Star", "V-UNION"]
ENERGIES = [f"sve-{n}" for n in range(1, 9)]


def search(q, language="en", select=SUMMARY, **others):
    """A card search that answers how Scrydex reads `q` and `orderBy`: 0002 C10, C12, C18 and 0001 4, 10."""
    return (f"/pokemon/v1/{language}/cards", {"q": q, "page_size": 100, "select": select, **others}, None,
            "0002 C10, C12, C18; 0001 4, 10")


def any_of(field, values):
    return " OR ".join(f'{field}:"{value}"' for value in values)


def ids_query(ids):
    return " OR ".join(f"id:{card}" for card in ids)


def hundred_ids(spike):
    """100 real ids in both languages, out of pages already recorded."""
    english = [card["id"] for card in spike.body("en-sv3-p1")["data"][:50]]
    japanese = [card["id"] for card in spike.body("ja-sv3")["data"][:50]]
    return {"q": ids_query(english + japanese), **PRICED}


# name: (path, parameters or a function of the spike that gives them, which credential to falsify, what it answers)
GROUPS = {
    "auth": {
        "usage-wrong-key": (USAGE_PATH, None, "key", "0005 J6: how a wrong key is answered"),
        "usage-wrong-team": (USAGE_PATH, None, "team", "0005 J6: how a wrong team id is answered"),
        "no-credentials": ("/pokemon/v1/cards", {"page_size": 1}, "none", "research 1: requests with no credentials"),
    },
    "priced-page": {
        "en-sv3-p1": ("/pokemon/v1/en/expansions/sv3/cards", PRICED, None,
                      "0002 C1, C2, C8; 0001 2, 9, 13, 18, 19; 0004 E1-E4: a full page with prices"),
    },
    "errors": {
        "error-404": ("/pokemon/v1/cards/nope1-999", None, None, "0002 C1, C8: an unknown id"),
        "error-bad-query": ("/pokemon/v1/en/cards", {"q": "hp:[", "page_size": 1}, None, "0002 C8: a malformed query"),
    },
    "expansions": {
        "en-expansions-p1": ("/pokemon/v1/en/expansions", {"page_size": 100}, None, "0002 C4; 0006: series; #500"),
        "en-expansions-p2": ("/pokemon/v1/en/expansions", {"page_size": 100, "page": 2}, None, "0002 C4; 0006: series"),
        "en-expansions-p3": ("/pokemon/v1/en/expansions", {"page_size": 100, "page": 3}, None, "0002 C4; 0006: series"),
        "ja-expansions-p1": ("/pokemon/v1/ja/expansions", {"page_size": 100}, None, "0002 C4; 0006: series"),
        "ja-expansions-p2": ("/pokemon/v1/ja/expansions", {"page_size": 100, "page": 2}, None, "0002 C4; 0006: series"),
        "ja-expansions-p3": ("/pokemon/v1/ja/expansions", {"page_size": 100, "page": 3}, None, "0002 C4; 0006: series"),
    },
    "cards": {
        "en-sv3-125": ("/pokemon/v1/en/cards/sv3-125", {"include": "prices"}, None, "0002 C7: one card against the list"),
        "en-base1-4": ("/pokemon/v1/cards/base1-4", {"include": "prices"}, None, "0002 C2: graded rows; unscoped path"),
        "en-past-end": ("/pokemon/v1/en/expansions/sv3/cards", {"page": 9, **PRICED}, None, "0002: a page past the end"),
        "ja-sv3": ("/pokemon/v1/ja/expansions/sv3_ja/cards", PRICED, None, "0001 4, 14-17; 0006: translations"),
        "en-deep-page": ("/pokemon/v1/en/cards", {"page": 150, **PRICED}, None, "0002 C4, C5: deep paging, card count"),
        "ja-deep-page": ("/pokemon/v1/ja/cards", {"page": 100, **PRICED}, None, "0002 C4, C5, C10: the same, Japanese"),
        "ja-first-page": ("/pokemon/v1/ja/cards", PRICED, None, "0002 C10: translations in another era"),
    },
    "batches": {
        "batch-grouped-ids": ("/pokemon/v1/cards", {"q": "id:(" + " OR ".join(ENERGIES) + ")", **PRICED}, None,
                              "0002 C11: the form the designs assume"),
        "batch-sve": ("/pokemon/v1/cards", {"q": ids_query(ENERGIES), **PRICED}, None,
                      "0002 C11; 0006 amendment 3: sve-1 to sve-8 by id"),
        "batch-100": ("/pokemon/v1/cards", hundred_ids, None, "0002 C11: 100 ids in two languages in one request"),
    },
    "rules": {
        "babies": ("/pokemon/v1/en/cards", {"q": "subtypes:Baby", "page_size": 100}, None, "#425: Basic on Babies"),
        "banned-by-format": ("/pokemon/v1/en/cards", {"q": "legalities.standard:banned", "page_size": 100}, None,
                             "0001 1: the documented legality query"),
        "banned-by-status": ("/pokemon/v1/en/cards", {"q": "legalities.status:Banned", "page_size": 100}, None,
                             "0001 1: the values of a legality"),
        "free-retreat": ("/pokemon/v1/en/cards", {"q": "supertype:Pokémon converted_retreat_cost:[* TO 1]",
                                                  "page_size": 100, "casing": "camel"}, None,
                         "#425: whether a range finds free retreat; research 2: casing on search"),
        "no-retreat-value": ("/pokemon/v1/en/cards", {"q": "supertype:Pokémon -converted_retreat_cost:[1 TO *]",
                                                      "page_size": 100, "select": RETREAT}, None,
                             "#425: the query that does find free retreat"),
    },
    "text": {
        "evolves-contains": search("evolves_from:*HARMELE*"),
        "evolves-quoted": search('evolves_from:"*ime J*"'),
        "evolves-escaped": search("evolves_from:*ime\\ J*"),
        "evolves-not": search("-evolves_from:*harmele*"),
        "name-exact": search('!name:"Mr. Mime"'),
        "name-asterisk": search("name:*\\**"),
        "ja-name": search("name:*ザード*", "ja"),
        "ja-name-english": search("translation.en.name:*hariz*", "ja"),
        "ja-types-english": search("types:Fire", "ja"),
        "ja-translated-types": search("translation.en.types:Fire translation.en.subtypes:\"Stage 2\"", "ja"),
    },
    "ranges-and-sorts": {
        "hp-high": search("hp:[300 TO *]", orderBy="-hp"),
        "damage-range": search("attacks.damage:[200 TO *]", select="id,name,attacks"),
        "attack-cost-range": search("attacks.converted_energy_cost:[5 TO *]", select="id,name,attacks"),
        "sort-release": search("name:charizard", orderBy="-expansion.release_date,expansion_sort_order"),
        "sort-price": search("name:charizard", orderBy="-variants.prices.market", include="prices",
                             select="id,name,variants"),
        "sort-nulls": search("expansion.id:base3", orderBy="hp"),
        "sort-nulls-descending": search("expansion.id:base3", orderBy="-hp"),
        "page-size-250": ("/pokemon/v1/ja/expansions", {"page_size": 250}, None, "0001 12; #500: one page or three"),
    },
    "follow-ups": {
        "expanded-bans": ("/pokemon/v1/cards", {"q": ids_query(BANNED_IN_EXPANDED), "page_size": 100}, None,
                          "0001 1: how a banned card is reported"),
        "legality-control": search("legalities.standard:legal"),
        "ja-name-in-english": search("name:charizard", "ja"),
        "ja-english-values": search('subtypes:"Stage 2" rarity:"Double Rare" evolves_from:Charmeleon', "ja"),
        "evolves-space-quoted": search('evolves_from:"*rk Charme*"'),
        "evolves-space-escaped": search("evolves_from:*rk\\ Charme*"),
        "evolves-space-split": search("evolves_from:*rk* evolves_from:*charme*"),
        "name-space-quoted": search('name:"*r. mim*"'),
        "not-range": search("expansion.id:sv3 supertype:Pokémon -converted_retreat_cost:[1 TO 9]", select=RETREAT),
        "negated-exact": search('-!rarity:"Common" -!rarity:"Promo"'),
        "grouped-clauses": search('expansion.id:sv3 (types:Fire OR types:Water) (subtypes:"Stage 2" OR subtypes:ex)'),
        "ja-oldest-page": ("/pokemon/v1/ja/cards", {"page": 225, **PRICED}, None, "0002 C10: translations, oldest cards"),
    },
    "unseen-options": {
        "unseen-subtypes-1": search(any_of("subtypes", UNSEEN_SUBTYPES), select=OPTIONS),
        "unseen-subtypes-2": search(any_of("subtypes", RARE_SUBTYPES), select=OPTIONS, orderBy="expansion.release_date"),
        "unseen-rarities-1": search(any_of("rarity", UNSEEN_RARITIES), select=OPTIONS, orderBy="rarity"),
        "unseen-rarities-2": search(any_of("rarity", ["Rare Shiny", "Shiny Ultra Rare"])
                                    + ' OR subtypes:"Team Plasma"', select=OPTIONS, orderBy="-rarity"),
    },
    "other-games": {
        f"{game}-{kind}": (f"/{game}/v1/{kind}", params, None, "0001 1-3, 8, 9, 11-13; 0002 C9")
        for game in ("lorcana", "magicthegathering", "gundam", "onepiece", "riftbound")
        for kind, params in (("expansions", {"page_size": 100}), ("cards", {"include": "prices", "page_size": 250}))
    },
    "one-piece": {
        "onepiece-japanese-path": ("/onepiece/v1/ja/cards", {"page_size": 100}, None, "0001 3; 0002 C9: language scope"),
        "onepiece-reprints": ("/onepiece/v1/expansions/PRB01/cards", {"page_size": 100}, None, "0001 7: reprints"),
        "onepiece-printings": ("/onepiece/v1/cards", {"q": "printings:PRB01", "page_size": 100}, None, "0001 7"),
    },
    # The second round: "Still to be tried" in Appendix C of design 0002. Each has cards that must be found and cards
    # that must not, known from the first round.
    "second-round": {
        "exact-rarity": search('!rarity:"Rare" expansion.id:sv3', select=OPTIONS),
        "not-online-only": search("-expansion.is_online_only:true"),
        "escaped-quote": ("/onepiece/v1/cards", {"q": 'name:"*\\"Gang\\"*"', "page_size": 100, "select": "id,name"}, None,
                          "0002 C18: finds Capone\"Gang\"Bege"),
        "escaped-asterisk": search('name:"*\\**"', "ja"),  # finds ecard1_ja-103, whose name has an asterisk
        "escaped-backslash": search('name:"*\\\\*"'),
        "exact-subtype": search('!subtypes:"ex" (expansion.id:bw10 OR expansion.id:sv3)', select=SUMMARY,
                                orderBy="expansion.release_date"),
        "ja-part-of-english-name": search('name:"*hariz*"', "ja"),
        "name-prefix": search('name:"char*"', orderBy="-name"),
        "no-retreat-cost": search('supertype:"Pokémon" -converted_retreat_cost:*', select=RETREAT),
    },
    "second-round-alternative": {
        "not-pocket-series": search('-expansion.series:"Pokémon TCG Pocket"'),
    },
    # The third round: the forms of the query renderer (#429) that every search depends on, in one request.
    "third-round": {
        "pocket-clause-combined": search('!expansion.id:"sv3" -expansion.is_online_only:true',
                                         select="id,name,number,expansion", orderBy="expansion_sort_order"),
    },
    "language-sequence": {
        f"en-by-release-p{page}": ("/pokemon/v1/en/cards",
                                   {"orderBy": "expansion.release_date,expansion_sort_order", "page": page,
                                    "page_size": 100, "select": SUMMARY}, None, "0002 C5: the order of a sync by language")
        for page in (1, 261)
    },
}


def seen_values(spike, field, language):
    """Every value of `field` in the recorded Pokémon cards of a language, in English."""
    values = set()
    for file in sorted(spike.responses.glob("*.json")):
        response = spike.recorded(file.stem)
        body = response["body"]
        if f"/pokemon/v1/{language}/" not in response["request"]["path"] or not isinstance(body, dict):
            continue
        cards = body.get("data")
        for card in cards if isinstance(cards, list) else [cards or {}]:
            english = card.get("translation", {}).get("en", {}) if language == "ja" else card
            value = english.get(field)
            values |= set(value) if isinstance(value, list) else {value}
    return sorted(value for value in values if value)


def sweep(spike, field, language, most):
    """Asks for cards with no value seen so far, until a request shows nothing new or `most` are used.

    A phrase matches any value that contains it, so `-rarity:"Rare"` would also leave out "Shiny Rare". "Rare" is
    therefore not excluded, and the sort puts it last one way and the other. A card has several subtypes and one is
    enough to leave it out, so a sweep of subtypes finds only part of them: see the group "unseen-options".
    """
    for number in range(1, most + 1):
        name = f"sweep-{language}-{field}-{number}"
        before = seen_values(spike, field, language)
        if not spike.recorded(name):
            known = " ".join(f'-{field}:"{value}"' for value in before if value != "Rare")
            spike.get(name, f"/pokemon/v1/{language}/cards",
                      {"q": f"{field}:* {known}", "page_size": 100, "orderBy": f"{'-' if number % 2 else ''}{field}",
                       "select": OPTIONS})
            new = sorted(set(seen_values(spike, field, language)) - set(before))
            print(f"    {spike.body(name).get('total_count')} cards left. New: {new}")


def parameters(spike, value):
    return value(spike) if callable(value) else value


def run(spike, groups):
    for group in groups:
        print(group)
        for name, (path, params, wrong, _) in GROUPS[group].items():
            if spike.recorded(name):
                print(f"  {name}: already recorded")
            else:
                spike.get(name, path, parameters(spike, params), wrong=wrong)


def plan(spike, groups):
    total = 0
    for group in groups or GROUPS:
        requests = GROUPS[group]
        print(group)
        for name, (path, _, _, why) in requests.items():
            total += 1
            print(f"  {'done' if spike.recorded(name) else 'todo'}  1 credit  {name}: GET {path}  [{why}]")
    print(f"{total} requests and as many credits at most, beside the usage reads. The limit is {BUDGET}.")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--work", required=True, help="directory outside the repository for the ledger and responses")
    parser.add_argument("command", choices=["plan", "run", "sweep", "usage", "ledger"])
    parser.add_argument("names", nargs="*")
    options = parser.parse_args()
    repository = Path(__file__).resolve().parents[2]
    if repository in [Path(options.work).resolve(), *Path(options.work).resolve().parents]:
        sys.exit("--work must be outside the repository")
    try:
        spike = Spike(options.work)
        if options.command == "plan":
            plan(spike, options.names)
        elif options.command == "run":
            unknown = [name for name in options.names if name not in GROUPS]
            if unknown or not options.names:
                sys.exit(f"Groups: {', '.join(GROUPS)}")
            run(spike, options.names)
        elif options.command == "sweep":
            field, language, most = options.names
            sweep(spike, field, language, min(int(most), 6))
        elif options.command == "usage":
            for label in options.names:
                print(spike.get(f"usage-{label}", USAGE_PATH)["body"])
        print(f"Ledger: {spike.spent()} of {BUDGET} credits (measured {spike.measured()}), {len(spike.ledger())} requests")
    except Stop as stop:
        sys.exit(f"Stopped: {stop}")


if __name__ == "__main__":
    main()
