# Scrydex verification spike

The script behind `docs/research/scrydex-live-verification.md` (#425). It asks the live Scrydex API the questions that the designs left open, and records the answers. Python 3.9 or later, no dependencies. It is not part of the Gradle build, and CI does not run it.

**It spends real credits.** Nearly every request costs one, also when it fails.

```bash
cd scripts/scrydex-spike
WORK=~/scrydex-spike                      # outside the repository

./spike.py --work $WORK plan              # the requests, of all groups or of those named. Sends nothing
./spike.py --work $WORK usage baseline    # the usage endpoint. Free as measured, counted as 1
./spike.py --work $WORK run priced-page   # one group of requests
./spike.py --work $WORK sweep rarity en 2 # look for more values of a field
./spike.py --work $WORK ledger            # what was spent
./fixtures.py --work $WORK                # cut test samples into $WORK/fixtures. Sends nothing
./check_secrets.py $WORK                  # fail if the key or team id is in a file, a diff or a commit
```

## Recordings and samples

The recorded responses are not in this repository. The maintainer keeps them outside it until Scrydex confirms in writing that sample responses may be published.

`fixtures.py` cuts the recordings down to the few cards and errors that tests need, for #427, #428, #431 and #439. **Its output is not committed either**, and it refuses to write inside the repository. It is kept so that the same samples can be made again once Scrydex agrees.

## Key

Read from `SCRYDEX_API_KEY` and `SCRYDEX_TEAM_ID`, or else from `deckbox.scrydex.apiKey` and `deckbox.scrydex.teamId` in `~/.gradle/gradle.properties`. It is sent to `api.scrydex.com` only, redirects are not followed, and it is never printed or written. Run `check_secrets.py` before every commit.

## Limits

- At most 101 credits for the whole spike, counted in `ledger.jsonl` in the work directory before each request is sent. The limit was 100 for the first two runs and was raised by 1 for the one request of the third. The ledger is full again, so a further question needs a decision to raise `BUDGET`. This is the only limit. Do not rely on one in Scrydex's dashboard.
- The ledger counts the higher of the expected cost and the one in the answer's `x-credits-cost` header. Requests that turn out free still count as 1.
- A recorded response is never requested again, and an error answer is recorded like any other. Only a request that got no answer can be sent once more.
- The script stops at the first 401 or 403 with the real key and at a 429, and refuses to run if the ledger is missing.

## What a new run would not repeat

The first run tried two sweeps that answered less than hoped, because a phrase in `q` also matches longer values. They cost 6 credits and were replaced by `sweep` as it is now. They are in the ledger of that run as `excluded-en-*`. Some lists in `spike.py`, such as the unseen options, come from what the first run had already recorded.
